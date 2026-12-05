# ============================================================
# Ronde d'Or - API REST
# Auteure : Bernadine Ongoundou Mouassa
# Cours : Developpement mobile Android (420-DA4-AS)
# Role du fichier : point d'entree de l'API Flask
# ============================================================

import os
import sqlite3
import random
from datetime import date, datetime, timedelta
from functools import wraps

from flask import Flask, jsonify, request, g
from werkzeug.security import generate_password_hash, check_password_hash
from itsdangerous import URLSafeTimedSerializer, BadSignature, SignatureExpired

app = Flask(__name__)

# Chemin absolu de la base : le fichier est toujours cree dans le
# dossier api, peu importe d'ou on lance le serveur
CHEMIN_BD = os.path.join(os.path.dirname(os.path.abspath(__file__)), "ronde_dor.db")

# ------------------------------------------------------------
# Securite des jetons
# La cle secrete est lue dans une variable d'environnement.
# La valeur par defaut sert seulement au developpement.
# ------------------------------------------------------------
CLE_SECRETE = os.environ.get("RONDE_DOR_CLE", "cle-developpement-a-changer")
DUREE_JETON_SECONDES = 8 * 60 * 60  # 8 heures
serialiseur = URLSafeTimedSerializer(CLE_SECRETE, salt="ronde-dor-auth")


def creer_jeton(utilisateur_id):
    """Cree un jeton signe qui contient l'id de l'utilisateur."""
    return serialiseur.dumps({"id": utilisateur_id})


def jeton_requis(fonction):
    """
    Decorateur : protege une route.
    Lit l'en-tete 'Authorization: Bearer <jeton>', verifie la
    signature et l'expiration, puis place l'id de l'utilisateur
    dans g.utilisateur_id. Repond 401 si le jeton est absent,
    invalide ou expire.
    """
    @wraps(fonction)
    def verifier(*args, **kwargs):
        entete = request.headers.get("Authorization", "")
        if not entete.startswith("Bearer "):
            return jsonify({"erreur": "Jeton manquant"}), 401
        jeton = entete[len("Bearer "):]
        try:
            donnees = serialiseur.loads(jeton, max_age=DUREE_JETON_SECONDES)
        except SignatureExpired:
            return jsonify({"erreur": "Jeton expire"}), 401
        except BadSignature:
            return jsonify({"erreur": "Jeton invalide"}), 401
        g.utilisateur_id = donnees["id"]
        return fonction(*args, **kwargs)
    return verifier


def lire_json():
    """
    Lit le corps JSON de la requete.
    Renvoie un dictionnaire vide si le corps est absent, invalide
    ou n'est pas un objet JSON (ex. une chaine ou une liste).
    Evite une erreur 500 : la route repond alors 400 proprement.
    """
    donnees = request.get_json(silent=True)
    return donnees if isinstance(donnees, dict) else {}
# ------------------------------------------------------------
# Ouvre une connexion a la base SQLite.
# - row_factory : permet de lire les colonnes par leur nom
# - PRAGMA foreign_keys : SQLite n'applique les cles etrangeres
#   que si on l'active a CHAQUE connexion
# ------------------------------------------------------------
def connexion_db():
    connexion = sqlite3.connect(CHEMIN_BD)
    connexion.row_factory = sqlite3.Row
    connexion.execute("PRAGMA foreign_keys = ON")
    return connexion


# ------------------------------------------------------------
# Cree les 6 tables si elles n'existent pas encore.
# Les contraintes (CHECK, UNIQUE, cles etrangeres) doublent les
# regles de l'API.
# ------------------------------------------------------------
def creer_tables():
    connexion = connexion_db()

    # Comptes des utilisateurs (le mot de passe n'est jamais stocke en clair)
    connexion.execute("""
        CREATE TABLE IF NOT EXISTS utilisateurs (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            nom TEXT NOT NULL,
            courriel TEXT NOT NULL UNIQUE,
            mot_de_passe_hash TEXT NOT NULL,
            photo TEXT,
            date_creation TEXT DEFAULT CURRENT_TIMESTAMP
        )
    """)

    # Regles d'une ronde. Montant en cents (entier) : pas d'erreur d'arrondi.
    connexion.execute("""
        CREATE TABLE IF NOT EXISTS tontines (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            nom TEXT NOT NULL,
            montant_cents INTEGER NOT NULL CHECK (montant_cents > 0),
            devise TEXT NOT NULL CHECK (length(devise) = 3),
            frequence_valeur INTEGER NOT NULL CHECK (frequence_valeur > 0),
            frequence_unite TEXT NOT NULL CHECK (frequence_unite IN ('jours', 'semaines')),
            date_debut TEXT NOT NULL,
            mode_ordre TEXT NOT NULL CHECK (mode_ordre IN ('fixe', 'inscription', 'tirage')),
            mains_max INTEGER NOT NULL DEFAULT 1 CHECK (mains_max >= 1),
            date_creation TEXT DEFAULT CURRENT_TIMESTAMP
        )
    """)

    # Lien utilisateur <-> tontine (regle 2 : une seule fois)
    connexion.execute("""
        CREATE TABLE IF NOT EXISTS membres (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            tontine_id INTEGER NOT NULL,
            utilisateur_id INTEGER NOT NULL,
            role TEXT NOT NULL CHECK (role IN ('organisateur', 'membre')),
            date_adhesion TEXT DEFAULT CURRENT_TIMESTAMP,
            UNIQUE (tontine_id, utilisateur_id),
            FOREIGN KEY (tontine_id) REFERENCES tontines(id),
            FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id)
        )
    """)

    # Regle 6 : un seul organisateur par tontine (index unique partiel)
    connexion.execute("""
        CREATE UNIQUE INDEX IF NOT EXISTS un_organisateur_par_tontine
        ON membres (tontine_id) WHERE role = 'organisateur'
    """)

    # Parts d'un membre (regle 3 : numero unique par membre)
    connexion.execute("""
        CREATE TABLE IF NOT EXISTS mains (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            membre_id INTEGER NOT NULL,
            numero INTEGER NOT NULL CHECK (numero >= 1),
            UNIQUE (membre_id, numero),
            FOREIGN KEY (membre_id) REFERENCES membres(id)
        )
    """)

    # Tours : qui recoit le pot et quand
    connexion.execute("""
        CREATE TABLE IF NOT EXISTS tours (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            tontine_id INTEGER NOT NULL,
            numero INTEGER NOT NULL CHECK (numero >= 1),
            main_beneficiaire_id INTEGER NOT NULL,
            date_limite TEXT NOT NULL,
            statut TEXT NOT NULL DEFAULT 'a_venir'
                CHECK (statut IN ('a_venir', 'en_cours', 'cloture')),
            date_cloture TEXT,
            UNIQUE (tontine_id, numero),
            FOREIGN KEY (tontine_id) REFERENCES tontines(id),
            FOREIGN KEY (main_beneficiaire_id) REFERENCES mains(id)
        )
    """)

    # Paiement d'une main pour un tour
    connexion.execute("""
        CREATE TABLE IF NOT EXISTS cotisations (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            tour_id INTEGER NOT NULL,
            main_id INTEGER NOT NULL,
            montant_cents INTEGER NOT NULL CHECK (montant_cents > 0),
            statut TEXT NOT NULL DEFAULT 'en_attente'
                CHECK (statut IN ('en_attente', 'signalee', 'confirmee', 'en_retard')),
            date_signalement TEXT,
            date_confirmation TEXT,
            confirme_par INTEGER,
            UNIQUE (tour_id, main_id),
            FOREIGN KEY (tour_id) REFERENCES tours(id),
            FOREIGN KEY (main_id) REFERENCES mains(id),
            FOREIGN KEY (confirme_par) REFERENCES utilisateurs(id)
        )
    """)

    # Enregistre les changements et ferme la connexion
    connexion.commit()
    connexion.close()


# ------------------------------------------------------------
# GET /sante
# Verifie que le serveur repond. Accessible sans jeton.
# ------------------------------------------------------------
@app.route("/sante", methods=["GET"])
def sante():
    return jsonify({
        "statut": "ok",
        "application": "Ronde d'Or"
    }), 200


# ------------------------------------------------------------
# POST /api/auth/inscription
# Corps JSON : nom, courriel, mot_de_passe (8 caracteres minimum)
# Le mot de passe est hache avant d'etre enregistre.
# ------------------------------------------------------------
@app.route("/api/auth/inscription", methods=["POST"])
def inscription():
    donnees = request.get_json(silent=True) or {}
    nom = (donnees.get("nom") or "").strip()
    courriel = (donnees.get("courriel") or "").strip().lower()
    mot_de_passe = donnees.get("mot_de_passe") or ""

    # Validation des saisies
    if not nom or not courriel or not mot_de_passe:
        return jsonify({"erreur": "Nom, courriel et mot de passe sont obligatoires"}), 400
    if "@" not in courriel:
        return jsonify({"erreur": "Courriel invalide"}), 400
    if len(mot_de_passe) < 8:
        return jsonify({"erreur": "Le mot de passe doit contenir au moins 8 caracteres"}), 400

    connexion = connexion_db()
    try:
        curseur = connexion.execute(
            "INSERT INTO utilisateurs (nom, courriel, mot_de_passe_hash) VALUES (?, ?, ?)",
            (nom, courriel, generate_password_hash(mot_de_passe))
        )
        connexion.commit()
        nouvel_id = curseur.lastrowid
    except sqlite3.IntegrityError:
        # Contrainte UNIQUE sur le courriel
        return jsonify({"erreur": "Ce courriel est deja utilise"}), 400
    finally:
        connexion.close()

    # On ne renvoie jamais le hash du mot de passe
    return jsonify({"id": nouvel_id, "nom": nom, "courriel": courriel}), 201


# ------------------------------------------------------------
# POST /api/auth/connexion
# Corps JSON : courriel, mot_de_passe
# Meme message pour un courriel inconnu ou un mauvais mot de
# passe : on ne revele pas quels courriels existent.
# ------------------------------------------------------------
@app.route("/api/auth/connexion", methods=["POST"])
def connexion_utilisateur():
    donnees = request.get_json(silent=True) or {}
    courriel = (donnees.get("courriel") or "").strip().lower()
    mot_de_passe = donnees.get("mot_de_passe") or ""

    connexion = connexion_db()
    utilisateur = connexion.execute(
        "SELECT id, nom, photo, mot_de_passe_hash FROM utilisateurs WHERE courriel = ?",
        (courriel,)
    ).fetchone()
    connexion.close()

    if utilisateur is None or not check_password_hash(utilisateur["mot_de_passe_hash"], mot_de_passe):
        return jsonify({"erreur": "Courriel ou mot de passe invalide"}), 401

    return jsonify({
        "jeton": creer_jeton(utilisateur["id"]),
        "id": utilisateur["id"],
        "nom": utilisateur["nom"],
        "photo": utilisateur["photo"]
    }), 200


# ------------------------------------------------------------
# GET /api/utilisateurs/moi  (jeton requis)
# Renvoie le profil de l'utilisateur connecte.
# ------------------------------------------------------------
@app.route("/api/utilisateurs/moi", methods=["GET"])
@jeton_requis
def mon_profil():
    connexion = connexion_db()
    utilisateur = connexion.execute(
        "SELECT id, nom, courriel, photo, date_creation FROM utilisateurs WHERE id = ?",
        (g.utilisateur_id,)
    ).fetchone()
    connexion.close()

    if utilisateur is None:
        return jsonify({"erreur": "Utilisateur introuvable"}), 404
    return jsonify(dict(utilisateur)), 200


# ============================================================
# OUTILS COMMUNS AUX ROUTES DE SUIVI
# ============================================================

def maintenant():
    """Date et heure actuelles, format ISO (ex. 2026-12-05T14:30:00)."""
    return datetime.now().isoformat(timespec="seconds")


def trouver_membre(connexion, tontine_id, utilisateur_id):
    """Renvoie la ligne 'membres' de cet utilisateur dans cette tontine, ou None."""
    return connexion.execute(
        "SELECT id, role FROM membres WHERE tontine_id = ? AND utilisateur_id = ?",
        (tontine_id, utilisateur_id)
    ).fetchone()


def mettre_a_jour_retards(connexion, tontine_id):
    """
    Passe en 'en_retard' les cotisations encore 'en_attente' du tour
    en cours dont la date limite est depassee.
    Une cotisation 'signalee' n'est pas mise en retard : le membre
    a declare son paiement, il attend la confirmation.
    """
    connexion.execute("""
        UPDATE cotisations SET statut = 'en_retard'
        WHERE statut = 'en_attente'
          AND tour_id IN (SELECT id FROM tours
                          WHERE tontine_id = ? AND statut = 'en_cours'
                            AND date_limite < ?)
    """, (tontine_id, date.today().isoformat()))


def infos_cotisation(connexion, cotisation_id):
    """
    Renvoie la cotisation avec son tour, sa tontine et le proprietaire
    de la main, ou None si elle n'existe pas.
    """
    return connexion.execute("""
        SELECT c.id, c.statut, t.statut AS statut_tour, t.tontine_id,
               me.utilisateur_id AS proprietaire_id
        FROM cotisations c
        JOIN tours t   ON t.id = c.tour_id
        JOIN mains ma  ON ma.id = c.main_id
        JOIN membres me ON me.id = ma.membre_id
        WHERE c.id = ?
    """, (cotisation_id,)).fetchone()


# ------------------------------------------------------------
# GET /api/tontines/<id>/tableau-de-bord  (membre de la tontine)
# Tour en cours, pot, beneficiaire, date limite et cotisations.
# ------------------------------------------------------------
@app.route("/api/tontines/<int:tontine_id>/tableau-de-bord", methods=["GET"])
@jeton_requis
def tableau_de_bord(tontine_id):
    connexion = connexion_db()
    try:
        tontine = connexion.execute(
            "SELECT * FROM tontines WHERE id = ?", (tontine_id,)
        ).fetchone()
        if tontine is None:
            return jsonify({"erreur": "Tontine introuvable"}), 404

        membre = trouver_membre(connexion, tontine_id, g.utilisateur_id)
        if membre is None:
            return jsonify({"erreur": "Vous n'etes pas membre de cette tontine"}), 403

        # Les retards sont calcules a chaque consultation
        mettre_a_jour_retards(connexion, tontine_id)
        connexion.commit()

        nombre_tours = connexion.execute(
            "SELECT COUNT(*) FROM tours WHERE tontine_id = ?", (tontine_id,)
        ).fetchone()[0]

        tour = connexion.execute("""
            SELECT t.id, t.numero, t.date_limite,
                   u.id AS beneficiaire_id, u.nom AS beneficiaire_nom,
                   ma.numero AS beneficiaire_main
            FROM tours t
            JOIN mains ma   ON ma.id = t.main_beneficiaire_id
            JOIN membres me ON me.id = ma.membre_id
            JOIN utilisateurs u ON u.id = me.utilisateur_id
            WHERE t.tontine_id = ? AND t.statut = 'en_cours'
        """, (tontine_id,)).fetchone()

        cotisations = []
        if tour is not None:
            lignes = connexion.execute("""
                SELECT c.id, c.statut, c.montant_cents,
                       c.date_signalement, c.date_confirmation,
                       ma.numero AS main_numero,
                       u.id AS utilisateur_id, u.nom
                FROM cotisations c
                JOIN mains ma   ON ma.id = c.main_id
                JOIN membres me ON me.id = ma.membre_id
                JOIN utilisateurs u ON u.id = me.utilisateur_id
                WHERE c.tour_id = ?
                ORDER BY u.nom, ma.numero
            """, (tour["id"],)).fetchall()
            for ligne in lignes:
                cotisation = dict(ligne)
                # Permet a l'application d'afficher le bouton "J'ai paye"
                cotisation["est_a_moi"] = (ligne["utilisateur_id"] == g.utilisateur_id)
                cotisations.append(cotisation)
    finally:
        connexion.close()

    total_confirme = sum(c["montant_cents"] for c in cotisations
                         if c["statut"] == "confirmee")

    return jsonify({
        "tontine": dict(tontine),
        "mon_role": membre["role"],
        "nombre_tours": nombre_tours,
        "pot_cents": tontine["montant_cents"] * nombre_tours,  # regle 4
        "tour_en_cours": dict(tour) if tour else None,          # None = tontine terminee
        "cotisations": cotisations,
        "total_confirme_cents": total_confirme
    }), 200


# ------------------------------------------------------------
# PUT /api/cotisations/<id>/signaler
# Le membre declare avoir paye SA propre main ("J'ai paye").
# ------------------------------------------------------------
@app.route("/api/cotisations/<int:cotisation_id>/signaler", methods=["PUT"])
@jeton_requis
def signaler_paiement(cotisation_id):
    connexion = connexion_db()
    try:
        c = infos_cotisation(connexion, cotisation_id)
        if c is None:
            return jsonify({"erreur": "Cotisation introuvable"}), 404
        if c["proprietaire_id"] != g.utilisateur_id:
            return jsonify({"erreur": "Vous ne pouvez signaler que vos propres cotisations"}), 403
        if c["statut_tour"] != "en_cours":
            return jsonify({"erreur": "Ce tour n'est pas en cours"}), 400
        if c["statut"] not in ("en_attente", "en_retard"):
            return jsonify({"erreur": "Cette cotisation est deja signalee ou confirmee"}), 400

        connexion.execute(
            "UPDATE cotisations SET statut = 'signalee', date_signalement = ? WHERE id = ?",
            (maintenant(), cotisation_id)
        )
        connexion.commit()
    finally:
        connexion.close()
    return jsonify({"id": cotisation_id, "statut": "signalee"}), 200


# ------------------------------------------------------------
# PUT /api/cotisations/<id>/confirmer
# Seul l'organisateur de CETTE tontine confirme un paiement.
# Il peut confirmer directement un paiement non signale
# (ex. paiement remis en main propre).
# ------------------------------------------------------------
@app.route("/api/cotisations/<int:cotisation_id>/confirmer", methods=["PUT"])
@jeton_requis
def confirmer_paiement(cotisation_id):
    connexion = connexion_db()
    try:
        c = infos_cotisation(connexion, cotisation_id)
        if c is None:
            return jsonify({"erreur": "Cotisation introuvable"}), 404
        membre = trouver_membre(connexion, c["tontine_id"], g.utilisateur_id)
        if membre is None or membre["role"] != "organisateur":
            return jsonify({"erreur": "Seul l'organisateur peut confirmer un paiement"}), 403
        if c["statut_tour"] != "en_cours":
            return jsonify({"erreur": "Ce tour n'est pas en cours"}), 400
        if c["statut"] == "confirmee":
            return jsonify({"erreur": "Cette cotisation est deja confirmee"}), 400

        connexion.execute(
            """UPDATE cotisations
               SET statut = 'confirmee', date_confirmation = ?, confirme_par = ?
               WHERE id = ?""",
            (maintenant(), g.utilisateur_id, cotisation_id)
        )
        connexion.commit()
    finally:
        connexion.close()
    return jsonify({"id": cotisation_id, "statut": "confirmee"}), 200


# ------------------------------------------------------------
# PUT /api/tontines/<id>/cloturer-tour  (organisateur)
# Cloture le tour en cours si toutes ses cotisations sont
# confirmees, puis ouvre le tour suivant et cree ses cotisations.
# ------------------------------------------------------------
@app.route("/api/tontines/<int:tontine_id>/cloturer-tour", methods=["PUT"])
@jeton_requis
def cloturer_tour(tontine_id):
    connexion = connexion_db()
    try:
        membre = trouver_membre(connexion, tontine_id, g.utilisateur_id)
        if membre is None or membre["role"] != "organisateur":
            return jsonify({"erreur": "Seul l'organisateur peut cloturer un tour"}), 403

        tour = connexion.execute(
            "SELECT id, numero FROM tours WHERE tontine_id = ? AND statut = 'en_cours'",
            (tontine_id,)
        ).fetchone()
        if tour is None:
            return jsonify({"erreur": "Aucun tour en cours : la tontine est terminee"}), 400

        # Toutes les cotisations du tour doivent etre confirmees
        restantes = connexion.execute(
            "SELECT COUNT(*) FROM cotisations WHERE tour_id = ? AND statut != 'confirmee'",
            (tour["id"],)
        ).fetchone()[0]
        if restantes > 0:
            return jsonify({"erreur": f"{restantes} cotisation(s) ne sont pas encore confirmees"}), 400

        # 1. Cloture du tour en cours
        connexion.execute(
            "UPDATE tours SET statut = 'cloture', date_cloture = ? WHERE id = ?",
            (maintenant(), tour["id"])
        )

        # 2. Ouverture du tour suivant, s'il existe
        suivant = connexion.execute(
            "SELECT id, numero FROM tours WHERE tontine_id = ? AND numero = ?",
            (tontine_id, tour["numero"] + 1)
        ).fetchone()

        if suivant is not None:
            connexion.execute(
                "UPDATE tours SET statut = 'en_cours' WHERE id = ?", (suivant["id"],)
            )
            montant = connexion.execute(
                "SELECT montant_cents FROM tontines WHERE id = ?", (tontine_id,)
            ).fetchone()[0]
            mains = connexion.execute("""
                SELECT ma.id FROM mains ma
                JOIN membres me ON me.id = ma.membre_id
                WHERE me.tontine_id = ?
            """, (tontine_id,)).fetchall()
            # 3. Une cotisation en attente par main pour le nouveau tour
            for main in mains:
                connexion.execute(
                    "INSERT INTO cotisations (tour_id, main_id, montant_cents) VALUES (?, ?, ?)",
                    (suivant["id"], main["id"], montant)
                )

        connexion.commit()
    except sqlite3.IntegrityError as erreur:
        connexion.rollback()
        return jsonify({"erreur": f"Donnees invalides : {erreur}"}), 400
    finally:
        connexion.close()

    return jsonify({
        "tour_cloture": tour["numero"],
        "tour_suivant": suivant["numero"] if suivant else None,
        "tontine_terminee": suivant is None
    }), 200


# ------------------------------------------------------------
# GET /api/tontines/<id>/historique  (membre de la tontine)
# Tours clotures : beneficiaire, pot, date de cloture.
# ------------------------------------------------------------
@app.route("/api/tontines/<int:tontine_id>/historique", methods=["GET"])
@jeton_requis
def historique(tontine_id):
    connexion = connexion_db()
    try:
        if trouver_membre(connexion, tontine_id, g.utilisateur_id) is None:
            return jsonify({"erreur": "Vous n'etes pas membre de cette tontine"}), 403

        lignes = connexion.execute("""
            SELECT t.numero, t.date_limite, t.date_cloture,
                   u.nom AS beneficiaire_nom, ma.numero AS beneficiaire_main,
                   (SELECT SUM(montant_cents) FROM cotisations
                     WHERE tour_id = t.id AND statut = 'confirmee') AS pot_verse_cents
            FROM tours t
            JOIN mains ma   ON ma.id = t.main_beneficiaire_id
            JOIN membres me ON me.id = ma.membre_id
            JOIN utilisateurs u ON u.id = me.utilisateur_id
            WHERE t.tontine_id = ? AND t.statut = 'cloture'
            ORDER BY t.numero DESC
        """, (tontine_id,)).fetchall()
    finally:
        connexion.close()

    return jsonify([dict(l) for l in lignes]), 200    


# ------------------------------------------------------------
# GET /api/utilisateurs/recherche?courriel=...  (jeton requis)
# GET /api/utilisateurs/recherche?courriel=...  (jeton requis)
# Trouve un utilisateur par son courriel exact, pour l'ajouter
# comme membre d'une tontine.
# ------------------------------------------------------------
@app.route("/api/utilisateurs/recherche", methods=["GET"])
@jeton_requis
def rechercher_utilisateur():
    courriel = (request.args.get("courriel") or "").strip().lower()
    if not courriel:
        return jsonify({"erreur": "Le courriel est obligatoire"}), 400

    connexion = connexion_db()
    utilisateur = connexion.execute(
        "SELECT id, nom, courriel, photo FROM utilisateurs WHERE courriel = ?",
        (courriel,)
    ).fetchone()
    connexion.close()

    if utilisateur is None:
        return jsonify({"erreur": "Aucun utilisateur avec ce courriel"}), 404
    return jsonify(dict(utilisateur)), 200


# Valeurs permises (regles 1 et 5)
UNITES_VALIDES = ("jours", "semaines")
MODES_VALIDES = ("fixe", "inscription", "tirage")


def calculer_date_limite(date_debut, numero_tour, valeur, unite):
    """
    Date limite d'un tour : date de debut + (numero - 1) x frequence.
    Le tour 1 a pour date limite la date de debut.
    """
    jours_par_periode = valeur * (7 if unite == "semaines" else 1)
    return date_debut + timedelta(days=jours_par_periode * (numero_tour - 1))


# ------------------------------------------------------------
# POST /api/tontines  (jeton requis)
# Cree une tontine, ses membres, leurs mains, tous les tours et
# les cotisations du premier tour. La personne connectee devient
# l'organisatrice (regle 6).
# ------------------------------------------------------------
@app.route("/api/tontines", methods=["POST"])
@jeton_requis
def creer_tontine():
    d = request.get_json(silent=True) or {}
    nom = (d.get("nom") or "").strip()
    montant_cents = d.get("montant_cents")
    devise = (d.get("devise") or "").strip().upper()
    frequence_valeur = d.get("frequence_valeur")
    frequence_unite = d.get("frequence_unite")
    mode_ordre = d.get("mode_ordre")
    mains_max = d.get("mains_max", 1)
    membres = d.get("membres") or []

    # --- Regle 1 : nom, montant > 0, devise a 3 lettres, frequence ---
    if not nom:
        return jsonify({"erreur": "Le nom est obligatoire"}), 400
    if not isinstance(montant_cents, int) or montant_cents <= 0:
        return jsonify({"erreur": "Le montant doit etre superieur a 0"}), 400
    if len(devise) != 3 or not devise.isalpha():
        return jsonify({"erreur": "La devise doit etre un code de 3 lettres"}), 400
    if not isinstance(frequence_valeur, int) or frequence_valeur <= 0 \
            or frequence_unite not in UNITES_VALIDES:
        return jsonify({"erreur": "Frequence invalide"}), 400
    if mode_ordre not in MODES_VALIDES:
        return jsonify({"erreur": "Mode d'ordre invalide"}), 400
    if not isinstance(mains_max, int) or mains_max < 1:
        return jsonify({"erreur": "Le nombre de mains maximum doit etre au moins 1"}), 400
    try:
        date_debut = date.fromisoformat(d.get("date_debut") or "")
    except ValueError:
        return jsonify({"erreur": "Date de debut invalide (format AAAA-MM-JJ)"}), 400

    # --- Regles 2 et 3 : membres uniques, entre 1 et mains_max mains ---
    ids_vus = set()
    liste_membres = []  # (utilisateur_id, nombre_de_mains), dans l'ordre recu
    for m in membres:
        if not isinstance(m, dict):
            return jsonify({"erreur": "Format de membre invalide"}), 400
        utilisateur_id = m.get("utilisateur_id")
        nombre_mains = m.get("mains", 1)
        if not isinstance(utilisateur_id, int):
            return jsonify({"erreur": "Identifiant de membre invalide"}), 400
        if utilisateur_id in ids_vus:
            return jsonify({"erreur": "Un membre ne peut figurer qu'une fois"}), 400
        if not isinstance(nombre_mains, int) or not 1 <= nombre_mains <= mains_max:
            return jsonify({"erreur": f"Chaque membre doit avoir entre 1 et {mains_max} main(s)"}), 400
        ids_vus.add(utilisateur_id)
        liste_membres.append((utilisateur_id, nombre_mains))

    # Regle 6 : l'organisatrice fait partie des membres
    if g.utilisateur_id not in ids_vus:
        liste_membres.insert(0, (g.utilisateur_id, 1))

    # Regle 2 : au moins 2 membres
    if len(liste_membres) < 2:
        return jsonify({"erreur": "Une tontine compte au moins 2 membres"}), 400

    connexion = connexion_db()
    try:
        # Chaque membre doit avoir un compte
        for utilisateur_id, _ in liste_membres:
            existe = connexion.execute(
                "SELECT 1 FROM utilisateurs WHERE id = ?", (utilisateur_id,)
            ).fetchone()
            if existe is None:
                return jsonify({"erreur": f"Utilisateur {utilisateur_id} introuvable"}), 400

        # 1. La tontine
        tontine_id = connexion.execute(
            """INSERT INTO tontines (nom, montant_cents, devise, frequence_valeur,
                                     frequence_unite, date_debut, mode_ordre, mains_max)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?)""",
            (nom, montant_cents, devise, frequence_valeur, frequence_unite,
             date_debut.isoformat(), mode_ordre, mains_max)
        ).lastrowid

        # 2. Les membres et leurs mains, dans l'ordre d'inscription
        mains_ordonnees = []
        for utilisateur_id, nombre_mains in liste_membres:
            role = "organisateur" if utilisateur_id == g.utilisateur_id else "membre"
            membre_id = connexion.execute(
                "INSERT INTO membres (tontine_id, utilisateur_id, role) VALUES (?, ?, ?)",
                (tontine_id, utilisateur_id, role)
            ).lastrowid
            for numero in range(1, nombre_mains + 1):
                main_id = connexion.execute(
                    "INSERT INTO mains (membre_id, numero) VALUES (?, ?)",
                    (membre_id, numero)
                ).lastrowid
                mains_ordonnees.append(main_id)

        # 3. Regle 5 : ordre des beneficiaires
        #    fixe / inscription : l'ordre de la liste recue
        #    tirage : ordre aleatoire
        if mode_ordre == "tirage":
            random.shuffle(mains_ordonnees)

        # 4. Regle 4 : un tour par main ; le premier est "en cours"
        premier_tour_id = None
        for index, main_id in enumerate(mains_ordonnees):
            numero_tour = index + 1
            statut = "en_cours" if numero_tour == 1 else "a_venir"
            limite = calculer_date_limite(date_debut, numero_tour,
                                          frequence_valeur, frequence_unite)
            tour_id = connexion.execute(
                """INSERT INTO tours (tontine_id, numero, main_beneficiaire_id,
                                      date_limite, statut)
                   VALUES (?, ?, ?, ?, ?)""",
                (tontine_id, numero_tour, main_id, limite.isoformat(), statut)
            ).lastrowid
            if numero_tour == 1:
                premier_tour_id = tour_id

        # 5. Cotisations du premier tour : une par main, en attente
        for main_id in mains_ordonnees:
            connexion.execute(
                "INSERT INTO cotisations (tour_id, main_id, montant_cents) VALUES (?, ?, ?)",
                (premier_tour_id, main_id, montant_cents)
            )

        connexion.commit()
    except sqlite3.IntegrityError as erreur:
        # Une contrainte de la base a refuse les donnees : on annule tout
        connexion.rollback()
        return jsonify({"erreur": f"Donnees invalides : {erreur}"}), 400
    finally:
        connexion.close()

    nombre_tours = len(mains_ordonnees)
    return jsonify({
        "id": tontine_id,
        "nombre_tours": nombre_tours,
        "pot_cents": montant_cents * nombre_tours  # regle 4
    }), 201


# ------------------------------------------------------------
# GET /api/tontines  (jeton requis)
# Liste les tontines dont la personne connectee est membre,
# avec sa progression (tours clotures / nombre de tours).
# ------------------------------------------------------------
@app.route("/api/tontines", methods=["GET"])
@jeton_requis
def mes_tontines():
    connexion = connexion_db()
    lignes = connexion.execute("""
        SELECT t.id, t.nom, t.montant_cents, t.devise,
               t.frequence_valeur, t.frequence_unite, t.date_debut, m.role,
               (SELECT COUNT(*) FROM tours WHERE tontine_id = t.id) AS nombre_tours,
               (SELECT COUNT(*) FROM tours
                 WHERE tontine_id = t.id AND statut = 'cloture') AS tours_clotures,
               (SELECT numero FROM tours
                 WHERE tontine_id = t.id AND statut = 'en_cours') AS tour_en_cours
        FROM tontines t
        JOIN membres m ON m.tontine_id = t.id
        WHERE m.utilisateur_id = ?
        ORDER BY t.id DESC
    """, (g.utilisateur_id,)).fetchall()
    connexion.close()

    resultat = []
    for ligne in lignes:
        tontine = dict(ligne)
        # Regle 4 : pot = montant x nombre de mains (= nombre de tours)
        tontine["pot_cents"] = tontine["montant_cents"] * tontine["nombre_tours"]
        resultat.append(tontine)
       return jsonify(resultat), 200


# ------------------------------------------------------------
# Lancement : cree les tables, puis demarre le serveur.
# host="0.0.0.0" : accepte l'emulateur et un telephone sur le
# meme reseau Wi-Fi
# ------------------------------------------------------------
if __name__ == "__main__":
    creer_tables()
    app.run(host="0.0.0.0", port=5000, debug=True)