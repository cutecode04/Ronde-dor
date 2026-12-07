# Plan de tests — Ronde d'Or

Version testée : 1.0 · Appareils : émulateur Pixel (Android 16, Google Play), émulateur tablette
· Serveur : `python app.py` sur l'ordinateur de développement.

> Colonne **Obtenu** : à remplir en exécutant chaque cas (✅ réussi / ❌ échec + numéro d'issue GitHub).

## 1. Tests automatisés

| Suite | Commande | Nombre | Ce qui est vérifié |
|---|---|---|---|
| API (pytest) | `cd api` puis `python -m pytest -v` | 16 | validations d'inscription, connexion, accès refusé aux non-membres, règle du pot, cycle signaler → confirmer → clôturer, seule l'organisatrice confirme, tirage refusé après un paiement, code d'invitation, tchat, confidentialité des photos, conversion des devises (avec et sans Internet), Google non configuré |
| Android (JUnit) | clic droit sur `RegleMetierTest.kt` → Run | 12 | pays par défaut, devise du Congo, pays sans doublon, moyens de paiement par pays, formatage FCFA (0 décimale) et $CA (2 décimales), dates courtes, entrées invalides |

## 2. Tests fonctionnels (manuels)

| # | Fonction | Étapes | Résultat attendu | Obtenu |
|---|---|---|---|---|
| F1 | Inscription | Accueil → Commencer → remplir nom, courriel, mot de passe de 8 car., pays Congo | Compte créé, devise XAF par défaut, arrivée sur Mes tontines | |
| F2 | Validation | Inscription avec mot de passe « 123 » | Message d'erreur, pas de compte créé | |
| F3 | Connexion | Courriel + bon mot de passe | Arrivée sur Mes tontines | |
| F4 | Mauvais mot de passe | Courriel + mauvais mot de passe | Message « courriel ou mot de passe incorrect » | |
| F5 | Mot de passe oublié | Lien → courriel → code (console) → nouveau mot de passe | Connexion possible avec le nouveau mot de passe | |
| F6 | Google | Bouton Google → choisir un compte de test | Connecté, tontines affichées | |
| F7 | Créer une tontine | + Nouvelle → pays, devise, montant, rythme, date, 2 membres | Détail de la tontine ouvert, tour 1 en cours, pot = montant × mains | |
| F8 | Inviter par code | Détail → Inviter → copier le code ; 2e compte → Rejoindre | Le 2e compte voit la tontine ; notification à l'organisatrice | |
| F9 | Payer | 2e compte → J'ai payé | Fenêtre avec moyen du bénéficiaire, montant, référence ; statut « Signalée » | |
| F10 | Conversion | Payeur au Canada, tontine en XAF | Ligne « ≈ … $ CA pour vous » | |
| F11 | Confirmer | Organisatrice → Confirmer | Son de pièce, célébration, statut « Confirmée », reçu disponible | |
| F12 | Clôturer | Toutes confirmées → Clôturer le tour | Tour 2 en cours, notification aux membres | |
| F13 | Tirage | Nouvelle tontine → Tirage → Lancer | Nouvel ordre affiché ; refusé après un paiement confirmé | |
| F14 | Discussion | Envoyer un message depuis chaque compte | Message reçu en moins de 5 s, heure 24 h | |
| F15 | Notifications | Cloche de l'accueil | Pastille du nombre, liste À faire / Récent, « Tout marquer comme lu » | |
| F16 | Photo de profil | Profil → Changer la photo | Photo visible dans la ronde, la discussion et Membres (aussi sur l'autre compte) | |
| F17 | Langue | Paramètres → Langue → English | Toute l'application en anglais, montants et dates au format anglais | |
| F18 | Apparence | Paramètres → Apparence → Émeraude, Sombre | Couleurs changées dans toute l'application | |
| F19 | Rappels | Paramètres → Envoyer un rappel de test | Notification Android reçue | |
| F20 | Empreinte | Activer l'empreinte, fermer et rouvrir l'app | L'empreinte est demandée | |
| F21 | Guide | Accueil → ampoule | Vidéo avec son, 5 pages à faire défiler | |
| F22 | Hors ligne | Arrêter le serveur, rafraîchir | Message « Serveur injoignable », pas de plantage | |

## 3. Tests d'interface (adaptation à l'écran)

| # | Situation | Résultat attendu | Obtenu |
|---|---|---|---|
| I1 | Rotation en paysage | Contenu lisible, saisie conservée | |
| I2 | Tablette | Cartes sur plusieurs colonnes, contenu centré | |
| I3 | Grande police (Paramètres Android) | Textes non coupés | |
| I4 | Mode sombre | Contrastes lisibles | |

## 4. Tests préopérationnels (avant la démonstration)

| # | Vérification | Obtenu |
|---|---|---|
| P1 | `python -m pytest` : tous les tests passent | |
| P2 | `python app.py` démarre et affiche « Connexion Google : configuree » | |
| P3 | `adb reverse tcp:5000 tcp:5000` fait (ou tunnel ouvert et adresse à jour dans `RetrofitClient.kt`) | |
| P4 | Build → Rebuild Project sans erreur | |
| P5 | Deux comptes de démonstration prêts (avec photo), une tontine avec un paiement signalé | |
| P6 | Son du téléphone activé (son de pièce, vidéo) | |
| P7 | Notifications autorisées sur l'émulateur | |
| P8 | Connexion Internet (Google, taux de change) | |

## 5. Suivi des problèmes

Chaque problème trouvé est ouvert comme **issue GitHub** (titre, étapes, résultat attendu / obtenu),
corrigé dans un commit qui la mentionne (`Corrige #12`), puis fermé.
Exemples de problèmes corrigés pendant le projet :

| Problème | Correctif |
|---|---|
| Application en anglais sur un téléphone en anglais | Langue par défaut forcée au français, choix dans Paramètres |
| Profil incomplet après modification (courriel vide) | L'API renvoie le profil complet après `PUT /api/utilisateurs/moi` |
| Heure du tchat au format 12 h en français | Format 24 h (`H:mm`) |
| Montant « 400 000 FCFA » coupé sur deux lignes | Police réduite et une seule ligne pour les montants longs |
| Photos de profil visibles seulement sur son téléphone | Envoi de la photo au serveur, affichage par identifiant de membre |
| Erreur de compilation `toRequestBody` (OkHttp 3) | `RequestBody.create(MediaType, ByteArray)` |
| « Connexion Google non configurée » malgré la variable | Lecture de l'ID client dans `api/google_client_id.txt` en secours |
