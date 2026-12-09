package com.bernadine.rondedor.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bernadine.rondedor.R
import com.bernadine.rondedor.data.Rappels
import com.bernadine.rondedor.data.ReglagesStore
import kotlinx.coroutines.delay

/** Noms des routes de navigation. */
object Routes {
    // Avant la connexion
    const val BIENVENUE = "bienvenue"
    const val CONNEXION = "connexion"
    const val INSCRIPTION = "inscription"
    const val GUIDE = "guide"

    // Les 4 onglets de la barre du bas
    const val ACCUEIL = "accueil"          // onglet Tontines
    const val CALENDRIER = "calendrier"
    const val PAIEMENTS = "paiements"
    const val PROFIL = "profil"

    // Ecrans ouverts depuis les onglets
    const val PARAMETRES = "parametres"
    const val CREATION = "creation"
    const val DETAIL = "detail/{id}"
    const val HISTORIQUE = "historique/{id}"
    const val TCHAT = "tchat/{id}"
    const val RECU = "recu/{id}"
    const val MEMBRES = "membres/{id}"
    const val INVITER = "inviter/{id}"
    const val TIRAGE = "tirage/{id}"
    const val NOTIFICATIONS = "notifications"
    const val LANGUE = "langue"
    const val APPARENCE = "apparence"
    fun detail(id: Int) = "detail/$id"
    fun recu(id: Int) = "recu/$id"
    fun membres(id: Int) = "membres/$id"
    fun inviter(id: Int) = "inviter/$id"
    fun tirage(id: Int) = "tirage/$id"
    fun historique(id: Int) = "historique/$id"
    fun tchat(id: Int) = "tchat/$id"
}

/** Ecrans accessibles sans etre connecte. */
private val ROUTES_PUBLIQUES = setOf(Routes.BIENVENUE, Routes.CONNEXION, Routes.INSCRIPTION, Routes.GUIDE)

/** Un onglet de la barre du bas. */
private data class Onglet(val route: String, val titre: Int, val icone: ImageVector)

private val ONGLETS = listOf(
    Onglet(Routes.ACCUEIL, R.string.onglet_tontines, Icons.Filled.Toll),
    Onglet(Routes.CALENDRIER, R.string.onglet_calendrier, Icons.Filled.CalendarMonth),
    Onglet(Routes.PAIEMENTS, R.string.onglet_paiements, Icons.Filled.Payments),
    Onglet(Routes.PROFIL, R.string.onglet_profil, Icons.Filled.Person)
)

/** Onglet a allumer pour la route affichee (ex. Detail -> Tontines). */
private fun ongletDe(route: String?): String? = when (route) {
    Routes.ACCUEIL, Routes.CREATION, Routes.DETAIL, Routes.HISTORIQUE, Routes.MEMBRES,
    Routes.INVITER, Routes.TIRAGE, Routes.NOTIFICATIONS -> Routes.ACCUEIL
    Routes.CALENDRIER -> Routes.CALENDRIER
    Routes.PAIEMENTS, Routes.RECU -> Routes.PAIEMENTS
    Routes.PROFIL, Routes.PARAMETRES, Routes.LANGUE, Routes.APPARENCE -> Routes.PROFIL
    else -> null
}

/*
 * Point d'entree de l'interface : ecran de lancement anime,
 * verification de la session, deverrouillage par empreinte,
 * puis navigation avec la barre du bas a 4 onglets.
 */
@Composable
fun RondeDorApp(fabrique: FabriqueViewModel, reglagesStore: ReglagesStore) {
    val contexte = LocalContext.current
    val navigation = rememberNavController()
    val authViewModel: AuthViewModel = viewModel(factory = fabrique)
    val etat by authViewModel.etat.collectAsState()
    // Compte partage par plusieurs ecrans (nom, photo, devise par defaut)
    val compteViewModel: CompteViewModel = viewModel(factory = fabrique)
    val compte by compteViewModel.etat.collectAsState()
    val reglages by reglagesStore.reglages.collectAsState()
    // Fenetre "Payer ma cotisation", partagee par les ecrans Detail et Paiements
    val paiementViewModel: PaiementViewModel = viewModel(factory = fabrique)
    val etatPaiement by paiementViewModel.etat.collectAsState()
    // Notifications : cloche de l'accueil et ecran Notifications
    val notificationsViewModel: NotificationsViewModel = viewModel(factory = fabrique)
    val etatNotifications by notificationsViewModel.etat.collectAsState()
    // "Rejoindre avec un code" (accueil et premiere visite)
    val rejoindreViewModel: RejoindreViewModel = viewModel(factory = fabrique)
    val etatRejoindre by rejoindreViewModel.etat.collectAsState()

    // Ecran de lancement : affiche au moins 1,6 seconde au demarrage
    var lancementTermine by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1600)
        lancementTermine = true
    }

    // Empreinte demandee seulement a la REOUVERTURE d'une session
    // (pas juste apres avoir tape son mot de passe)
    var verrouNecessaire by rememberSaveable { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(etat.sessionVerifiee) {
        if (etat.sessionVerifiee && verrouNecessaire == null) verrouNecessaire = etat.connecte
    }

    // Permission des notifications (Android 13+), demandee une fois apres la connexion
    val demandeNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // Connexion : charge le profil et planifie les rappels
    LaunchedEffect(etat.connecte) {
        if (etat.connecte) {
            compteViewModel.charger()
            notificationsViewModel.charger()
            if (reglages.rappels) {
                Rappels.planifier(contexte)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(contexte, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    demandeNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    val deconnecter = {
        compteViewModel.oublier()
        Rappels.annuler(contexte)
        authViewModel.deconnexion()
    }

    if (!etat.sessionVerifiee || !lancementTermine) {
        EcranLancement()
        return
    }

    if (etat.connecte && verrouNecessaire == true && reglages.verrouEmpreinte && empreinteDisponible(contexte)) {
        EcranDeverrouillage(
            nom = compte.profil?.nom ?: etat.nom.orEmpty(),
            photo = compte.photo,
            onDeverrouille = { verrouNecessaire = false },
            onMotDePasse = {
                verrouNecessaire = false
                deconnecter()
            }
        )
        return
    }

    val entree by navigation.currentBackStackEntryAsState()
    val ongletActif = if (etat.connecte) ongletDe(entree?.destination?.route) else null

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (ongletActif != null) {
                BarreDuBas(ongletActif, entree?.destination?.route) { route ->
                    navigation.navigate(route) {
                        // On revient a la liste des tontines avant d'ouvrir l'onglet :
                        // le bouton Retour ne fait pas defiler tous les onglets visites
                        popUpTo(Routes.ACCUEIL)
                        launchSingleTop = true
                    }
                }
            }
        }
    ) { marges ->
        NavHost(
            navController = navigation,
            startDestination = if (etat.connecte) Routes.ACCUEIL else Routes.BIENVENUE,
            modifier = Modifier.padding(marges)
        ) {
            // ---------- Avant la connexion ----------
            composable(Routes.BIENVENUE) {
                AccueilEcran(
                    onCommencer = { navigation.navigate(Routes.INSCRIPTION) },
                    onDejaCompte = { navigation.navigate(Routes.CONNEXION) }
                )
            }

            composable(Routes.CONNEXION) {
                ConnexionEcran(
                    etat = etat,
                    onConnexion = authViewModel::connexion,
                    onAllerInscription = {
                        authViewModel.effacerErreur()
                        navigation.navigate(Routes.INSCRIPTION) { popUpTo(Routes.BIENVENUE) }
                    },
                    onGoogle = authViewModel::connexionGoogle,
                    onInfo = authViewModel::afficherInfo,
                    onDemanderCode = authViewModel::demanderCode,
                    onReinitialiser = authViewModel::reinitialiser,
                    onFermerOubli = authViewModel::fermerOubli
                )
            }

            composable(Routes.INSCRIPTION) {
                InscriptionEcran(
                    etat = etat,
                    onInscription = authViewModel::inscription,
                    onAllerConnexion = {
                        authViewModel.effacerErreur()
                        navigation.navigate(Routes.CONNEXION) { popUpTo(Routes.BIENVENUE) }
                    },
                    onGoogle = authViewModel::connexionGoogle,
                    onInfo = authViewModel::afficherInfo
                )
            }

            composable(Routes.GUIDE) {
                EcranGuide(onRetour = { navigation.popBackStack() })
            }

            // ---------- Onglet Tontines ----------
            composable(Routes.ACCUEIL) {
                val tontinesViewModel: TontinesViewModel = viewModel(factory = fabrique)
                val etatTontines by tontinesViewModel.etat.collectAsState()
                LaunchedEffect(Unit) {
                    tontinesViewModel.charger()
                    notificationsViewModel.charger()
                }
                // Derniere activite non lue (ex. "Joel a paye 50 CAD") : petite carte en bas
                val activite = etatNotifications.notifications.firstOrNull {
                    !it.lue && it.type in setOf("paiement_signale", "paiement_confirme", "tour_cloture", "invitation_acceptee")
                }

                MesTontinesEcran(
                    etat = etatTontines,
                    nom = compte.profil?.nom ?: etat.nom.orEmpty(),
                    onOuvrir = { id -> navigation.navigate(Routes.detail(id)) },
                    onRafraichir = tontinesViewModel::charger,
                    onCreer = { navigation.navigate(Routes.CREATION) },
                    onGuide = { navigation.navigate(Routes.GUIDE) },
                    photo = compte.photo,
                    notificationsNonLues = etatNotifications.nonLues,
                    derniereActivite = activite,
                    onNotifications = { navigation.navigate(Routes.NOTIFICATIONS) },
                    onRejoindre = rejoindreViewModel::ouvrir
                )
            }

            composable(Routes.CREATION) {
                val creationViewModel: CreationViewModel = viewModel(factory = fabrique)
                val etatCreation by creationViewModel.etat.collectAsState()

                // Creation reussie : on ouvre directement le tableau de bord
                LaunchedEffect(etatCreation.tontineCreeeId) {
                    etatCreation.tontineCreeeId?.let { id ->
                        navigation.navigate(Routes.detail(id)) {
                            popUpTo(Routes.ACCUEIL)
                        }
                    }
                }

                CreationTontineEcran(
                    etat = etatCreation,
                    onRetour = { navigation.popBackStack() },
                    onAjouterMembre = creationViewModel::ajouterMembre,
                    onRetirerMembre = creationViewModel::retirerMembre,
                    onChangerMains = creationViewModel::changerMains,
                    onMainsMaxChange = creationViewModel::ajusterMainsMax,
                    onCreer = creationViewModel::creer,
                    deviseParDefaut = compte.profil?.devise ?: "CAD",
                    paysParDefaut = compte.profil?.pays
                )
            }

            // Tableau de bord d'une tontine (l'id est passe dans la route)
            composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.IntType })
            ) { entreeDetail ->
                val id = entreeDetail.arguments?.getInt("id") ?: 0
                val detailViewModel: DetailViewModel = viewModel(factory = fabrique)
                val etatDetail by detailViewModel.etat.collectAsState()
                LaunchedEffect(id) { detailViewModel.charger(id) }

                DetailTontineEcran(
                    etat = etatDetail,
                    onRetour = { navigation.popBackStack() },
                    onRafraichir = detailViewModel::recharger,
                    // "Payer" ouvre la fenetre Interac / Mobile Money, puis recharge l'ecran
                    onSignaler = { cotisationId -> paiementViewModel.ouvrir(cotisationId) { detailViewModel.recharger() } },
                    onConfirmer = detailViewModel::confirmer,
                    onCloturer = detailViewModel::cloturer,
                    onFermerCelebration = detailViewModel::fermerCelebration,
                    onHistorique = { navigation.navigate(Routes.historique(id)) },
                    onTchat = { navigation.navigate(Routes.tchat(id)) },
                    onMembres = { navigation.navigate(Routes.membres(id)) },
                    onInviter = { navigation.navigate(Routes.inviter(id)) },
                    onTirage = { navigation.navigate(Routes.tirage(id)) },
                    onRecu = { cotisationId -> navigation.navigate(Routes.recu(cotisationId)) }
                )
            }

            // Recu d'une cotisation
            composable(route = Routes.RECU, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e ->
                val id = e.arguments?.getInt("id") ?: 0
                val recuViewModel: RecuViewModel = viewModel(factory = fabrique)
                val etatRecu by recuViewModel.etat.collectAsState()
                LaunchedEffect(id) { recuViewModel.charger(id) }
                RecuEcran(etatRecu, onRetour = { navigation.popBackStack() })
            }

            // Membres d'une tontine
            composable(route = Routes.MEMBRES, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e ->
                val id = e.arguments?.getInt("id") ?: 0
                val groupeViewModel: GroupeViewModel = viewModel(factory = fabrique)
                val etatGroupe by groupeViewModel.etat.collectAsState()
                LaunchedEffect(id) { groupeViewModel.charger(id) }
                MembresEcran(etatGroupe, onRetour = { navigation.popBackStack() }, onInviter = { navigation.navigate(Routes.inviter(id)) })
            }

            // Inviter : QR code et code a partager
            composable(route = Routes.INVITER, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e ->
                val id = e.arguments?.getInt("id") ?: 0
                val groupeViewModel: GroupeViewModel = viewModel(factory = fabrique)
                val etatGroupe by groupeViewModel.etat.collectAsState()
                LaunchedEffect(id) { groupeViewModel.charger(id) }
                InviterEcran(etatGroupe, onRetour = { navigation.popBackStack() }, onCreerCode = { groupeViewModel.creerCode(id) })
            }

            // Tirage au sort de l'ordre des beneficiaires
            composable(route = Routes.TIRAGE, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e ->
                val id = e.arguments?.getInt("id") ?: 0
                val groupeViewModel: GroupeViewModel = viewModel(factory = fabrique)
                val etatGroupe by groupeViewModel.etat.collectAsState()
                LaunchedEffect(id) { groupeViewModel.charger(id) }
                TirageEcran(etatGroupe, onRetour = { navigation.popBackStack() }, onTirer = { groupeViewModel.tirer(id) })
            }

            // Notifications
            composable(Routes.NOTIFICATIONS) {
                LaunchedEffect(Unit) { notificationsViewModel.charger() }
                NotificationsEcran(
                    etat = etatNotifications,
                    onRetour = { navigation.popBackStack() },
                    onToutLire = notificationsViewModel::toutLire,
                    onOuvrir = { id -> navigation.navigate(Routes.detail(id)) }
                )
            }

            // Tchat d'une tontine
            composable(
                route = Routes.TCHAT,
                arguments = listOf(navArgument("id") { type = NavType.IntType })
            ) { entreeTchat ->
                val id = entreeTchat.arguments?.getInt("id") ?: 0
                val tchatViewModel: TchatViewModel = viewModel(factory = fabrique)
                val etatTchat by tchatViewModel.etat.collectAsState()
                LaunchedEffect(id) { tchatViewModel.demarrer(id) }

                EcranTchat(
                    etat = etatTchat,
                    onRetour = { navigation.popBackStack() },
                    onEnvoyer = tchatViewModel::envoyer
                )
            }

            // Frise de tous les tours d'une tontine
            composable(
                route = Routes.HISTORIQUE,
                arguments = listOf(navArgument("id") { type = NavType.IntType })
            ) { entreeHistorique ->
                val id = entreeHistorique.arguments?.getInt("id") ?: 0
                val historiqueViewModel: HistoriqueViewModel = viewModel(factory = fabrique)
                val etatHistorique by historiqueViewModel.etat.collectAsState()
                LaunchedEffect(id) { historiqueViewModel.charger(id) }

                HistoriqueEcran(
                    etat = etatHistorique,
                    onRetour = { navigation.popBackStack() },
                    onRafraichir = { historiqueViewModel.charger(id) }
                )
            }

            // ---------- Onglet Calendrier ----------
            composable(Routes.CALENDRIER) {
                val suiviViewModel: SuiviTontineViewModel = viewModel(factory = fabrique)
                val etatSuivi by suiviViewModel.etat.collectAsState()
                LaunchedEffect(Unit) { suiviViewModel.charger() }

                CalendrierEcran(
                    etat = etatSuivi,
                    onRafraichir = suiviViewModel::charger,
                    onChoisir = suiviViewModel::choisir,
                    onOuvrir = { id -> navigation.navigate(Routes.detail(id)) }
                )
            }

            // ---------- Onglet Paiements ----------
            composable(Routes.PAIEMENTS) {
                val suiviViewModel: SuiviTontineViewModel = viewModel(factory = fabrique)
                val etatSuivi by suiviViewModel.etat.collectAsState()
                LaunchedEffect(Unit) { suiviViewModel.charger() }

                PaiementsEcran(
                    etat = etatSuivi,
                    onRafraichir = suiviViewModel::charger,
                    onChoisir = suiviViewModel::choisir,
                    onSignaler = { cotisationId -> paiementViewModel.ouvrir(cotisationId) { suiviViewModel.charger() } },
                    onRecu = { cotisationId -> navigation.navigate(Routes.recu(cotisationId)) }
                )
            }

            // ---------- Onglet Profil ----------
            composable(Routes.PROFIL) {
                val tontinesViewModel: TontinesViewModel = viewModel(factory = fabrique)
                val etatTontines by tontinesViewModel.etat.collectAsState()
                LaunchedEffect(Unit) {
                    compteViewModel.charger()
                    tontinesViewModel.charger()
                }

                ProfilEcran(
                    compte = compte,
                    reglages = reglages,
                    nombreTontines = etatTontines.tontines.size,
                    onChangerPhoto = compteViewModel::changerPhoto,
                    onChangerNom = compteViewModel::changerNom,
                    onChangerPays = compteViewModel::changerPays,
                    onApparence = { navigation.navigate(Routes.APPARENCE) },
                    onParametres = { navigation.navigate(Routes.PARAMETRES) },
                    onDeconnexion = deconnecter
                )
            }

            composable(Routes.PARAMETRES) {
                LaunchedEffect(Unit) { compteViewModel.charger() }
                val titreEmpreinte = stringResource(R.string.activer_empreinte)
                val sousTitreEmpreinte = stringResource(R.string.deverrouiller_sous)
                val annuler = stringResource(R.string.annuler)

                ParametresEcran(
                    reglages = reglages,
                    compte = compte,
                    empreinteDisponible = empreinteDisponible(contexte),
                    onRetour = { navigation.popBackStack() },
                    onChangerPays = compteViewModel::changerPays,
                    onLangue = { navigation.navigate(Routes.LANGUE) },
                    onApparence = { navigation.navigate(Routes.APPARENCE) },
                    onRappels = { actifs ->
                        reglagesStore.changerRappels(actifs)
                        if (actifs) Rappels.planifier(contexte) else Rappels.annuler(contexte)
                    },
                    onMessages = reglagesStore::changerMessages,
                    onNouveautes = reglagesStore::changerNouveautes,
                    onVerrou = { actif ->
                        val activite = contexte as? FragmentActivity
                        if (actif && activite != null) {
                            // On verifie l'empreinte AVANT d'activer le verrou
                            demanderEmpreinte(activite, titreEmpreinte, sousTitreEmpreinte, annuler) {
                                reglagesStore.changerVerrou(true)
                            }
                        } else {
                            reglagesStore.changerVerrou(false)
                        }
                    },
                    onChangerMotDePasse = compteViewModel::changerMotDePasse,
                    onChangerReception = compteViewModel::changerReception,
                    onTesterRappel = { Rappels.tester(contexte) },
                    onGuide = { navigation.navigate(Routes.GUIDE) }
                )
            }

            composable(Routes.LANGUE) {
                LangueEcran(
                    langue = reglages.langue,
                    onChoisir = { langue ->
                        if (langue != reglages.langue) {
                            reglagesStore.changerLangue(langue)
                            // Recree l'activite : tous les textes passent dans la nouvelle langue
                            (contexte as? Activity)?.recreate()
                        }
                    },
                    onRetour = { navigation.popBackStack() }
                )
            }

            composable(Routes.APPARENCE) {
                ApparenceEcran(
                    reglages = reglages,
                    onPalette = reglagesStore::changerPalette,
                    onMode = reglagesStore::changerMode,
                    onRetour = { navigation.popBackStack() }
                )
            }
        }
    }

    // Fenetre de paiement (par-dessus l'ecran en cours)
    if (etatPaiement.ouvert) {
        FenetrePaiement(
            etat = etatPaiement,
            onFermer = paiementViewModel::fermer,
            onConfirmerEnvoi = paiementViewModel::confirmerEnvoi,
            onPayerMomo = paiementViewModel::payerMomo
        )
    }

    // Fenetre "Rejoindre avec un code", puis ouverture de la tontine rejointe
    if (etatRejoindre.ouvert) {
        DialogueRejoindre(etatRejoindre, onRejoindre = rejoindreViewModel::rejoindre, onFermer = rejoindreViewModel::fermer)
    }
    LaunchedEffect(etatRejoindre.tontineRejointe) {
        etatRejoindre.tontineRejointe?.let { id ->
            rejoindreViewModel.termine()
            navigation.navigate(Routes.detail(id))
        }
    }

    // Connexion ou deconnexion : on va au bon ecran et on vide l'historique
    LaunchedEffect(etat.connecte) {
        val actuelle = navigation.currentDestination?.route
        if (etat.connecte) {
            if (actuelle in ROUTES_PUBLIQUES) allerA(navigation, Routes.ACCUEIL)
        } else if (actuelle != null && actuelle !in ROUTES_PUBLIQUES) {
            allerA(navigation, Routes.CONNEXION)
        }
    }
}

/** Barre de navigation du bas : Tontines, Calendrier, Paiements, Profil. */
@Composable
private fun BarreDuBas(ongletActif: String, routeActuelle: String?, onChoisir: (String) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        ONGLETS.forEach { onglet ->
            NavigationBarItem(
                selected = onglet.route == ongletActif,
                // Toucher l'onglet deja ouvert (ex. depuis un detail) ramene a son ecran principal
                onClick = { if (onglet.route != routeActuelle) onChoisir(onglet.route) },
                icon = { Icon(onglet.icone, contentDescription = null) },
                label = { Text(stringResource(onglet.titre)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    }
}

/** Navigue vers une route en effacant l'historique, si on n'y est pas deja. */
private fun allerA(navigation: NavHostController, route: String) {
    if (navigation.currentDestination?.route != route) {
        navigation.navigate(route) {
            popUpTo(navigation.graph.id) { inclusive = true }
        }
    }
}
