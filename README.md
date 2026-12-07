# Ronde d'Or

Application Android de gestion de **tontines** (ronde d'épargne entre proches) :
cotisations, tours, bénéficiaires, paiements, reçus, discussion et notifications.
Projet final du cours 420-DA4-AS — Développement mobile Android (Collège LaSalle, automne 2026).

- **Application** : Kotlin, Jetpack Compose, Material 3, architecture MVVM (`android/`)
- **Serveur** : API REST Flask (Python) avec base SQLite (`api/`)

> **Utilisation de l'IA générative** : une partie du code et de cette documentation a été produite
> avec l'aide de Claude (Anthropic). Le détail est déclaré dans le rapport final.

---

## 1. Prérequis

| Outil | Version |
|---|---|
| Android Studio | récente, avec le SDK Android 37 |
| JDK | celui fourni avec Android Studio |
| Python | 3.10 ou plus |
| Appareil | émulateur ou téléphone Android 7.0 (API 24) ou plus ; **Google Play** requis pour la connexion Google |

## 2. Installation

### Serveur (API Flask)
```powershell
cd api
pip install -r requirements.txt
python app.py
```
Le serveur écoute sur le port 5000. La base `ronde_dor.db` est créée (ou mise à jour) automatiquement au démarrage.
La ligne `Connexion Google : configuree` confirme la configuration Google.

Variables d'environnement (facultatives) :

| Variable | Rôle |
|---|---|
| `RONDE_DOR_CLE` | clé secrète des jetons de session (**obligatoire en production**) |
| `RONDE_DOR_GOOGLE_CLIENT_ID` | ID client OAuth « Web » (sinon lu dans `api/google_client_id.txt`) |
| `RONDE_DOR_SMTP_UTILISATEUR`, `RONDE_DOR_SMTP_MOT_DE_PASSE` | envoi des codes « mot de passe oublié » par Gmail (sinon le code s'affiche dans la console) |

### Application Android
1. Ouvrir le dossier `android/` dans Android Studio et laisser Gradle se synchroniser.
2. Relier le téléphone au serveur de l'ordinateur :
   ```powershell
   adb reverse tcp:5000 tcp:5000
   ```
3. Cliquer sur **Run**.

## 3. Utilisation

1. **Créer un compte** (ou se connecter avec Google), choisir son pays : la devise suit le pays.
2. **Nouvelle tontine** : nom, pays et devise, montant, rythme (jours/semaines), date du 1er tour, ordre des bénéficiaires (fixe, inscription ou tirage), membres et nombre de mains.
3. **Inviter** : partager le code `RD-XXXXX` (ou le QR code) ; l'autre personne touche **Rejoindre avec un code**.
4. **Payer** : *J'ai payé* affiche le moyen choisi par le bénéficiaire (Interac, Wave, Orange Money, MTN MoMo…), le montant, l'équivalent dans sa devise et une référence. L'argent ne passe jamais par l'application.
5. **Confirmer** (organisatrice) → reçu ; quand tout est confirmé : **Clôturer le tour** → tour suivant.
6. Onglets **Calendrier**, **Paiements**, **Profil** ; **Paramètres** : langue (FR/EN), apparence (4 thèmes, clair/sombre), rappels, empreinte digitale.

Comptes de démonstration : à créer au premier lancement (la base n'est pas fournie, voir `.gitignore`).

## 4. Fichiers fournis

```
api/
  app.py                  API REST Flask (routes, règles des tontines, base SQLite)
  requirements.txt        dépendances du serveur
  requirements-dev.txt    dépendances des tests (pytest)
  google_client_id.txt    ID client OAuth Web (public, pas un secret)
  tests/test_api.py       tests automatisés de l'API (pytest)
android/app/src/main/
  java/.../MainActivity.kt          activité unique (langue, thème, Compose)
  java/.../data/                    modèles, Retrofit, Repository, session, réglages, rappels
  java/.../ui/theme/                écrans Compose, ViewModels, thème, composants
  res/values, res/values-en         textes français et anglais
  res/drawable-nodpi                photos des bandeaux
  res/raw                           son de pièce et vidéo de présentation
android/app/src/test/.../RegleMetierTest.kt   tests unitaires (JUnit)
docs/                     architecture, plan de tests, déploiement
```

## 5. Tests

```powershell
cd api
pip install -r requirements-dev.txt
python -m pytest -v
```
Android : clic droit sur `RegleMetierTest.kt` → **Run**. Voir `docs/PLAN_DE_TESTS.md`.

## 6. Résolution de problèmes

| Problème | Solution |
|---|---|
| « Serveur injoignable » | Vérifier que `python app.py` tourne, puis refaire `adb reverse tcp:5000 tcp:5000` (à refaire après chaque redémarrage de l'émulateur). |
| « Connexion Google non configurée » | Vérifier `api/google_client_id.txt` et `res/values/config.xml`, puis relancer le serveur. |
| La fenêtre Google ne s'ouvre pas | L'émulateur doit avoir Google Play et un compte Google ; ce compte doit être dans les *utilisateurs de test* du projet Google Cloud. |
| Pas de notification | Autoriser les notifications (Android 13+) dans Paramètres → Rappels. |
| `keytool` plante en français | `keytool "-J-Duser.language=en" -list -v ...` |
| Pas de conversion « ≈ » | Le serveur a besoin d'Internet pour les taux (le franc CFA fonctionne toujours). |

## 7. Sources

- Photos : Unsplash et Unsplash+ (voir la bibliographie du rapport).
- Taux de change : open.er-api.com (indicatifs).
- Polices : DM Sans et Sora (Google Fonts, licence OFL).
