# ============================================================
# Ronde d'Or - API REST
# Auteure : Bernadine Ongoundou Mouassa
# Cours : Developpement mobile Android (420-DA4-AS)
# Role du fichier : point d'entree de l'API Flask
# ============================================================

import os
import sqlite3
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


# ------------------------------------------------------------
# Lancement : cree les tables, puis demarre le serveur.
# host="0.0.0.0" : accepte l'emulateur et un telephone sur le
# meme reseau Wi-Fi
# ------------------------------------------------------------
if __name__ == "__main__":
    creer_tables()
    app.run(host="0.0.0.0", port=5000, debug=True)