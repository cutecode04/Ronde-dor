# ============================================================
# Ronde d'Or - API REST
# Auteure : Bernadine Ongoundou Mouassa
# Cours : Developpement mobile Android (420-DA4-AS)
# Role du fichier : point d'entree de l'API Flask
# ============================================================

import os
import json
import sqlite3
import random
import secrets
import smtplib
import urllib.request
import urllib.parse
import urllib.error
import uuid
import base64
from email.message import EmailMessage
from datetime import date, datetime, timedelta, timezone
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

    # Migration : ajoute le pays et la devise par defaut aux comptes
    # existants (ALTER TABLE seulement si la colonne manque encore)
    colonnes = [c["name"] for c in connexion.execute("PRAGMA table_info(utilisateurs)")]
    if "pays" not in colonnes:
        connexion.execute("ALTER TABLE utilisateurs ADD COLUMN pays TEXT NOT NULL DEFAULT 'CA'")
    if "devise" not in colonnes:
        connexion.execute("ALTER TABLE utilisateurs ADD COLUMN devise TEXT NOT NULL DEFAULT 'CAD'")
    # invite = 1 : compte cree par une invitation, pas encore active
    if "invite" not in colonnes:
        connexion.execute("ALTER TABLE utilisateurs ADD COLUMN invite INTEGER NOT NULL DEFAULT 0")
    # Comment recevoir l'argent du pot : moyen choisi selon le pays
    # (Interac, Orange Money, Wave, MTN MoMo, Wero...) et identifiant
    # (courriel ou numero de telephone)
    for colonne in ("moyen_paiement", "identifiant_paiement"):
        if colonne not in colonnes:
            connexion.execute(f"ALTER TABLE utilisateurs ADD COLUMN {colonne} TEXT")
    # Photo de profil (image JPEG reduite, partagee avec les membres des memes tontines)
    if "photo_image" not in colonnes:
        connexion.execute("ALTER TABLE utilisateurs ADD COLUMN photo_image BLOB")

    # Mode de paiement indique par le membre ("J'ai paye" : interac, wave...)
    colonnes_cotisations = [c["name"] for c in connexion.execute("PRAGMA table_info(cotisations)")]
    if "mode_paiement" not in colonnes_cotisations:
        connexion.execute("ALTER TABLE cotisations ADD COLUMN mode_paiement TEXT")

    # Codes d'invitation (QR code) : valables 7 jours
    connexion.execute("""
        CREATE TABLE IF NOT EXISTS codes_invitation (
            code TEXT PRIMARY KEY,
            tontine_id INTEGER NOT NULL,
            expire_le TEXT NOT NULL,
            FOREIGN KEY (tontine_id) REFERENCES tontines(id)
        )
    """)

    # Notifications de chaque personne. Le texte n'est PAS stocke :
    # l'application le compose dans la langue choisie a partir de "donnees".
    connexion.execute("""
        CREATE TABLE IF NOT EXISTS notifications (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            utilisateur_id INTEGER NOT NULL,
            type TEXT NOT NULL,
            donnees TEXT NOT NULL,
            tontine_id INTEGER,
            date_creation TEXT NOT NULL,
            lue INTEGER NOT NULL DEFAULT 0,
            FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id)
        )
    """)

    # Codes de reinitialisation du mot de passe (hache, 15 minutes)
    connexion.execute("""
        CREATE TABLE IF NOT EXISTS codes_reinitialisation (
            courriel TEXT PRIMARY KEY,
            code_hash TEXT NOT NULL,
            expire_le TEXT NOT NULL,
            essais INTEGER NOT NULL DEFAULT 0
        )
    """)

    # Messages du tchat d'une tontine
    connexion.execute("""
        CREATE TABLE IF NOT EXISTS messages (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            tontine_id INTEGER NOT NULL,
            utilisateur_id INTEGER NOT NULL,
            texte TEXT NOT NULL CHECK (length(texte) BETWEEN 1 AND 1000),
            date_envoi TEXT NOT NULL,
            FOREIGN KEY (tontine_id) REFERENCES tontines(id),
            FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id)
        )
    """)

    # Demandes de paiement MTN Mobile Money (une par essai de paiement)
    connexion.execute("""
        CREATE TABLE IF NOT EXISTS paiements_momo (
            reference TEXT PRIMARY KEY,
            cotisation_id INTEGER NOT NULL,
            utilisateur_id INTEGER NOT NULL,
            numero TEXT NOT NULL,
            montant_cents INTEGER NOT NULL,
            devise TEXT NOT NULL,
            mode TEXT NOT NULL,
            operateur TEXT NOT NULL DEFAULT 'mtn',
            statut TEXT NOT NULL DEFAULT 'PENDING'
                CHECK (statut IN ('PENDING', 'SUCCESSFUL', 'FAILED')),
            raison TEXT,
            transaction_id TEXT,
            date_creation TEXT NOT NULL,
            date_maj TEXT,
            FOREIGN KEY (cotisation_id) REFERENCES cotisations(id),
            FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id)
        )
    """)
    # Base creee avant l'ajout d'Airtel Money : colonne operateur
    if "operateur" not in [c["name"] for c in connexion.execute("PRAGMA table_info(paiements_momo)")]:
        connexion.execute("ALTER TABLE paiements_momo ADD COLUMN operateur TEXT NOT NULL DEFAULT 'mtn'")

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


def codes_valides(pays, devise):
    """Pays : 2 lettres (ex. CA, CG). Devise : 3 lettres (ex. CAD, XAF)."""
    return (len(pays) == 2 and pays.isalpha() and pays.isascii()
            and len(devise) == 3 and devise.isalpha() and devise.isascii())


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
    # Pays (code ISO a 2 lettres) et devise (ISO a 3 lettres) : optionnels
    # Version Congo : Congo-Brazzaville et franc CFA par defaut
    pays = (donnees.get("pays") or "CG").strip().upper()
    devise = (donnees.get("devise") or "XAF").strip().upper()

    # Validation des saisies
    if not codes_valides(pays, devise):
        return jsonify({"erreur": "Pays ou devise invalide"}), 400
    if not nom or not courriel or not mot_de_passe:
        return jsonify({"erreur": "Nom, courriel et mot de passe sont obligatoires"}), 400
    if "@" not in courriel:
        return jsonify({"erreur": "Courriel invalide"}), 400
    if len(mot_de_passe) < 8:
        return jsonify({"erreur": "Le mot de passe doit contenir au moins 8 caracteres"}), 400

    connexion = connexion_db()
    try:
        # La personne a ete invitee dans une tontine avant d'avoir un compte :
        # on ACTIVE ce compte (elle retrouve directement ses tontines)
        invite = connexion.execute(
            "SELECT id FROM utilisateurs WHERE courriel = ? AND invite = 1", (courriel,)
        ).fetchone()
        if invite is not None:
            connexion.execute(
                "UPDATE utilisateurs SET nom = ?, mot_de_passe_hash = ?, pays = ?, devise = ?, invite = 0 WHERE id = ?",
                (nom, generate_password_hash(mot_de_passe), pays, devise, invite["id"])
            )
            connexion.commit()
            nouvel_id = invite["id"]
        else:
            curseur = connexion.execute(
                "INSERT INTO utilisateurs (nom, courriel, mot_de_passe_hash, pays, devise) VALUES (?, ?, ?, ?, ?)",
                (nom, courriel, generate_password_hash(mot_de_passe), pays, devise)
            )
            connexion.commit()
            nouvel_id = curseur.lastrowid
    except sqlite3.IntegrityError:
        # Contrainte UNIQUE sur le courriel
        return jsonify({"erreur": "Ce courriel est deja utilise"}), 400
    finally:
        connexion.close()

    # On ne renvoie jamais le hash du mot de passe
    return jsonify({"id": nouvel_id, "nom": nom, "courriel": courriel,
                    "pays": pays, "devise": devise}), 201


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
        "SELECT id, nom, photo, mot_de_passe_hash, invite FROM utilisateurs WHERE courriel = ?",
        (courriel,)
    ).fetchone()
    connexion.close()

    # Un compte invite n'a pas encore de mot de passe : on ne peut pas s'y connecter
    if (utilisateur is None or utilisateur["invite"] == 1
            or not check_password_hash(utilisateur["mot_de_passe_hash"], mot_de_passe)):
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
    try:
        utilisateur = connexion.execute(
            "SELECT id, nom, courriel, photo, pays, devise, moyen_paiement, identifiant_paiement, "
            "date_creation FROM utilisateurs WHERE id = ?",
            (g.utilisateur_id,)
        ).fetchone()
        if utilisateur is None:
            return jsonify({"erreur": "Utilisateur introuvable"}), 404

        profil = dict(utilisateur)
        # Petites statistiques affichees sur l'ecran Profil
        profil["tontines_organisees"] = connexion.execute(
            "SELECT COUNT(*) FROM membres WHERE utilisateur_id = ? AND role = 'organisateur'",
            (g.utilisateur_id,)
        ).fetchone()[0]
        profil["cotisations_confirmees"] = connexion.execute("""
            SELECT COUNT(*) FROM cotisations c
            JOIN mains ma   ON ma.id = c.main_id
            JOIN membres me ON me.id = ma.membre_id
            WHERE me.utilisateur_id = ? AND c.statut = 'confirmee'
        """, (g.utilisateur_id,)).fetchone()[0]
    finally:
        connexion.close()
    return jsonify(profil), 200


# ------------------------------------------------------------
# PUT /api/utilisateurs/moi  (jeton requis)
# Corps JSON (tout est optionnel) : nom, pays, devise
# Modifie le profil de la personne connectee.
# ------------------------------------------------------------
@app.route("/api/utilisateurs/moi", methods=["PUT"])
@jeton_requis
def modifier_profil():
    donnees = lire_json()
    connexion = connexion_db()
    try:
        actuel = connexion.execute(
            "SELECT nom, pays, devise, moyen_paiement, identifiant_paiement "
            "FROM utilisateurs WHERE id = ?", (g.utilisateur_id,)
        ).fetchone()
        if actuel is None:
            return jsonify({"erreur": "Utilisateur introuvable"}), 404

        nom = (donnees.get("nom") or actuel["nom"]).strip()
        pays = (donnees.get("pays") or actuel["pays"]).strip().upper()
        devise = (donnees.get("devise") or actuel["devise"]).strip().upper()
        if not nom:
            return jsonify({"erreur": "Le nom est obligatoire"}), 400
        if not codes_valides(pays, devise):
            return jsonify({"erreur": "Pays ou devise invalide"}), 400

        # Moyen pour recevoir le pot (une chaine vide efface la valeur)
        def champ(cle, maximum):
            if cle not in donnees:
                return actuel[cle]
            valeur = (donnees.get(cle) or "").strip()
            return valeur[:maximum] or None
        moyen = champ("moyen_paiement", 30)
        identifiant = champ("identifiant_paiement", 120)
        if moyen and not all(c.isalnum() or c == "_" for c in moyen):
            return jsonify({"erreur": "Moyen de paiement invalide"}), 400

        connexion.execute(
            "UPDATE utilisateurs SET nom = ?, pays = ?, devise = ?, moyen_paiement = ?, "
            "identifiant_paiement = ? WHERE id = ?",
            (nom, pays, devise, moyen, identifiant, g.utilisateur_id)
        )
        connexion.commit()
        profil = connexion.execute(
            "SELECT id, nom, courriel, photo, pays, devise, moyen_paiement, identifiant_paiement "
            "FROM utilisateurs WHERE id = ?",
            (g.utilisateur_id,)
        ).fetchone()
    finally:
        connexion.close()
    return jsonify(dict(profil)), 200


# ============================================================
# OUTILS COMMUNS AUX ROUTES DE SUIVI
# ============================================================

def notifier(connexion, utilisateur_id, type_notif, donnees, tontine_id=None):
    """Ajoute une notification (texte compose par l'application selon la langue)."""
    connexion.execute(
        "INSERT INTO notifications (utilisateur_id, type, donnees, tontine_id, date_creation) VALUES (?, ?, ?, ?, ?)",
        (utilisateur_id, type_notif, json.dumps(donnees, ensure_ascii=False), tontine_id, maintenant())
    )


def notifier_membres(connexion, tontine_id, type_notif, donnees, sauf=None):
    """Notifie tous les membres d'une tontine (sauf une personne)."""
    for ligne in connexion.execute(
            "SELECT utilisateur_id FROM membres WHERE tontine_id = ?", (tontine_id,)).fetchall():
        if ligne["utilisateur_id"] != sauf:
            notifier(connexion, ligne["utilisateur_id"], type_notif, donnees, tontine_id)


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
                       c.date_signalement, c.date_confirmation, c.mode_paiement,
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

        # Mode indique par le membre (ex. "interac", "wave", "especes") : optionnel
        mode = (lire_json().get("mode") or "").strip()[:30] or None
        connexion.execute(
            "UPDATE cotisations SET statut = 'signalee', date_signalement = ?, mode_paiement = ? WHERE id = ?",
            (maintenant(), mode, cotisation_id)
        )
        # L'organisatrice est prevenue : "Joel a paye 50 CAD"
        d = connexion.execute("""
            SELECT u.nom, c.montant_cents, tn.devise, tn.nom AS tontine_nom, t.numero
            FROM cotisations c JOIN tours t ON t.id = c.tour_id JOIN tontines tn ON tn.id = t.tontine_id
            JOIN utilisateurs u ON u.id = ? WHERE c.id = ?
        """, (g.utilisateur_id, cotisation_id)).fetchone()
        organisateur = connexion.execute(
            "SELECT utilisateur_id FROM membres WHERE tontine_id = ? AND role = 'organisateur'", (c["tontine_id"],)
        ).fetchone()
        if organisateur and organisateur["utilisateur_id"] != g.utilisateur_id:
            notifier(connexion, organisateur["utilisateur_id"], "paiement_signale",
                     {"nom": d["nom"], "montant_cents": d["montant_cents"], "devise": d["devise"],
                      "tontine": d["tontine_nom"], "tour": d["numero"]}, c["tontine_id"])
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
        # Le membre est prevenu : "Paiement confirme"
        d = connexion.execute("""
            SELECT u.nom AS organisateur, c.montant_cents, tn.devise, tn.nom AS tontine_nom, t.numero
            FROM cotisations c JOIN tours t ON t.id = c.tour_id JOIN tontines tn ON tn.id = t.tontine_id
            JOIN utilisateurs u ON u.id = ? WHERE c.id = ?
        """, (g.utilisateur_id, cotisation_id)).fetchone()
        if c["proprietaire_id"] != g.utilisateur_id:
            notifier(connexion, c["proprietaire_id"], "paiement_confirme",
                     {"nom": d["organisateur"], "montant_cents": d["montant_cents"], "devise": d["devise"],
                      "tontine": d["tontine_nom"], "tour": d["numero"]}, c["tontine_id"])
        connexion.commit()
    finally:
        connexion.close()
    return jsonify({"id": cotisation_id, "statut": "confirmee"}), 200


# ============================================================
# PAIEMENT MTN MOBILE MONEY (Congo-Brazzaville)
#
# Le membre touche "Payer avec MTN MoMo" : le serveur envoie une
# demande de paiement (requesttopay) a MTN ; le membre valide sur
# son telephone avec son code MoMo ; quand MTN repond SUCCESSFUL,
# la cotisation est confirmee AUTOMATIQUEMENT (plus besoin de
# l'organisatrice). L'argent arrive sur le compte marchand MTN.
#
# Deux modes :
#  - "sandbox"    : vraie API de test MTN (momodeveloper.mtn.com),
#                   aucun vrai argent. Il faut la cle d'abonnement
#                   "Collections" dans RONDE_DOR_MOMO_CLE.
#  - "simulation" : sans cle, le serveur imite MTN (demo hors ligne).
#                   Un numero qui finit par 0 simule un refus.
# La production (vrais FCFA) demandera un compte marchand MTN Congo.
# ============================================================
MOMO_URL = os.environ.get("RONDE_DOR_MOMO_URL", "https://sandbox.momodeveloper.mtn.com")
DOSSIER_API = os.path.dirname(os.path.abspath(__file__))
_jeton_momo = {"valeur": None, "expire": 0.0}


def momo_cle():
    return os.environ.get("RONDE_DOR_MOMO_CLE", "").strip()


def momo_mode():
    """sandbox si la cle MTN est configuree, sinon simulation."""
    mode = os.environ.get("RONDE_DOR_MOMO_MODE", "").strip().lower()
    if mode in ("sandbox", "simulation"):
        return mode
    return "sandbox" if momo_cle() else "simulation"


def appel_momo(methode, chemin, entetes=None, corps=None):
    """Appel HTTP vers l'API MTN ; renvoie (code, json ou None)."""
    donnees = json.dumps(corps).encode() if corps is not None else (b"" if methode == "POST" else None)
    requete = urllib.request.Request(MOMO_URL + chemin, data=donnees, method=methode)
    requete.add_header("Ocp-Apim-Subscription-Key", momo_cle())
    if corps is not None:
        requete.add_header("Content-Type", "application/json")
    for cle, valeur in (entetes or {}).items():
        requete.add_header(cle, valeur)
    try:
        with urllib.request.urlopen(requete, timeout=15) as reponse:
            texte = reponse.read().decode() or "null"
            return reponse.status, json.loads(texte)
    except urllib.error.HTTPError as erreur:
        try:
            return erreur.code, json.loads(erreur.read().decode() or "null")
        except ValueError:
            return erreur.code, None


def identifiants_sandbox():
    """
    Utilisateur d'API de la sandbox MTN : cree une seule fois, puis garde
    dans api/momo_sandbox.json (fichier prive, exclu de Git).
    """
    fichier = os.path.join(DOSSIER_API, "momo_sandbox.json")
    if os.path.exists(fichier):
        with open(fichier, encoding="utf-8") as f:
            return json.load(f)
    utilisateur = str(uuid.uuid4())
    code, _ = appel_momo("POST", "/v1_0/apiuser", {"X-Reference-Id": utilisateur},
                         {"providerCallbackHost": "localhost"})
    if code not in (201, 409):
        raise RuntimeError(f"Creation de l'utilisateur MTN refusee ({code})")
    code, reponse = appel_momo("POST", f"/v1_0/apiuser/{utilisateur}/apikey")
    if code != 201 or not reponse:
        raise RuntimeError(f"Creation de la cle MTN refusee ({code})")
    identifiants = {"utilisateur": utilisateur, "cle_api": reponse["apiKey"]}
    with open(fichier, "w", encoding="utf-8") as f:
        json.dump(identifiants, f)
    return identifiants


def jeton_momo():
    """Jeton d'acces MTN (valable une heure), garde en memoire."""
    if _jeton_momo["valeur"] and _jeton_momo["expire"] > datetime.now().timestamp() + 60:
        return _jeton_momo["valeur"]
    ids = identifiants_sandbox()
    auth = base64.b64encode(f"{ids['utilisateur']}:{ids['cle_api']}".encode()).decode()
    code, reponse = appel_momo("POST", "/collection/token/", {"Authorization": "Basic " + auth})
    if code != 200 or not reponse:
        raise RuntimeError(f"Jeton MTN refuse ({code})")
    _jeton_momo["valeur"] = reponse["access_token"]
    _jeton_momo["expire"] = datetime.now().timestamp() + int(reponse.get("expires_in", 3600))
    return _jeton_momo["valeur"]


def numero_mtn_valide(numero):
    """Numero MTN Congo : 06 + 7 chiffres, avec ou sans l'indicatif 242."""
    chiffres = "".join(ch for ch in numero if ch.isdigit())
    if chiffres.startswith("242"):
        chiffres = chiffres[3:]
    if len(chiffres) == 9 and chiffres.startswith("06"):
        return "242" + chiffres
    if momo_mode() == "sandbox" and chiffres.startswith("467331234") and len(chiffres) == 11:
        return chiffres  # numeros de test officiels de la sandbox MTN
    return None


def numero_airtel_valide(numero):
    """Numero Airtel Congo : 05 ou 04 + 7 chiffres, avec ou sans l'indicatif 242."""
    chiffres = "".join(ch for ch in numero if ch.isdigit())
    if chiffres.startswith("242"):
        chiffres = chiffres[3:]
    if len(chiffres) == 9 and chiffres[:2] in ("05", "04"):
        return "242" + chiffres
    return None


# Les deux operateurs du Congo : nom affiche et code du mode de paiement
OPERATEURS = {
    "mtn": {"nom": "MTN MoMo", "code": "mtn_momo", "exemple": "06 123 45 67"},
    "airtel": {"nom": "Airtel Money", "code": "airtel_money", "exemple": "05 123 45 67"},
}


def mode_operateur(operateur):
    """MTN : sandbox si une cle est fournie. Airtel : simulation seulement
    (l'API Airtel Africa demande un compte marchand)."""
    return momo_mode() if operateur == "mtn" else "simulation"


def confirmer_par_momo(connexion, paiement):
    """La cotisation passe a 'confirmee' et les personnes sont prevenues."""
    operateur = OPERATEURS.get(paiement["operateur"], OPERATEURS["mtn"])
    c = connexion.execute("""
        SELECT c.id, c.statut, c.montant_cents, t.numero AS tour, t.tontine_id,
               tn.devise, tn.nom AS tontine_nom, u.nom AS payeur
        FROM cotisations c JOIN tours t ON t.id = c.tour_id
        JOIN tontines tn ON tn.id = t.tontine_id
        JOIN utilisateurs u ON u.id = ?
        WHERE c.id = ?
    """, (paiement["utilisateur_id"], paiement["cotisation_id"])).fetchone()
    if c is None or c["statut"] == "confirmee":
        return
    connexion.execute("""
        UPDATE cotisations SET statut = 'confirmee', mode_paiement = ?,
               date_signalement = COALESCE(date_signalement, ?), date_confirmation = ?
        WHERE id = ?
    """, (operateur["code"], maintenant(), maintenant(), c["id"]))
    donnees = {"nom": operateur["nom"], "montant_cents": c["montant_cents"], "devise": c["devise"],
               "tontine": c["tontine_nom"], "tour": c["tour"]}
    notifier(connexion, paiement["utilisateur_id"], "paiement_confirme", donnees, c["tontine_id"])
    organisatrices = connexion.execute(
        "SELECT utilisateur_id FROM membres WHERE tontine_id = ? AND role = 'organisateur' AND utilisateur_id != ?",
        (c["tontine_id"], paiement["utilisateur_id"])).fetchall()
    for o in organisatrices:
        notifier(connexion, o["utilisateur_id"], "paiement_signale",
                 {**donnees, "nom": c["payeur"]}, c["tontine_id"])


@app.route("/api/momo/mode", methods=["GET"])
@jeton_requis
def mode_momo():
    """Indique a l'application le mode de chaque operateur (sandbox ou simulation)."""
    return jsonify({"mode": momo_mode(), "airtel": mode_operateur("airtel")}), 200


# ------------------------------------------------------------
# POST /api/cotisations/<id>/momo
#   {"numero": "06 123 45 67", "operateur": "mtn"}   ou "airtel" (05 / 04)
# Lance le paiement Mobile Money de MA cotisation.
# ------------------------------------------------------------
@app.route("/api/cotisations/<int:cotisation_id>/momo", methods=["POST"])
@jeton_requis
def payer_momo(cotisation_id):
    corps = request.get_json(silent=True) or {}
    operateur = str(corps.get("operateur") or "mtn").lower()
    if operateur not in OPERATEURS:
        return jsonify({"erreur": "Operateur inconnu (mtn ou airtel)"}), 400
    valider = numero_mtn_valide if operateur == "mtn" else numero_airtel_valide
    numero = valider(str(corps.get("numero", "")))
    if numero is None:
        return jsonify({"erreur": f"Numero {OPERATEURS[operateur]['nom']} invalide "
                                  f"(ex. {OPERATEURS[operateur]['exemple']})"}), 400
    connexion = connexion_db()
    try:
        c = infos_cotisation(connexion, cotisation_id)
        if c is None:
            return jsonify({"erreur": "Cotisation introuvable"}), 404
        if c["proprietaire_id"] != g.utilisateur_id:
            return jsonify({"erreur": "Ce n'est pas votre cotisation"}), 403
        if c["statut_tour"] != "en_cours" or c["statut"] not in ("en_attente", "en_retard", "signalee"):
            return jsonify({"erreur": "Cette cotisation ne peut pas etre payee"}), 400
        ligne = connexion.execute("""
            SELECT c.montant_cents, tn.devise, tn.nom, t.numero
            FROM cotisations c JOIN tours t ON t.id = c.tour_id JOIN tontines tn ON tn.id = t.tontine_id
            WHERE c.id = ?""", (cotisation_id,)).fetchone()
        mode = mode_operateur(operateur)
        reference = str(uuid.uuid4())
        if mode == "sandbox":
            # La sandbox MTN n'accepte que l'euro ; en production ce sera "XAF"
            montant = str(max(1, ligne["montant_cents"] // 100))
            try:
                code, _ = appel_momo("POST", "/collection/v1_0/requesttopay", {
                    "Authorization": "Bearer " + jeton_momo(),
                    "X-Reference-Id": reference,
                    "X-Target-Environment": "sandbox",
                }, {
                    "amount": montant, "currency": "EUR",
                    "externalId": f"RDO-C{cotisation_id}",
                    "payer": {"partyIdType": "MSISDN", "partyId": numero},
                    "payerMessage": f"Ronde d'Or : {ligne['nom']}, tour {ligne['numero']}",
                    "payeeNote": f"Cotisation {cotisation_id}",
                })
            except (RuntimeError, OSError) as erreur:
                return jsonify({"erreur": f"MTN MoMo injoignable : {erreur}"}), 502
            if code != 202:
                return jsonify({"erreur": f"MTN a refuse la demande ({code})"}), 502
        connexion.execute("""
            INSERT INTO paiements_momo (reference, cotisation_id, utilisateur_id, numero, montant_cents,
                                        devise, mode, operateur, date_creation)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
        """, (reference, cotisation_id, g.utilisateur_id, numero, ligne["montant_cents"],
              ligne["devise"], mode, operateur, maintenant()))
        connexion.commit()
    finally:
        connexion.close()
    return jsonify({"reference": reference, "statut": "PENDING", "mode": mode, "operateur": operateur}), 202


# ------------------------------------------------------------
# GET /api/momo/<reference>  : etat du paiement (l'application
# le demande toutes les 3 secondes). SUCCESSFUL => cotisation confirmee.
# ------------------------------------------------------------
@app.route("/api/momo/<reference>", methods=["GET"])
@jeton_requis
def statut_momo(reference):
    connexion = connexion_db()
    try:
        p = connexion.execute("SELECT * FROM paiements_momo WHERE reference = ?", (reference,)).fetchone()
        if p is None or p["utilisateur_id"] != g.utilisateur_id:
            return jsonify({"erreur": "Paiement introuvable"}), 404
        statut, raison, transaction = p["statut"], p["raison"], p["transaction_id"]
        if statut == "PENDING":
            if p["mode"] == "simulation":
                # Simulation : le "telephone" valide apres le premier controle ;
                # un numero qui finit par 0 simule un refus du membre.
                if p["numero"].endswith("0"):
                    statut, raison = "FAILED", "APPROVAL_REJECTED"
                else:
                    statut, transaction = "SUCCESSFUL", "SIM-" + reference[:8]
            else:
                try:
                    code, r = appel_momo("GET", f"/collection/v1_0/requesttopay/{reference}", {
                        "Authorization": "Bearer " + jeton_momo(), "X-Target-Environment": "sandbox"})
                except (RuntimeError, OSError):
                    code, r = 0, None
                if code == 200 and r:
                    statut = r.get("status", "PENDING")
                    if statut not in ("PENDING", "SUCCESSFUL", "FAILED"):
                        statut = "PENDING"
                    raison = (r.get("reason") or {}).get("code") if isinstance(r.get("reason"), dict) else r.get("reason")
                    transaction = r.get("financialTransactionId")
            if statut != "PENDING":
                connexion.execute("""
                    UPDATE paiements_momo SET statut = ?, raison = ?, transaction_id = ?, date_maj = ?
                    WHERE reference = ?""", (statut, raison, transaction, maintenant(), reference))
                if statut == "SUCCESSFUL":
                    confirmer_par_momo(connexion, p)
                connexion.commit()
    finally:
        connexion.close()
    return jsonify({"reference": reference, "statut": statut, "raison": raison,
                    "transaction_id": transaction, "cotisation_id": p["cotisation_id"]}), 200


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

        # Tout le monde est prevenu : "Bernadine a recu 300 CAD"
        info = connexion.execute("""
            SELECT u.nom, tn.nom AS tontine_nom, tn.devise,
                   (SELECT COALESCE(SUM(montant_cents), 0) FROM cotisations WHERE tour_id = t.id) AS pot
            FROM tours t JOIN tontines tn ON tn.id = t.tontine_id
            JOIN mains ma ON ma.id = t.main_beneficiaire_id JOIN membres me ON me.id = ma.membre_id
            JOIN utilisateurs u ON u.id = me.utilisateur_id WHERE t.id = ?
        """, (tour["id"],)).fetchone()
        notifier_membres(connexion, tontine_id, "tour_cloture",
                         {"nom": info["nom"], "montant_cents": info["pot"], "devise": info["devise"],
                          "tontine": info["tontine_nom"], "tour": tour["numero"]})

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


# ------------------------------------------------------------
# POST /api/utilisateurs/inviter  (jeton requis)
# Corps JSON : courriel
# Trouve le compte de ce courriel ; s'il n'existe pas, cree un
# compte "invite" (sans mot de passe) pour pouvoir l'ajouter a
# une tontine. La personne l'active en s'inscrivant avec ce courriel.
# ------------------------------------------------------------
@app.route("/api/utilisateurs/inviter", methods=["POST"])
@jeton_requis
def inviter_utilisateur():
    courriel = (lire_json().get("courriel") or "").strip().lower()
    if "@" not in courriel or "." not in courriel.split("@")[-1] or " " in courriel:
        return jsonify({"erreur": "Courriel invalide"}), 400

    connexion = connexion_db()
    try:
        utilisateur = connexion.execute(
            "SELECT id, nom, courriel, photo, invite FROM utilisateurs WHERE courriel = ?", (courriel,)
        ).fetchone()
        code = 200
        if utilisateur is None:
            # Nom provisoire : la partie avant le @ (ex. "kim" pour kim@exemple.com)
            nom_provisoire = courriel.split("@")[0]
            connexion.execute(
                "INSERT INTO utilisateurs (nom, courriel, mot_de_passe_hash, invite, pays, devise) VALUES (?, ?, '', 1, 'CG', 'XAF')",
                (nom_provisoire, courriel)
            )
            connexion.commit()
            utilisateur = connexion.execute(
                "SELECT id, nom, courriel, photo, invite FROM utilisateurs WHERE courriel = ?", (courriel,)
            ).fetchone()
            code = 201
    finally:
        connexion.close()

    resultat = dict(utilisateur)
    resultat["invite"] = bool(resultat["invite"])
    return jsonify(resultat), code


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

        # 6. Les membres ajoutes sont prevenus
        organisatrice = connexion.execute("SELECT nom FROM utilisateurs WHERE id = ?", (g.utilisateur_id,)).fetchone()
        notifier_membres(connexion, tontine_id, "ajout_tontine",
                         {"nom": organisatrice["nom"], "tontine": nom}, sauf=g.utilisateur_id)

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

    # Equivalents indicatifs dans MA devise (ex. tontine en FCFA, moi au Canada)
    connexion = connexion_db()
    moi = connexion.execute("SELECT devise FROM utilisateurs WHERE id = ?", (g.utilisateur_id,)).fetchone()
    connexion.close()
    ma_devise = moi["devise"] if moi else None
    for tontine in resultat:
        montant = convertir_cents(tontine["montant_cents"], tontine["devise"], ma_devise)
        tontine["devise_utilisateur"] = ma_devise if montant is not None else None
        tontine["montant_converti_cents"] = montant
        tontine["pot_converti_cents"] = convertir_cents(tontine["pot_cents"], tontine["devise"], ma_devise)

    # Pour la grande carte de l'accueil : beneficiaire, date limite et membres
    connexion = connexion_db()
    try:
        for tontine in resultat:
            tour = connexion.execute("""
                SELECT t.date_limite, u.nom FROM tours t
                JOIN mains ma ON ma.id = t.main_beneficiaire_id JOIN membres me ON me.id = ma.membre_id
                JOIN utilisateurs u ON u.id = me.utilisateur_id
                WHERE t.tontine_id = ? AND t.statut = 'en_cours'
            """, (tontine["id"],)).fetchone()
            tontine["beneficiaire_nom"] = tour["nom"] if tour else None
            tontine["date_limite"] = tour["date_limite"] if tour else None
            membres = connexion.execute("""
                SELECT u.id, u.nom FROM membres me JOIN utilisateurs u ON u.id = me.utilisateur_id
                WHERE me.tontine_id = ? ORDER BY me.id
            """, (tontine["id"],)).fetchall()
            tontine["membres_noms"] = [m["nom"] for m in membres]
            # Les ids servent a afficher la photo de chaque membre
            tontine["membres_ids"] = [m["id"] for m in membres]
    finally:
        connexion.close()
    return jsonify(resultat), 200


# ------------------------------------------------------------
# GET /api/tontines/<id>/tours  (membre de la tontine)
# Tous les tours (passes, en cours, a venir) pour la frise de
# l'ecran Historique, avec le nombre de cotisations confirmees.
# ------------------------------------------------------------
@app.route("/api/tontines/<int:tontine_id>/tours", methods=["GET"])
@jeton_requis
def tous_les_tours(tontine_id):
    connexion = connexion_db()
    try:
        if trouver_membre(connexion, tontine_id, g.utilisateur_id) is None:
            return jsonify({"erreur": "Vous n'etes pas membre de cette tontine"}), 403

        lignes = connexion.execute("""
            SELECT t.numero, t.statut, t.date_limite, t.date_cloture,
                   u.nom AS beneficiaire_nom, ma.numero AS beneficiaire_main,
                   (SELECT COUNT(*) FROM cotisations
                     WHERE tour_id = t.id AND statut = 'confirmee') AS confirmees,
                   (SELECT COUNT(*) FROM cotisations WHERE tour_id = t.id) AS cotisations
            FROM tours t
            JOIN mains ma   ON ma.id = t.main_beneficiaire_id
            JOIN membres me ON me.id = ma.membre_id
            JOIN utilisateurs u ON u.id = me.utilisateur_id
            WHERE t.tontine_id = ?
            ORDER BY t.numero
        """, (tontine_id,)).fetchall()
    finally:
        connexion.close()
    return jsonify([dict(l) for l in lignes]), 200


# ------------------------------------------------------------
# GET /api/calendrier  (jeton requis)
# Prochaines dates limites de toutes mes tontines (tours en cours
# et a venir), avec ce qu'il me reste a payer pour chaque tour.
# Sert a l'ecran Calendrier et aux rappels (WorkManager).
# ------------------------------------------------------------
@app.route("/api/calendrier", methods=["GET"])
@jeton_requis
def calendrier():
    connexion = connexion_db()
    try:
        # Les retards sont recalcules pour chacune de mes tontines
        for ligne in connexion.execute(
                "SELECT tontine_id FROM membres WHERE utilisateur_id = ?", (g.utilisateur_id,)).fetchall():
            mettre_a_jour_retards(connexion, ligne["tontine_id"])
        connexion.commit()

        lignes = connexion.execute("""
            SELECT t.id AS tour_id, t.numero, t.statut, t.date_limite,
                   tn.id AS tontine_id, tn.nom AS tontine_nom, tn.devise, tn.montant_cents,
                   u.nom AS beneficiaire_nom,
                   (SELECT COUNT(*) FROM mains WHERE membre_id = moi.id) AS mes_mains,
                   (SELECT COALESCE(SUM(c.montant_cents), 0) FROM cotisations c
                     JOIN mains m2 ON m2.id = c.main_id
                     WHERE c.tour_id = t.id AND m2.membre_id = moi.id
                       AND c.statut IN ('en_attente', 'en_retard')) AS reste_en_cours
            FROM tours t
            JOIN tontines tn ON tn.id = t.tontine_id
            JOIN membres moi ON moi.tontine_id = tn.id AND moi.utilisateur_id = ?
            JOIN mains ma    ON ma.id = t.main_beneficiaire_id
            JOIN membres me  ON me.id = ma.membre_id
            JOIN utilisateurs u ON u.id = me.utilisateur_id
            WHERE t.statut IN ('en_cours', 'a_venir')
            ORDER BY t.date_limite, tn.nom
        """, (g.utilisateur_id,)).fetchall()
    finally:
        connexion.close()

    resultat = []
    for ligne in lignes:
        echeance = dict(ligne)
        # Tour en cours : ce qui n'est pas encore paye ; tour a venir : toutes mes mains
        if echeance["statut"] == "en_cours":
            echeance["a_payer_cents"] = echeance["reste_en_cours"]
        else:
            echeance["a_payer_cents"] = echeance["montant_cents"] * echeance["mes_mains"]
        del echeance["reste_en_cours"]
        resultat.append(echeance)
    return jsonify(resultat), 200


# ------------------------------------------------------------
# GET /api/mes-cotisations  (jeton requis)
# Toutes mes cotisations (toutes tontines) pour l'ecran Paiements :
# celles a payer d'abord, puis les plus recentes.
# ------------------------------------------------------------
@app.route("/api/mes-cotisations", methods=["GET"])
@jeton_requis
def mes_cotisations():
    connexion = connexion_db()
    try:
        for ligne in connexion.execute(
                "SELECT tontine_id FROM membres WHERE utilisateur_id = ?", (g.utilisateur_id,)).fetchall():
            mettre_a_jour_retards(connexion, ligne["tontine_id"])
        connexion.commit()

        lignes = connexion.execute("""
            SELECT c.id, c.statut, c.montant_cents, c.date_signalement, c.date_confirmation,
                   ma.numero AS main_numero,
                   t.numero AS tour_numero, t.date_limite,
                   tn.id AS tontine_id, tn.nom AS tontine_nom, tn.devise
            FROM cotisations c
            JOIN mains ma   ON ma.id = c.main_id
            JOIN membres me ON me.id = ma.membre_id
            JOIN tours t    ON t.id = c.tour_id
            JOIN tontines tn ON tn.id = t.tontine_id
            WHERE me.utilisateur_id = ?
            ORDER BY CASE c.statut WHEN 'en_retard' THEN 0 WHEN 'en_attente' THEN 1
                                   WHEN 'signalee' THEN 2 ELSE 3 END,
                     t.date_limite DESC
        """, (g.utilisateur_id,)).fetchall()
    finally:
        connexion.close()
    return jsonify([dict(l) for l in lignes]), 200


# ============================================================
# TCHAT D'UNE TONTINE
# ============================================================

# ------------------------------------------------------------
# GET /api/tontines/<id>/messages?apres=<id>  (membre)
# Les 200 derniers messages, ou seulement ceux plus recents que
# "apres" (l'application interroge regulierement le serveur).
# ------------------------------------------------------------
@app.route("/api/tontines/<int:tontine_id>/messages", methods=["GET"])
@jeton_requis
def lire_messages(tontine_id):
    apres = request.args.get("apres", type=int) or 0
    connexion = connexion_db()
    try:
        if trouver_membre(connexion, tontine_id, g.utilisateur_id) is None:
            return jsonify({"erreur": "Vous n'etes pas membre de cette tontine"}), 403
        lignes = connexion.execute("""
            SELECT * FROM (
                SELECT m.id, m.texte, m.date_envoi, u.id AS utilisateur_id, u.nom
                FROM messages m JOIN utilisateurs u ON u.id = m.utilisateur_id
                WHERE m.tontine_id = ? AND m.id > ?
                ORDER BY m.id DESC LIMIT 200
            ) ORDER BY id
        """, (tontine_id, apres)).fetchall()
    finally:
        connexion.close()

    messages = []
    for ligne in lignes:
        message = dict(ligne)
        message["est_a_moi"] = ligne["utilisateur_id"] == g.utilisateur_id
        messages.append(message)
    return jsonify(messages), 200


# ------------------------------------------------------------
# POST /api/tontines/<id>/messages  (membre)
# Corps JSON : texte (1 a 1000 caracteres)
# ------------------------------------------------------------
@app.route("/api/tontines/<int:tontine_id>/messages", methods=["POST"])
@jeton_requis
def envoyer_message(tontine_id):
    texte = (lire_json().get("texte") or "").strip()
    if not texte:
        return jsonify({"erreur": "Le message est vide"}), 400
    if len(texte) > 1000:
        return jsonify({"erreur": "Message trop long (1000 caracteres maximum)"}), 400

    connexion = connexion_db()
    try:
        if trouver_membre(connexion, tontine_id, g.utilisateur_id) is None:
            return jsonify({"erreur": "Vous n'etes pas membre de cette tontine"}), 403
        curseur = connexion.execute(
            "INSERT INTO messages (tontine_id, utilisateur_id, texte, date_envoi) VALUES (?, ?, ?, ?)",
            (tontine_id, g.utilisateur_id, texte, maintenant())
        )
        auteur = connexion.execute("SELECT nom FROM utilisateurs WHERE id = ?", (g.utilisateur_id,)).fetchone()
        nom_tontine = connexion.execute("SELECT nom FROM tontines WHERE id = ?", (tontine_id,)).fetchone()
        notifier_membres(connexion, tontine_id, "nouveau_message",
                         {"nom": auteur["nom"], "texte": texte[:80], "tontine": nom_tontine["nom"]},
                         sauf=g.utilisateur_id)
        connexion.commit()
        message = connexion.execute("""
            SELECT m.id, m.texte, m.date_envoi, u.id AS utilisateur_id, u.nom
            FROM messages m JOIN utilisateurs u ON u.id = m.utilisateur_id WHERE m.id = ?
        """, (curseur.lastrowid,)).fetchone()
    finally:
        connexion.close()

    resultat = dict(message)
    resultat["est_a_moi"] = True
    return jsonify(resultat), 201


# ============================================================
# PAYER SA COTISATION
# ============================================================

# ------------------------------------------------------------
# Taux de change (indicatifs) pour afficher "≈ 220 $CA pour vous".
# Source : open.er-api.com (gratuit, sans cle, mis a jour 1 fois/jour),
# lue au plus toutes les 12 heures et gardee en memoire.
# Le franc CFA (XAF, XOF) a un taux FIXE avec l'euro : 655,957.
# Le serveur ne fait qu'afficher une estimation : aucun argent ne passe par lui.
# ------------------------------------------------------------
URL_TAUX = "https://open.er-api.com/v6/latest/EUR"
TAUX_FIXES = {"EUR": 1.0, "XAF": 655.957, "XOF": 655.957}
_cache_taux = {"taux": None, "date": None, "lu_le": 0.0}


def taux_de_change():
    """Taux par rapport a l'euro, et la date de mise a jour (ou None)."""
    maintenant_s = datetime.now().timestamp()
    if _cache_taux["taux"] is None or maintenant_s - _cache_taux["lu_le"] > 12 * 3600:
        try:
            with urllib.request.urlopen(URL_TAUX, timeout=5) as reponse:
                donnees = json.loads(reponse.read().decode())
            if donnees.get("result") == "success":
                _cache_taux["taux"] = donnees["rates"]
                _cache_taux["date"] = datetime.fromtimestamp(donnees["time_last_update_unix"], timezone.utc).date().isoformat()
            _cache_taux["lu_le"] = maintenant_s
        except Exception:
            # Pas d'Internet : on garde les anciens taux, et on reessaiera dans 10 minutes
            _cache_taux["lu_le"] = maintenant_s - 12 * 3600 + 600
    return {**TAUX_FIXES, **(_cache_taux["taux"] or {})}, _cache_taux["date"]


def convertir_cents(cents, de, vers):
    """Convertit un montant (en cents) d'une devise a l'autre, ou None si impossible."""
    if not de or not vers or de == vers:
        return None
    taux, _ = taux_de_change()
    if de not in taux or vers not in taux or not taux[de]:
        return None
    return round(cents / taux[de] * taux[vers])


@app.route("/api/conversion", methods=["GET"])
@jeton_requis
def conversion():
    """GET /api/conversion?montant_cents=10000000&de=XAF&vers=CAD"""
    try:
        montant = int(request.args.get("montant_cents", "0"))
    except ValueError:
        return jsonify({"erreur": "Montant invalide"}), 400
    de = (request.args.get("de") or "").upper()
    vers = (request.args.get("vers") or "").upper()
    resultat = convertir_cents(montant, de, vers)
    if resultat is None:
        return jsonify({"erreur": "Conversion indisponible"}), 404
    _, date_taux = taux_de_change()
    return jsonify({"montant_cents": resultat, "devise": vers, "date_taux": date_taux}), 200


# ------------------------------------------------------------
# GET /api/cotisations/<id>/paiement  (proprietaire de la cotisation)
# Indique a qui et comment envoyer l'argent : directement au
# beneficiaire du tour (moyen qu'il a choisi), avec une
# reference a ecrire dans le message du virement.
# L'argent ne passe JAMAIS par l'application ni par le serveur.
# ------------------------------------------------------------
@app.route("/api/cotisations/<int:cotisation_id>/paiement", methods=["GET"])
@jeton_requis
def infos_paiement(cotisation_id):
    connexion = connexion_db()
    try:
        ligne = connexion.execute("""
            SELECT c.id, c.statut, c.montant_cents, t.numero AS tour_numero, t.date_limite,
                   tn.id AS tontine_id, tn.nom AS tontine_nom, tn.devise,
                   me.utilisateur_id AS proprietaire_id,
                   b.id AS beneficiaire_id, b.nom AS beneficiaire_nom, b.courriel AS beneficiaire_courriel,
                   b.pays AS beneficiaire_pays, b.moyen_paiement, b.identifiant_paiement
            FROM cotisations c
            JOIN mains ma   ON ma.id = c.main_id
            JOIN membres me ON me.id = ma.membre_id
            JOIN tours t    ON t.id = c.tour_id
            JOIN tontines tn ON tn.id = t.tontine_id
            JOIN mains mb   ON mb.id = t.main_beneficiaire_id
            JOIN membres meb ON meb.id = mb.membre_id
            JOIN utilisateurs b ON b.id = meb.utilisateur_id
            WHERE c.id = ?
        """, (cotisation_id,)).fetchone()
    finally:
        connexion.close()

    if ligne is None:
        return jsonify({"erreur": "Cotisation introuvable"}), 404
    if ligne["proprietaire_id"] != g.utilisateur_id:
        return jsonify({"erreur": "Ce n'est pas votre cotisation"}), 403

    # Pays de la personne qui paie : s'il differe de celui du beneficiaire,
    # l'application conseille un service de transfert international
    connexion = connexion_db()
    payeur = connexion.execute("SELECT pays, devise FROM utilisateurs WHERE id = ?", (g.utilisateur_id,)).fetchone()
    connexion.close()
    # Equivalent indicatif dans la devise de la personne qui paie
    devise_payeur = payeur["devise"] if payeur else None
    converti = convertir_cents(ligne["montant_cents"], ligne["devise"], devise_payeur)

    return jsonify({
        "cotisation_id": ligne["id"],
        "statut": ligne["statut"],
        "montant_cents": ligne["montant_cents"],
        "devise": ligne["devise"],
        "tontine_nom": ligne["tontine_nom"],
        "tour_numero": ligne["tour_numero"],
        "date_limite": ligne["date_limite"],
        "beneficiaire_nom": ligne["beneficiaire_nom"],
        "beneficiaire_courriel": ligne["beneficiaire_courriel"],
        "beneficiaire_pays": ligne["beneficiaire_pays"],
        "payeur_pays": payeur["pays"] if payeur else None,
        "devise_payeur": devise_payeur if converti is not None else None,
        "montant_converti_cents": converti,
        "date_taux": taux_de_change()[1] if converti is not None else None,
        # La personne recoit elle-meme le pot de ce tour : rien a envoyer
        "je_suis_beneficiaire": ligne["beneficiaire_id"] == g.utilisateur_id,
        # Moyen choisi par le beneficiaire (ex. orange_money) et son identifiant
        "moyen_paiement": ligne["moyen_paiement"],
        "identifiant_paiement": ligne["identifiant_paiement"],
        # Reference a ecrire dans le message du paiement, pour s'y retrouver
        "reference": f"RDO-{ligne['tontine_id']}-T{ligne['tour_numero']}-C{ligne['id']}"
    }), 200


# ============================================================
# ECRANS DE LA MAQUETTE : paiements, recu, membres, invitation,
# tirage au sort, notifications, mot de passe, Google
# ============================================================

def exiger_membre(connexion, tontine_id):
    """Renvoie (membre, None) ou (None, reponse d'erreur 403)."""
    membre = trouver_membre(connexion, tontine_id, g.utilisateur_id)
    if membre is None:
        return None, (jsonify({"erreur": "Vous n'etes pas membre de cette tontine"}), 403)
    return membre, None


# ------------------------------------------------------------
# GET /api/tontines/<id>/paiements  (membre)
# Toutes les cotisations de la tontine (tous les tours), pour
# l'ecran Paiements : qui a paye, quand, comment.
# ------------------------------------------------------------
@app.route("/api/tontines/<int:tontine_id>/paiements", methods=["GET"])
@jeton_requis
def paiements_tontine(tontine_id):
    connexion = connexion_db()
    try:
        _, erreur = exiger_membre(connexion, tontine_id)
        if erreur:
            return erreur
        mettre_a_jour_retards(connexion, tontine_id)
        connexion.commit()
        lignes = connexion.execute("""
            SELECT c.id, c.statut, c.montant_cents, c.mode_paiement,
                   c.date_signalement, c.date_confirmation,
                   t.numero AS tour_numero, t.date_limite,
                   u.id AS utilisateur_id, u.nom, ma.numero AS main_numero
            FROM cotisations c
            JOIN tours t ON t.id = c.tour_id
            JOIN mains ma ON ma.id = c.main_id JOIN membres me ON me.id = ma.membre_id
            JOIN utilisateurs u ON u.id = me.utilisateur_id
            WHERE t.tontine_id = ?
            ORDER BY t.numero DESC, u.nom
        """, (tontine_id,)).fetchall()
    finally:
        connexion.close()
    resultat = []
    for ligne in lignes:
        p = dict(ligne)
        p["est_a_moi"] = ligne["utilisateur_id"] == g.utilisateur_id
        resultat.append(p)
    return jsonify(resultat), 200


# ------------------------------------------------------------
# GET /api/cotisations/<id>/recu  (membre de la tontine)
# Recu d'une cotisation confirmee (ou signalee).
# ------------------------------------------------------------
@app.route("/api/cotisations/<int:cotisation_id>/recu", methods=["GET"])
@jeton_requis
def recu(cotisation_id):
    connexion = connexion_db()
    try:
        ligne = connexion.execute("""
            SELECT c.id, c.statut, c.montant_cents, c.mode_paiement,
                   c.date_signalement, c.date_confirmation,
                   t.numero AS tour_numero, tn.id AS tontine_id, tn.nom AS tontine_nom, tn.devise,
                   payeur.nom AS de_nom, benef.nom AS pour_nom, conf.nom AS confirme_par_nom
            FROM cotisations c
            JOIN tours t ON t.id = c.tour_id JOIN tontines tn ON tn.id = t.tontine_id
            JOIN mains ma ON ma.id = c.main_id JOIN membres me ON me.id = ma.membre_id
            JOIN utilisateurs payeur ON payeur.id = me.utilisateur_id
            JOIN mains mb ON mb.id = t.main_beneficiaire_id JOIN membres meb ON meb.id = mb.membre_id
            JOIN utilisateurs benef ON benef.id = meb.utilisateur_id
            LEFT JOIN utilisateurs conf ON conf.id = c.confirme_par
            WHERE c.id = ?
        """, (cotisation_id,)).fetchone()
        if ligne is None:
            return jsonify({"erreur": "Cotisation introuvable"}), 404
        _, erreur = exiger_membre(connexion, ligne["tontine_id"])
        if erreur:
            return erreur
    finally:
        connexion.close()
    recu_json = dict(ligne)
    recu_json["reference"] = f"RDO-{ligne['tontine_id']}-T{ligne['tour_numero']}-C{ligne['id']}"
    return jsonify(recu_json), 200


# ------------------------------------------------------------
# GET /api/tontines/<id>/membres  (membre)
# ------------------------------------------------------------
@app.route("/api/tontines/<int:tontine_id>/membres", methods=["GET"])
@jeton_requis
def membres_tontine(tontine_id):
    connexion = connexion_db()
    try:
        _, erreur = exiger_membre(connexion, tontine_id)
        if erreur:
            return erreur
        lignes = connexion.execute("""
            SELECT u.id, u.nom, u.invite, me.role,
                   (SELECT COUNT(*) FROM mains WHERE membre_id = me.id) AS mains
            FROM membres me JOIN utilisateurs u ON u.id = me.utilisateur_id
            WHERE me.tontine_id = ?
            ORDER BY CASE me.role WHEN 'organisateur' THEN 0 ELSE 1 END, me.id
        """, (tontine_id,)).fetchall()
    finally:
        connexion.close()
    resultat = []
    for ligne in lignes:
        m = dict(ligne)
        m["invite"] = bool(m["invite"])
        resultat.append(m)
    return jsonify(resultat), 200


# ------------------------------------------------------------
# PUT /api/utilisateurs/moi/photo  (jeton requis)
# Corps : l'image JPEG ou PNG (deja reduite par l'application).
# GET /api/utilisateurs/<id>/photo : la photo d'un membre, visible
# seulement par la personne elle-meme et les membres de ses tontines.
# ------------------------------------------------------------
TAILLE_MAX_PHOTO = 2 * 1024 * 1024


@app.route("/api/utilisateurs/moi/photo", methods=["PUT"])
@jeton_requis
def envoyer_photo():
    image = request.get_data(cache=False)
    if not image:
        return jsonify({"erreur": "Aucune image recue"}), 400
    if len(image) > TAILLE_MAX_PHOTO:
        return jsonify({"erreur": "Image trop lourde (2 Mo maximum)"}), 413
    # On accepte seulement de vraies images JPEG ou PNG (signature du fichier)
    if not (image.startswith(b"\xff\xd8\xff") or image.startswith(b"\x89PNG\r\n\x1a\n")):
        return jsonify({"erreur": "Format d'image non pris en charge (JPEG ou PNG)"}), 400
    connexion = connexion_db()
    try:
        connexion.execute("UPDATE utilisateurs SET photo_image = ? WHERE id = ?", (image, g.utilisateur_id))
        connexion.commit()
    finally:
        connexion.close()
    return jsonify({"message": "Photo enregistree", "statut": "ok"}), 200


@app.route("/api/utilisateurs/moi/photo", methods=["DELETE"])
@jeton_requis
def supprimer_photo():
    connexion = connexion_db()
    try:
        connexion.execute("UPDATE utilisateurs SET photo_image = NULL WHERE id = ?", (g.utilisateur_id,))
        connexion.commit()
    finally:
        connexion.close()
    return jsonify({"message": "Photo supprimee", "statut": "ok"}), 200


@app.route("/api/utilisateurs/<int:utilisateur_id>/photo", methods=["GET"])
@jeton_requis
def photo_utilisateur(utilisateur_id):
    connexion = connexion_db()
    try:
        if utilisateur_id != g.utilisateur_id:
            # Confidentialite : il faut partager au moins une tontine
            commun = connexion.execute("""
                SELECT 1 FROM membres a JOIN membres b ON a.tontine_id = b.tontine_id
                WHERE a.utilisateur_id = ? AND b.utilisateur_id = ? LIMIT 1
            """, (g.utilisateur_id, utilisateur_id)).fetchone()
            if commun is None:
                return jsonify({"erreur": "Photo non disponible"}), 404
        ligne = connexion.execute("SELECT photo_image FROM utilisateurs WHERE id = ?", (utilisateur_id,)).fetchone()
    finally:
        connexion.close()
    if ligne is None or ligne["photo_image"] is None:
        return jsonify({"erreur": "Aucune photo"}), 404
    image = bytes(ligne["photo_image"])
    type_image = "image/png" if image.startswith(b"\x89PNG") else "image/jpeg"
    return app.response_class(image, mimetype=type_image)


# ------------------------------------------------------------
# POST /api/tontines/<id>/code  (organisateur)
# Donne le code d'invitation en cours (en cree un s'il le faut).
# Code lisible : RD- suivi de 5 caracteres sans 0/O ni 1/I.
# ------------------------------------------------------------
ALPHABET_CODE = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"


@app.route("/api/tontines/<int:tontine_id>/code", methods=["POST"])
@jeton_requis
def code_invitation(tontine_id):
    connexion = connexion_db()
    try:
        membre, erreur = exiger_membre(connexion, tontine_id)
        if erreur:
            return erreur
        if membre["role"] != "organisateur":
            return jsonify({"erreur": "Seul l'organisateur peut inviter"}), 403
        actuel = connexion.execute(
            "SELECT code, expire_le FROM codes_invitation WHERE tontine_id = ? AND expire_le > ? "
            "ORDER BY expire_le DESC LIMIT 1", (tontine_id, maintenant())
        ).fetchone()
        if actuel is None:
            code = "RD-" + "".join(secrets.choice(ALPHABET_CODE) for _ in range(5))
            expire = (datetime.now() + timedelta(days=7)).isoformat(timespec="seconds")
            connexion.execute("INSERT INTO codes_invitation (code, tontine_id, expire_le) VALUES (?, ?, ?)",
                              (code, tontine_id, expire))
            connexion.commit()
            actuel = {"code": code, "expire_le": expire}
        # Membres invites qui n'ont pas encore de compte
        en_attente = [dict(l) for l in connexion.execute("""
            SELECT u.nom, u.courriel FROM membres me JOIN utilisateurs u ON u.id = me.utilisateur_id
            WHERE me.tontine_id = ? AND u.invite = 1
        """, (tontine_id,)).fetchall()]
    finally:
        connexion.close()
    return jsonify({"code": actuel["code"], "expire_le": actuel["expire_le"], "en_attente": en_attente}), 200


# ------------------------------------------------------------
# POST /api/invitations/rejoindre  (jeton requis)
# Corps JSON : code. La personne rejoint la tontine avec 1 main :
# - un tour est ajoute a la fin (elle recevra le pot a son tour) ;
# - elle cotise des le tour en cours.
# Ainsi la regle 4 (pot = montant x nombre de mains) reste vraie.
# ------------------------------------------------------------
@app.route("/api/invitations/rejoindre", methods=["POST"])
@jeton_requis
def rejoindre():
    code = (lire_json().get("code") or "").strip().upper()
    if code and not code.startswith("RD-"):
        code = "RD-" + code
    connexion = connexion_db()
    try:
        invitation = connexion.execute(
            "SELECT tontine_id FROM codes_invitation WHERE code = ? AND expire_le > ?", (code, maintenant())
        ).fetchone()
        if invitation is None:
            return jsonify({"erreur": "Code invalide ou expire"}), 404
        tontine_id = invitation["tontine_id"]
        if trouver_membre(connexion, tontine_id, g.utilisateur_id) is not None:
            return jsonify({"erreur": "Vous faites deja partie de cette tontine"}), 400
        tontine = connexion.execute("SELECT * FROM tontines WHERE id = ?", (tontine_id,)).fetchone()
        en_cours = connexion.execute(
            "SELECT id FROM tours WHERE tontine_id = ? AND statut = 'en_cours'", (tontine_id,)
        ).fetchone()
        if en_cours is None:
            return jsonify({"erreur": "Cette tontine est terminee"}), 400

        curseur = connexion.execute(
            "INSERT INTO membres (tontine_id, utilisateur_id, role) VALUES (?, ?, 'membre')",
            (tontine_id, g.utilisateur_id))
        main_id = connexion.execute("INSERT INTO mains (membre_id, numero) VALUES (?, 1)",
                                    (curseur.lastrowid,)).lastrowid
        dernier = connexion.execute(
            "SELECT MAX(numero) FROM tours WHERE tontine_id = ?", (tontine_id,)).fetchone()[0]
        date_debut = date.fromisoformat(tontine["date_debut"])
        connexion.execute(
            "INSERT INTO tours (tontine_id, numero, main_beneficiaire_id, date_limite) VALUES (?, ?, ?, ?)",
            (tontine_id, dernier + 1, main_id,
             calculer_date_limite(date_debut, dernier + 1, tontine["frequence_valeur"],
                                  tontine["frequence_unite"]).isoformat()))
        connexion.execute("INSERT INTO cotisations (tour_id, main_id, montant_cents) VALUES (?, ?, ?)",
                          (en_cours["id"], main_id, tontine["montant_cents"]))
        nom = connexion.execute("SELECT nom FROM utilisateurs WHERE id = ?", (g.utilisateur_id,)).fetchone()["nom"]
        notifier_membres(connexion, tontine_id, "invitation_acceptee",
                         {"nom": nom, "tontine": tontine["nom"]}, sauf=g.utilisateur_id)
        connexion.commit()
    except sqlite3.IntegrityError as erreur:
        connexion.rollback()
        return jsonify({"erreur": f"Donnees invalides : {erreur}"}), 400
    finally:
        connexion.close()
    return jsonify({"tontine_id": tontine_id, "nom": tontine["nom"]}), 200


# ------------------------------------------------------------
# POST /api/tontines/<id>/tirage  (organisateur)
# Tirage au sort de l'ordre des beneficiaires. Permis tant
# qu'aucun tour n'est cloture et qu'aucun paiement n'est confirme.
# ------------------------------------------------------------
@app.route("/api/tontines/<int:tontine_id>/tirage", methods=["POST"])
@jeton_requis
def tirage_au_sort(tontine_id):
    connexion = connexion_db()
    try:
        membre, erreur = exiger_membre(connexion, tontine_id)
        if erreur:
            return erreur
        if membre["role"] != "organisateur":
            return jsonify({"erreur": "Seul l'organisateur peut lancer le tirage"}), 403
        deja = connexion.execute("""
            SELECT (SELECT COUNT(*) FROM tours WHERE tontine_id = ? AND statut = 'cloture')
                 + (SELECT COUNT(*) FROM cotisations c JOIN tours t ON t.id = c.tour_id
                    WHERE t.tontine_id = ? AND c.statut = 'confirmee')
        """, (tontine_id, tontine_id)).fetchone()[0]
        if deja > 0:
            return jsonify({"erreur": "Le tirage n'est plus possible : des paiements sont deja confirmes"}), 400

        tours = connexion.execute(
            "SELECT id, main_beneficiaire_id FROM tours WHERE tontine_id = ? ORDER BY numero", (tontine_id,)
        ).fetchall()
        mains = [t["main_beneficiaire_id"] for t in tours]
        random.shuffle(mains)
        for tour, main in zip(tours, mains):
            connexion.execute("UPDATE tours SET main_beneficiaire_id = ? WHERE id = ?", (main, tour["id"]))
        connexion.commit()
        ordre = [dict(l) for l in connexion.execute("""
            SELECT t.numero, t.date_limite, u.nom FROM tours t
            JOIN mains ma ON ma.id = t.main_beneficiaire_id JOIN membres me ON me.id = ma.membre_id
            JOIN utilisateurs u ON u.id = me.utilisateur_id
            WHERE t.tontine_id = ? ORDER BY t.numero
        """, (tontine_id,)).fetchall()]
    finally:
        connexion.close()
    return jsonify(ordre), 200


# ------------------------------------------------------------
# GET /api/notifications  (jeton requis)
# Mes cotisations a payer (calculees) + mes 50 dernieres
# notifications. PUT /api/notifications/lues : tout marquer lu.
# ------------------------------------------------------------
@app.route("/api/notifications", methods=["GET"])
@jeton_requis
def mes_notifications():
    connexion = connexion_db()
    try:
        a_payer = connexion.execute("""
            SELECT c.id, c.montant_cents, t.date_limite, tn.id AS tontine_id, tn.nom AS tontine, tn.devise
            FROM cotisations c JOIN tours t ON t.id = c.tour_id JOIN tontines tn ON tn.id = t.tontine_id
            JOIN mains ma ON ma.id = c.main_id JOIN membres me ON me.id = ma.membre_id
            WHERE me.utilisateur_id = ? AND c.statut IN ('en_attente', 'en_retard')
            ORDER BY t.date_limite
        """, (g.utilisateur_id,)).fetchall()
        lignes = connexion.execute("""
            SELECT id, type, donnees, tontine_id, date_creation, lue FROM notifications
            WHERE utilisateur_id = ? ORDER BY id DESC LIMIT 50
        """, (g.utilisateur_id,)).fetchall()
    finally:
        connexion.close()

    resultat = [{
        "id": -c["id"], "type": "cotisation_a_payer", "tontine_id": c["tontine_id"],
        "date_creation": maintenant(), "lue": False,
        "donnees": {"montant_cents": c["montant_cents"], "devise": c["devise"],
                    "tontine": c["tontine"], "date_limite": c["date_limite"]}
    } for c in a_payer]
    for ligne in lignes:
        resultat.append({
            "id": ligne["id"], "type": ligne["type"], "tontine_id": ligne["tontine_id"],
            "date_creation": ligne["date_creation"], "lue": bool(ligne["lue"]),
            "donnees": json.loads(ligne["donnees"])
        })
    return jsonify(resultat), 200


@app.route("/api/notifications/lues", methods=["PUT"])
@jeton_requis
def notifications_lues():
    connexion = connexion_db()
    connexion.execute("UPDATE notifications SET lue = 1 WHERE utilisateur_id = ?", (g.utilisateur_id,))
    connexion.commit()
    connexion.close()
    return jsonify({"statut": "ok"}), 200


# ------------------------------------------------------------
# PUT /api/utilisateurs/moi/mot-de-passe  (jeton requis)
# Corps JSON : ancien, nouveau (8 caracteres minimum)
# ------------------------------------------------------------
@app.route("/api/utilisateurs/moi/mot-de-passe", methods=["PUT"])
@jeton_requis
def changer_mot_de_passe():
    d = lire_json()
    ancien = d.get("ancien") or ""
    nouveau = d.get("nouveau") or ""
    if len(nouveau) < 8:
        return jsonify({"erreur": "Le mot de passe doit contenir au moins 8 caracteres"}), 400
    connexion = connexion_db()
    try:
        ligne = connexion.execute("SELECT mot_de_passe_hash FROM utilisateurs WHERE id = ?",
                                  (g.utilisateur_id,)).fetchone()
        if ligne is None or not check_password_hash(ligne["mot_de_passe_hash"], ancien):
            return jsonify({"erreur": "Mot de passe actuel incorrect"}), 400
        connexion.execute("UPDATE utilisateurs SET mot_de_passe_hash = ? WHERE id = ?",
                          (generate_password_hash(nouveau), g.utilisateur_id))
        connexion.commit()
    finally:
        connexion.close()
    return jsonify({"statut": "ok"}), 200


# ------------------------------------------------------------
# Mot de passe oublie : un code a 6 chiffres est envoye par
# courriel (Gmail). Sans configuration SMTP, le code s'affiche
# dans la console Flask (mode developpement).
# Variables d'environnement : RONDE_DOR_SMTP_UTILISATEUR,
# RONDE_DOR_SMTP_MOT_DE_PASSE (mot de passe d'application Gmail)
# ------------------------------------------------------------
def envoyer_courriel(destinataire, sujet, texte):
    utilisateur = os.environ.get("RONDE_DOR_SMTP_UTILISATEUR")
    mot_de_passe = os.environ.get("RONDE_DOR_SMTP_MOT_DE_PASSE")
    if not utilisateur or not mot_de_passe:
        print(f"[COURRIEL NON ENVOYE - SMTP non configure] A : {destinataire} | {sujet}\n{texte}")
        return False
    message = EmailMessage()
    message["From"] = f"Ronde d'Or <{utilisateur}>"
    message["To"] = destinataire
    message["Subject"] = sujet
    message.set_content(texte)
    with smtplib.SMTP_SSL("smtp.gmail.com", 465, timeout=15) as serveur:
        serveur.login(utilisateur, mot_de_passe)
        serveur.send_message(message)
    return True


@app.route("/api/auth/mot-de-passe-oublie", methods=["POST"])
def mot_de_passe_oublie():
    courriel = (lire_json().get("courriel") or "").strip().lower()
    reponse = {"message": "Si ce courriel existe, un code a ete envoye."}
    connexion = connexion_db()
    try:
        existe = connexion.execute(
            "SELECT id FROM utilisateurs WHERE courriel = ? AND invite = 0", (courriel,)).fetchone()
        if existe is None:
            return jsonify(reponse), 200   # meme reponse : on ne revele pas les comptes
        code = f"{secrets.randbelow(1000000):06d}"
        expire = (datetime.now() + timedelta(minutes=15)).isoformat(timespec="seconds")
        connexion.execute(
            "INSERT OR REPLACE INTO codes_reinitialisation (courriel, code_hash, expire_le, essais) VALUES (?, ?, ?, 0)",
            (courriel, generate_password_hash(code), expire))
        connexion.commit()
    finally:
        connexion.close()
    try:
        envoyer_courriel(courriel, "Ronde d'Or - code de reinitialisation",
                         f"Votre code : {code}\nIl est valable 15 minutes.\n"
                         "Si vous n'avez rien demande, ignorez ce message.")
    except Exception as erreur:
        print(f"[ERREUR SMTP] {erreur}")
    return jsonify(reponse), 200


@app.route("/api/auth/reinitialiser", methods=["POST"])
def reinitialiser_mot_de_passe():
    d = lire_json()
    courriel = (d.get("courriel") or "").strip().lower()
    code = (d.get("code") or "").strip()
    nouveau = d.get("nouveau") or ""
    if len(nouveau) < 8:
        return jsonify({"erreur": "Le mot de passe doit contenir au moins 8 caracteres"}), 400
    connexion = connexion_db()
    try:
        ligne = connexion.execute("SELECT * FROM codes_reinitialisation WHERE courriel = ?", (courriel,)).fetchone()
        if ligne is None or ligne["expire_le"] < maintenant() or ligne["essais"] >= 5:
            return jsonify({"erreur": "Code invalide ou expire"}), 400
        if not check_password_hash(ligne["code_hash"], code):
            # 5 essais maximum : on ne peut pas deviner le code par force brute
            connexion.execute("UPDATE codes_reinitialisation SET essais = essais + 1 WHERE courriel = ?", (courriel,))
            connexion.commit()
            return jsonify({"erreur": "Code invalide ou expire"}), 400
        connexion.execute("UPDATE utilisateurs SET mot_de_passe_hash = ? WHERE courriel = ?",
                          (generate_password_hash(nouveau), courriel))
        connexion.execute("DELETE FROM codes_reinitialisation WHERE courriel = ?", (courriel,))
        connexion.commit()
    finally:
        connexion.close()
    return jsonify({"statut": "ok"}), 200


# ------------------------------------------------------------
# POST /api/auth/google  Corps JSON : id_token
# Verifie le jeton Google aupres de Google, puis connecte (ou cree)
# le compte de ce courriel. Variable d'environnement obligatoire :
# RONDE_DOR_GOOGLE_CLIENT_ID (ID client OAuth de type "Web").
# ------------------------------------------------------------
def lire_client_id_google():
    """ID client OAuth "Web" : variable d'environnement, sinon fichier google_client_id.txt.
    (Un ID client n'est pas un secret : il est aussi dans l'application Android.)"""
    client_id = os.environ.get("RONDE_DOR_GOOGLE_CLIENT_ID", "").strip()
    if not client_id:
        fichier = os.path.join(os.path.dirname(os.path.abspath(__file__)), "google_client_id.txt")
        if os.path.exists(fichier):
            with open(fichier, encoding="utf-8") as f:
                client_id = f.read().strip()
    return client_id or None


@app.route("/api/auth/google", methods=["POST"])
def connexion_google():
    client_id = lire_client_id_google()
    if not client_id:
        return jsonify({"erreur": "Connexion Google non configuree sur le serveur"}), 503
    id_token = (lire_json().get("id_token") or "").strip()
    try:
        url = "https://oauth2.googleapis.com/tokeninfo?" + urllib.parse.urlencode({"id_token": id_token})
        with urllib.request.urlopen(url, timeout=10) as reponse:
            infos = json.loads(reponse.read().decode())
    except Exception:
        return jsonify({"erreur": "Jeton Google invalide"}), 401
    if infos.get("aud") != client_id or infos.get("email_verified") not in ("true", True):
        return jsonify({"erreur": "Jeton Google invalide"}), 401

    courriel = infos["email"].lower()
    nom = infos.get("name") or courriel.split("@")[0]
    connexion = connexion_db()
    try:
        utilisateur = connexion.execute("SELECT id, nom, photo, invite FROM utilisateurs WHERE courriel = ?",
                                        (courriel,)).fetchone()
        if utilisateur is None:
            # Compte sans mot de passe utilisable : connexion par Google seulement
            curseur = connexion.execute(
                "INSERT INTO utilisateurs (nom, courriel, mot_de_passe_hash, pays, devise) VALUES (?, ?, ?, 'CG', 'XAF')",
                (nom, courriel, generate_password_hash(secrets.token_urlsafe(32))))
            identifiant = curseur.lastrowid
        else:
            identifiant = utilisateur["id"]
            if utilisateur["invite"] == 1:
                connexion.execute("UPDATE utilisateurs SET nom = ?, invite = 0 WHERE id = ?", (nom, identifiant))
            nom = utilisateur["nom"] if utilisateur["invite"] == 0 else nom
        connexion.commit()
    finally:
        connexion.close()
    return jsonify({"jeton": creer_jeton(identifiant), "id": identifiant, "nom": nom, "photo": None}), 200


# ------------------------------------------------------------
# Lancement : cree les tables, puis demarre le serveur.
# host="0.0.0.0" : accepte l'emulateur et un telephone sur le
# meme reseau Wi-Fi
# ------------------------------------------------------------
if __name__ == "__main__":
    creer_tables()
    print("Connexion Google :", "configuree" if lire_client_id_google() else "NON configuree")
    print("Paiement MTN MoMo : mode", momo_mode(), "· Airtel Money : mode", mode_operateur("airtel"))
    app.run(host="0.0.0.0", port=5000, debug=True)