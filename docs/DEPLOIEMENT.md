# Guide de déploiement — Ronde d'Or

## 1. Déploiement local (démonstration en classe)

1. **Serveur**
   ```powershell
   cd C:\Users\berna\Projets\ronde-dor\api
   pip install -r requirements.txt
   python app.py
   ```
   La base `ronde_dor.db` est créée automatiquement (tables + migrations). Pour repartir à zéro,
   arrêter le serveur et supprimer `ronde_dor.db`.
2. **Relier l'émulateur au serveur** : `adb reverse tcp:5000 tcp:5000`
3. **Application** : ouvrir `android/` dans Android Studio → **Run**.

Comptes : aucun compte n'est fourni avec le code (la base n'est pas versionnée). Créer deux comptes
de démonstration au premier lancement, par exemple `demo1@rondedor.ca` et `demo2@rondedor.ca`
(mot de passe de 8 caractères ou plus).

## 2. Installer l'application sur un autre téléphone Android

1. Android Studio → **Build → Generate App Bundles or APKs → Generate APKs** →
   fichier `android/app/build/outputs/apk/debug/app-debug.apk`.
2. Envoyer le fichier (WhatsApp en document, Google Drive) ; sur le téléphone, autoriser
   l'installation et choisir « Installer quand même » si Play Protect avertit.
3. Le téléphone doit joindre le serveur : voir la section 3.

## 3. Rendre le serveur accessible depuis Internet

### Option A — tunnel temporaire (tests)
```powershell
winget install --id Cloudflare.cloudflared
& "C:\Program Files (x86)\cloudflared\cloudflared.exe" tunnel --url http://localhost:5000
```
Copier l'adresse `https://….trycloudflare.com` dans `URL_BASE` de `data/RetrofitClient.kt`
(avec le `/` final), générer un nouvel APK. L'adresse change à chaque lancement ; l'ordinateur doit
rester allumé. Remettre `http://127.0.0.1:5000/` après les tests (ne pas la versionner).

### Option B — hébergement permanent (PythonAnywhere)
1. Créer un compte, ouvrir une console Bash : `git clone <dépôt>` puis `pip install --user -r ronde-dor/api/requirements.txt`.
2. Onglet **Web** → *Add a new web app* → Flask → chemin vers `ronde-dor/api/app.py`.
3. Dans le fichier WSGI, définir `os.environ["RONDE_DOR_CLE"] = "<longue clé aléatoire>"` avant l'import de `app`.
4. Ouvrir une console et exécuter une fois `python -c "import app; app.creer_tables()"` dans `ronde-dor/api`.
5. Mettre `https://<nom>.pythonanywhere.com/` dans `URL_BASE`, générer l'APK.

Limites du plan gratuit : accès Internet sortant restreint à une liste de sites, réactivation mensuelle.

## 4. Connexion Google (une fois)

1. Google Cloud → nouveau projet → **Google Auth Platform** : écran de consentement (Externe),
   **utilisateurs de test** (les Gmail autorisés).
2. **Client Android** : package `com.bernadine.rondedor` + empreinte SHA-1 de la clé de débogage :
   `keytool "-J-Duser.language=en" -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android`
3. **Client Web** : copier son ID dans `android/app/src/main/res/values/config.xml`
   (`google_web_client_id`) et dans `api/google_client_id.txt`.

## 5. Version de production (Play Store, après le cours)

- Générer une clé de signature de production (Build → Generate Signed App Bundle) et ajouter
  son SHA-1 au client Android de Google Cloud.
- Héberger l'API en HTTPS avec une clé `RONDE_DOR_CLE` forte et des sauvegardes de la base.
- Publier une politique de confidentialité et créer la fiche Google Play Console.
