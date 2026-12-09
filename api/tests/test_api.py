"""
Tests automatises de l'API Flask de Ronde d'Or (pytest).
Chaque test utilise une base SQLite TEMPORAIRE : la vraie base n'est jamais touchee.

Lancer :  cd api  puis  python -m pytest -v
"""
import io
import json
import os
import sys

import pytest

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
import app as serveur  # noqa: E402

MOT_DE_PASSE = "motdepasse1"


@pytest.fixture
def client(tmp_path, monkeypatch):
    """Client de test Flask avec une base vide dans un dossier temporaire."""
    monkeypatch.setattr(serveur, "CHEMIN_BD", str(tmp_path / "test.db"))
    serveur.creer_tables()
    serveur._cache_taux.update({"taux": None, "date": None, "lu_le": 0.0})
    return serveur.app.test_client()


def inscrire(client, nom, courriel, pays="CA", devise="CAD"):
    """Cree un compte puis se connecte ; renvoie (en-tetes avec jeton, id)."""
    client.post("/api/auth/inscription", json={
        "nom": nom, "courriel": courriel, "mot_de_passe": MOT_DE_PASSE, "pays": pays, "devise": devise})
    reponse = client.post("/api/auth/connexion", json={"courriel": courriel, "mot_de_passe": MOT_DE_PASSE})
    assert reponse.status_code == 200
    donnees = reponse.get_json()
    return {"Authorization": "Bearer " + donnees["jeton"]}, donnees["id"]


def creer_tontine(client, entetes, membres, montant=5000, devise="CAD", mode="fixe"):
    reponse = client.post("/api/tontines", headers=entetes, json={
        "nom": "Famille", "montant_cents": montant, "devise": devise, "frequence_valeur": 1,
        "frequence_unite": "semaines", "date_debut": "2026-12-10", "mode_ordre": mode,
        "mains_max": 2, "membres": [{"utilisateur_id": i, "mains": 1} for i in membres]})
    assert reponse.status_code == 201, reponse.get_json()
    return reponse.get_json()["id"]


# ---------------- Comptes ----------------

def test_inscription_refuse_mot_de_passe_court(client):
    r = client.post("/api/auth/inscription", json={
        "nom": "Ana", "courriel": "ana@test.ca", "mot_de_passe": "123", "pays": "CA", "devise": "CAD"})
    assert r.status_code == 400


def test_inscription_refuse_courriel_invalide(client):
    r = client.post("/api/auth/inscription", json={
        "nom": "Ana", "courriel": "pas-un-courriel", "mot_de_passe": MOT_DE_PASSE, "pays": "CA", "devise": "CAD"})
    assert r.status_code == 400


def test_connexion_mauvais_mot_de_passe(client):
    inscrire(client, "Ana", "ana@test.ca")
    r = client.post("/api/auth/connexion", json={"courriel": "ana@test.ca", "mot_de_passe": "mauvais123"})
    assert r.status_code == 401


def test_route_protegee_sans_jeton(client):
    assert client.get("/api/tontines").status_code == 401


# ---------------- Tontines (regles du cahier des charges) ----------------

def test_pot_egal_montant_fois_nombre_de_mains(client):
    ana, _ = inscrire(client, "Ana", "ana@test.ca")
    _, bob_id = inscrire(client, "Bob", "bob@test.ca")
    tontine = creer_tontine(client, ana, [bob_id], montant=5000)
    tableau = client.get(f"/api/tontines/{tontine}/tableau-de-bord", headers=ana).get_json()
    assert tableau["pot_cents"] == 5000 * tableau["nombre_tours"]
    assert tableau["tour_en_cours"]["numero"] == 1


def test_non_membre_ne_voit_pas_la_tontine(client):
    ana, _ = inscrire(client, "Ana", "ana@test.ca")
    _, bob_id = inscrire(client, "Bob", "bob@test.ca")
    carl, _ = inscrire(client, "Carl", "carl@test.ca")
    tontine = creer_tontine(client, ana, [bob_id])
    assert client.get(f"/api/tontines/{tontine}/tableau-de-bord", headers=carl).status_code == 403


def test_cycle_complet_signaler_confirmer_cloturer(client):
    ana, _ = inscrire(client, "Ana", "ana@test.ca")
    bob, bob_id = inscrire(client, "Bob", "bob@test.ca")
    tontine = creer_tontine(client, ana, [bob_id])

    # Chaque membre declare son paiement, l'organisatrice confirme
    for entetes in (ana, bob):
        tableau = client.get(f"/api/tontines/{tontine}/tableau-de-bord", headers=entetes).get_json()
        a_moi = [c for c in tableau["cotisations"] if c["est_a_moi"]][0]
        assert client.put(f"/api/cotisations/{a_moi['id']}/signaler", headers=entetes,
                          json={"mode": "interac"}).status_code == 200
        assert client.put(f"/api/cotisations/{a_moi['id']}/confirmer", headers=ana).status_code == 200

    # Le recu existe pour une cotisation confirmee
    assert client.get(f"/api/cotisations/{a_moi['id']}/recu", headers=bob).status_code == 200

    # Tour complet : on peut cloturer, le tour 2 s'ouvre
    assert client.put(f"/api/tontines/{tontine}/cloturer-tour", headers=ana).status_code == 200
    tableau = client.get(f"/api/tontines/{tontine}/tableau-de-bord", headers=ana).get_json()
    assert tableau["tour_en_cours"]["numero"] == 2


def test_seule_l_organisatrice_confirme(client):
    ana, _ = inscrire(client, "Ana", "ana@test.ca")
    bob, bob_id = inscrire(client, "Bob", "bob@test.ca")
    tontine = creer_tontine(client, ana, [bob_id])
    tableau = client.get(f"/api/tontines/{tontine}/tableau-de-bord", headers=bob).get_json()
    a_bob = [c for c in tableau["cotisations"] if c["est_a_moi"]][0]
    client.put(f"/api/cotisations/{a_bob['id']}/signaler", headers=bob, json={})
    assert client.put(f"/api/cotisations/{a_bob['id']}/confirmer", headers=bob).status_code == 403


def test_tirage_refuse_apres_un_paiement_confirme(client):
    ana, _ = inscrire(client, "Ana", "ana@test.ca")
    bob, bob_id = inscrire(client, "Bob", "bob@test.ca")
    tontine = creer_tontine(client, ana, [bob_id], mode="tirage")
    assert client.post(f"/api/tontines/{tontine}/tirage", headers=ana).status_code == 200

    tableau = client.get(f"/api/tontines/{tontine}/tableau-de-bord", headers=bob).get_json()
    a_bob = [c for c in tableau["cotisations"] if c["est_a_moi"]][0]
    client.put(f"/api/cotisations/{a_bob['id']}/signaler", headers=bob, json={})
    client.put(f"/api/cotisations/{a_bob['id']}/confirmer", headers=ana)
    assert client.post(f"/api/tontines/{tontine}/tirage", headers=ana).status_code == 400


def test_rejoindre_avec_un_code(client):
    ana, _ = inscrire(client, "Ana", "ana@test.ca")
    _, bob_id = inscrire(client, "Bob", "bob@test.ca")
    carl, _ = inscrire(client, "Carl", "carl@test.ca")
    tontine = creer_tontine(client, ana, [bob_id])
    code = client.post(f"/api/tontines/{tontine}/code", headers=ana).get_json()["code"]
    assert code.startswith("RD-")
    r = client.post("/api/invitations/rejoindre", headers=carl, json={"code": code})
    assert r.status_code in (200, 201)
    membres = client.get(f"/api/tontines/{tontine}/membres", headers=carl).get_json()
    assert "Carl" in [m["nom"] for m in membres]


def test_code_invalide_refuse(client):
    carl, _ = inscrire(client, "Carl", "carl@test.ca")
    r = client.post("/api/invitations/rejoindre", headers=carl, json={"code": "RD-XXXXX"})
    assert r.status_code in (400, 404)


# ---------------- Tchat ----------------

def test_messages_du_tchat(client):
    ana, _ = inscrire(client, "Ana", "ana@test.ca")
    bob, bob_id = inscrire(client, "Bob", "bob@test.ca")
    tontine = creer_tontine(client, ana, [bob_id])
    assert client.post(f"/api/tontines/{tontine}/messages", headers=bob, json={"texte": "Bonjour !"}).status_code == 201
    messages = client.get(f"/api/tontines/{tontine}/messages", headers=ana).get_json()
    assert messages[-1]["texte"] == "Bonjour !" and messages[-1]["est_a_moi"] is False


# ---------------- Photos (confidentialite) ----------------

def test_photo_visible_seulement_par_les_membres(client):
    ana, _ = inscrire(client, "Ana", "ana@test.ca")
    bob, bob_id = inscrire(client, "Bob", "bob@test.ca")
    carl, _ = inscrire(client, "Carl", "carl@test.ca")
    creer_tontine(client, ana, [bob_id])
    jpeg = b"\xff\xd8\xff\xe0" + b"0" * 64
    assert client.put("/api/utilisateurs/moi/photo", headers=bob, data=jpeg).status_code == 200
    assert client.put("/api/utilisateurs/moi/photo", headers=bob, data=b"pas une image").status_code == 400
    assert client.get(f"/api/utilisateurs/{bob_id}/photo", headers=ana).status_code == 200
    assert client.get(f"/api/utilisateurs/{bob_id}/photo", headers=carl).status_code == 404


# ---------------- Conversion des devises ----------------

class FausseReponse(io.BytesIO):
    def __enter__(self):
        return self

    def __exit__(self, *args):
        return False


def test_conversion_franc_cfa_vers_dollar_canadien(client, monkeypatch):
    taux = {"result": "success", "time_last_update_unix": 1796601751,
            "rates": {"EUR": 1.0, "CAD": 1.5, "XAF": 655.957}}
    monkeypatch.setattr(serveur.urllib.request, "urlopen",
                        lambda url, timeout=0: FausseReponse(json.dumps(taux).encode()))
    ana, _ = inscrire(client, "Ana", "ana@test.ca")
    r = client.get("/api/conversion?montant_cents=10000000&de=XAF&vers=CAD", headers=ana).get_json()
    # 100 000 FCFA / 655,957 x 1,5 = 228,67 $
    assert r["montant_cents"] == 22867


def test_conversion_franc_cfa_sans_internet(client, monkeypatch):
    def pas_de_reseau(url, timeout=0):
        raise OSError("pas de reseau")
    monkeypatch.setattr(serveur.urllib.request, "urlopen", pas_de_reseau)
    ana, _ = inscrire(client, "Ana", "ana@test.ca")
    # XAF -> EUR fonctionne grace au taux fixe, meme sans Internet
    r = client.get("/api/conversion?montant_cents=65595700&de=XAF&vers=EUR", headers=ana).get_json()
    assert r["montant_cents"] == 100000


# ---------------- Google ----------------

def test_google_non_configure(client, monkeypatch, tmp_path):
    monkeypatch.delenv("RONDE_DOR_GOOGLE_CLIENT_ID", raising=False)
    monkeypatch.setattr(serveur, "__file__", str(tmp_path / "app.py"))  # aucun google_client_id.txt
    r = client.post("/api/auth/google", json={"id_token": "faux"})
    assert r.status_code == 503


# ---------------- Paiement MTN MoMo (Congo) ----------------

def ma_cotisation(client, entetes, tontine):
    tableau = client.get(f"/api/tontines/{tontine}/tableau-de-bord", headers=entetes).get_json()
    return [c for c in tableau["cotisations"] if c["est_a_moi"]][0]["id"]


def test_momo_simulation_confirme_automatiquement(client, monkeypatch):
    monkeypatch.delenv("RONDE_DOR_MOMO_CLE", raising=False)
    monkeypatch.delenv("RONDE_DOR_MOMO_MODE", raising=False)
    ana, _ = inscrire(client, "Ana", "ana@test.cg", "CG", "XAF")
    bob, bob_id = inscrire(client, "Bob", "bob@test.cg", "CG", "XAF")
    tontine = creer_tontine(client, ana, [bob_id], montant=500000, devise="XAF")
    cotisation = ma_cotisation(client, bob, tontine)

    r = client.post(f"/api/cotisations/{cotisation}/momo", headers=bob, json={"numero": "06 123 45 67"})
    assert r.status_code == 202 and r.get_json()["mode"] == "simulation"
    reference = r.get_json()["reference"]
    assert client.get(f"/api/momo/{reference}", headers=bob).get_json()["statut"] == "SUCCESSFUL"

    # Plus besoin de l'organisatrice : la cotisation est confirmee
    tableau = client.get(f"/api/tontines/{tontine}/tableau-de-bord", headers=bob).get_json()
    statut = [c for c in tableau["cotisations"] if c["id"] == cotisation][0]["statut"]
    assert statut == "confirmee"


def test_momo_refus_simule(client, monkeypatch):
    monkeypatch.delenv("RONDE_DOR_MOMO_CLE", raising=False)
    ana, _ = inscrire(client, "Ana", "ana@test.cg", "CG", "XAF")
    bob, bob_id = inscrire(client, "Bob", "bob@test.cg", "CG", "XAF")
    tontine = creer_tontine(client, ana, [bob_id], montant=500000, devise="XAF")
    cotisation = ma_cotisation(client, bob, tontine)
    reference = client.post(f"/api/cotisations/{cotisation}/momo", headers=bob,
                            json={"numero": "061234560"}).get_json()["reference"]
    assert client.get(f"/api/momo/{reference}", headers=bob).get_json()["statut"] == "FAILED"


def test_momo_numero_invalide_et_cotisation_d_un_autre(client):
    ana, _ = inscrire(client, "Ana", "ana@test.cg", "CG", "XAF")
    bob, bob_id = inscrire(client, "Bob", "bob@test.cg", "CG", "XAF")
    tontine = creer_tontine(client, ana, [bob_id], montant=500000, devise="XAF")
    cotisation_bob = ma_cotisation(client, bob, tontine)
    # Un numero Airtel (05) n'est pas un numero MTN, et inversement
    assert client.post(f"/api/cotisations/{cotisation_bob}/momo", headers=bob,
                       json={"numero": "05 123 45 67"}).status_code == 400
    assert client.post(f"/api/cotisations/{cotisation_bob}/momo", headers=bob,
                       json={"numero": "06 123 45 67", "operateur": "airtel"}).status_code == 400
    assert client.post(f"/api/cotisations/{cotisation_bob}/momo", headers=ana,
                       json={"numero": "06 123 45 67"}).status_code == 403


def test_momo_sandbox_appelle_l_api_mtn(client, monkeypatch, tmp_path):
    """Mode sandbox : les appels a MTN sont remplaces par des reponses simulees."""
    monkeypatch.setenv("RONDE_DOR_MOMO_CLE", "cle-de-test")
    monkeypatch.setattr(serveur, "DOSSIER_API", str(tmp_path))
    serveur._jeton_momo.update({"valeur": None, "expire": 0.0})
    appels = []

    def faux_appel(methode, chemin, entetes=None, corps=None):
        appels.append((methode, chemin))
        if chemin == "/v1_0/apiuser":
            return 201, None
        if chemin.endswith("/apikey"):
            return 201, {"apiKey": "cle-api"}
        if chemin == "/collection/token/":
            return 200, {"access_token": "jeton", "expires_in": 3600}
        if chemin == "/collection/v1_0/requesttopay":
            assert corps["currency"] == "EUR" and corps["payer"]["partyId"] == "242061234567"
            return 202, None
        return 200, {"status": "SUCCESSFUL", "financialTransactionId": "123"}
    monkeypatch.setattr(serveur, "appel_momo", faux_appel)

    ana, _ = inscrire(client, "Ana", "ana@test.cg", "CG", "XAF")
    bob, bob_id = inscrire(client, "Bob", "bob@test.cg", "CG", "XAF")
    tontine = creer_tontine(client, ana, [bob_id], montant=500000, devise="XAF")
    cotisation = ma_cotisation(client, bob, tontine)
    r = client.post(f"/api/cotisations/{cotisation}/momo", headers=bob, json={"numero": "+242 06 123 45 67"})
    assert r.status_code == 202 and r.get_json()["mode"] == "sandbox"
    s = client.get(f"/api/momo/{r.get_json()['reference']}", headers=bob).get_json()
    assert s["statut"] == "SUCCESSFUL" and s["transaction_id"] == "123"
    assert ("POST", "/collection/v1_0/requesttopay") in appels


def test_airtel_money_simulation_confirme_automatiquement(client, monkeypatch):
    monkeypatch.delenv("RONDE_DOR_MOMO_CLE", raising=False)
    ana, _ = inscrire(client, "Ana", "ana@test.cg", "CG", "XAF")
    bob, bob_id = inscrire(client, "Bob", "bob@test.cg", "CG", "XAF")
    tontine = creer_tontine(client, ana, [bob_id], montant=500000, devise="XAF")
    cotisation = ma_cotisation(client, bob, tontine)
    r = client.post(f"/api/cotisations/{cotisation}/momo", headers=bob,
                    json={"numero": "+242 05 123 45 67", "operateur": "airtel"})
    assert r.status_code == 202 and r.get_json()["operateur"] == "airtel"
    assert client.get(f"/api/momo/{r.get_json()['reference']}", headers=bob).get_json()["statut"] == "SUCCESSFUL"
    tableau = client.get(f"/api/tontines/{tontine}/tableau-de-bord", headers=bob).get_json()
    assert [c for c in tableau["cotisations"] if c["id"] == cotisation][0]["statut"] == "confirmee"
