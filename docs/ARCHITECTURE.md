# Architecture de Ronde d'Or

## 1. Vue d'ensemble

```
┌───────────────────────── Application Android (Kotlin) ─────────────────────────┐
│  Vue (Jetpack Compose)        ViewModel (état + logique)       Données          │
│  Ecrans*.kt  ───événements──▶ *ViewModel.kt ──appels──▶ RondeRepository.kt      │
│      ▲                            │  StateFlow                 │                │
│      └──────── état observé ◀─────┘                     RetrofitClient / ApiService
└──────────────────────────────────────────────────────────────────┼──────────────┘
                                                     HTTP + JSON   │ jeton "Bearer"
┌──────────────────────────── Serveur (Python) ─────────────────────▼─────────────┐
│  app.py : routes Flask → règles des tontines → SQLite (ronde_dor.db)            │
│           services externes : Google (vérification du jeton), taux de change    │
└─────────────────────────────────────────────────────────────────────────────────┘
```

L'application suit l'architecture **MVVM** (Modèle – Vue – Vue-Modèle) recommandée par Google.
L'argent ne transite jamais par l'application ni par le serveur : ils indiquent seulement à qui et comment payer.

## 2. Modules et couches

### Couche Vue — `ui/theme/` (package `com.bernadine.rondedor.ui`)
| Fichier | Écrans |
|---|---|
| `RondeDorApp.kt` | navigation (NavHost), barre du bas à 4 onglets, verrou par empreinte |
| `EcransBienvenue.kt` | Accueil (photo), guide « Comment ça marche » (vidéo + pages), déverrouillage |
| `EcransAuth.kt` | Connexion, Inscription, choix du pays, mot de passe oublié, Google |
| `EcransTontines.kt` | Mes tontines, Première visite, Détail d'une tontine |
| `EcranCreation.kt` | Nouvelle tontine |
| `EcransSuivi.kt` | Calendrier des tours, Paiements, Historique |
| `EcransGroupe.kt` | Reçu, Membres, Inviter (QR code), Tirage au sort, Notifications, Rejoindre |
| `EcransTchatPaiement.kt` | Discussion, fenêtre « Payer ma cotisation » |
| `EcransCompte.kt` | Profil, Paramètres, Langue, Apparence, sélecteur de pays |
| `Composants.kt` | composants réutilisables (pièce d'or, ronde 3D, avatar, cartes, célébration) |
| `Theme.kt`, `Color.kt`, `Type.kt` | 4 palettes × modes clair/sombre, polices |

### Couche Vue-Modèle — `ui/theme/*ViewModel*.kt`
`AuthViewModel`, `TontinesViewModel`, `DetailViewModel`, `CreationViewModel`, `SuiviTontineViewModel`,
`HistoriqueViewModel`, `CompteViewModel`, `TchatViewModel`, `PaiementViewModel`, `RecuViewModel`,
`GroupeViewModel`, `NotificationsViewModel`, `RejoindreViewModel`.
Chacun expose un `StateFlow<…Etat>` (état immuable) que l'écran observe avec `collectAsState()`.
Les appels réseau tournent dans `viewModelScope` (coroutines), jamais sur le fil principal.

### Couche Données — `data/`
| Classe | Rôle |
|---|---|
| `RondeRepository` | point d'accès unique aux données ; transforme chaque réponse en `Result` |
| `ApiService` | interface Retrofit : une fonction `suspend` par route de l'API |
| `RetrofitClient` | client HTTP unique ; ajoute le jeton à chaque requête |
| `Modeles.kt` | classes de données (JSON ↔ Kotlin avec Gson) |
| `SessionStore` | jeton et identité (DataStore privé) |
| `ReglagesStore` | langue, thème, rappels, verrou (SharedPreferences) |
| `PhotoProfil` | photo choisie (dossier privé + version réduite envoyée au serveur) |
| `Rappels` | rappels de cotisation (WorkManager + notifications) |
| `Pays`, `MoyensPaiement` | pays, indicatifs, devises et moyens de paiement par pays |

## 3. Patrons de conception

| Patron | Où |
|---|---|
| **MVVM** | Écrans Compose ↔ ViewModel ↔ Repository |
| **Repository** | `RondeRepository` cache Retrofit aux ViewModels |
| **Singleton** | `RetrofitClient`, `PhotosMembres` (objets Kotlin `object`) |
| **Factory** | `FabriqueViewModel` crée les ViewModels avec leurs dépendances |
| **Observer** | `StateFlow` observé par Compose ; `mutableStateMapOf` des photos |
| **Décorateur / intercepteur** | intercepteur OkHttp qui ajoute le jeton à chaque requête |
| **Sealed class (état)** | `ResultatGoogle` (jeton, annulé, non configuré, erreur) |

## 4. Algorithmes clés

**Création d'une tontine** (`POST /api/tontines`)
1. L'organisatrice est ajoutée aux membres (règle 6) ; au moins 2 membres (règle 2).
2. Chaque membre reçoit 1 à `mains_max` **mains** (parts).
3. Ordre des bénéficiaires : liste reçue (*fixe*, *inscription*) ou mélange aléatoire (*tirage*).
4. Un **tour par main** ; date limite du tour *n* = date de début + (*n* − 1) × fréquence.
5. **Pot** = montant × nombre de mains (règle 4) ; cotisations du 1er tour créées « en attente ».

**Cycle d'un tour** : `en_attente` → *J'ai payé* → `signalee` → *Confirmer* (organisatrice) → `confirmee`.
La clôture n'est possible que si toutes les cotisations sont confirmées ; elle ouvre le tour suivant
et crée ses cotisations. Une cotisation non payée après la date limite passe `en_retard`.

**Tirage au sort** : mélange aléatoire (`random.shuffle`) des mains bénéficiaires des tours ;
refusé dès qu'un tour est clôturé ou qu'un paiement est confirmé (équité).

**Rejoindre avec un code** : code `RD-XXXXX` (alphabet sans caractères ambigus), valable 7 jours ;
la personne reçoit une main ajoutée en fin de rotation et une cotisation pour le tour en cours.

**Conversion des devises** : taux par rapport à l'euro (open.er-api.com, relus au plus toutes les 12 h,
gardés en mémoire) ; le franc CFA (XAF/XOF) utilise le taux fixe 1 € = 655,957 FCFA.
`montant_converti = montant / taux[devise source] × taux[devise cible]`. Valeur indicative seulement.

**Mot de passe oublié** : code à 6 chiffres, stocké **haché**, valable 15 minutes, 5 essais maximum.

**Connexion Google** : Android (Credential Manager) obtient un jeton signé par Google ; le serveur le
vérifie auprès de Google (`tokeninfo`), contrôle l'audience (`aud` = ID client Web) et l'adresse vérifiée.

**Discussion** : l'application demande toutes les 4 secondes les messages plus récents que le dernier reçu
(coroutine arrêtée quand on quitte l'écran).

## 5. Base de données (SQLite)

```
utilisateurs (id, nom, courriel UNIQUE, mot_de_passe_hash, pays, devise, invite,
              moyen_paiement, identifiant_paiement, photo_image BLOB, date_creation)
tontines     (id, nom, montant_cents >0, devise[3], frequence_valeur, frequence_unite[jours|semaines],
              date_debut, mode_ordre[fixe|inscription|tirage], mains_max, date_creation)
membres      (id, tontine_id → tontines, utilisateur_id → utilisateurs, role[organisateur|membre])
mains        (id, membre_id → membres, numero)
tours        (id, tontine_id → tontines, numero, main_beneficiaire_id → mains, date_limite,
              statut[a_venir|en_cours|cloture], date_cloture)
cotisations  (id, tour_id → tours, main_id → mains, montant_cents,
              statut[en_attente|signalee|confirmee|en_retard], date_signalement,
              date_confirmation, confirme_par → utilisateurs, mode_paiement)
messages     (id, tontine_id, utilisateur_id, texte[1..1000], date_envoi)
notifications (id, utilisateur_id, type, donnees JSON, tontine_id, date_creation, lue)
codes_invitation (code PK, tontine_id, expire_le)
codes_reinitialisation (courriel PK, code_hash, expire_le, essais)
```
Relations : une tontine a plusieurs membres ; un membre a une ou plusieurs mains ; chaque tour a
une main bénéficiaire et une cotisation par main. Les montants sont stockés en **cents** (entiers)
pour éviter les erreurs d'arrondi. Les colonnes ajoutées après coup sont migrées au démarrage
(`PRAGMA table_info` + `ALTER TABLE`).

## 6. Sécurité

- Mots de passe hachés (`werkzeug.security`), jamais stockés en clair.
- Jeton de session signé et daté (`itsdangerous`) ; clé secrète dans `RONDE_DOR_CLE`.
- Chaque route vérifie que la personne est membre de la tontine (403 sinon).
- HTTP non chiffré permis seulement vers le serveur local (`network_security_config.xml`).
- Photos de profil visibles seulement par les membres des mêmes tontines.
- Aucune donnée bancaire stockée ; la base et `.env` sont exclus de Git.
