package com.bernadine.rondedor.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.delay

/** Noms des routes de navigation. */
object Routes {
    const val CONNEXION = "connexion"
    const val INSCRIPTION = "inscription"
    const val ACCUEIL = "accueil"
    const val CREATION = "creation"
    const val DETAIL = "detail/{id}"
    fun detail(id: Int) = "detail/$id"
}

/*
 * Point d'entree de l'interface : ecran de lancement anime,
 * verification de la session, puis navigation entre les ecrans.
 */
@Composable
fun RondeDorApp(fabrique: FabriqueViewModel) {
    val navigation = rememberNavController()
    val authViewModel: AuthViewModel = viewModel(factory = fabrique)
    val etat by authViewModel.etat.collectAsState()

    // Ecran de lancement : affiche au moins 1,6 seconde au demarrage
    var lancementTermine by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1600)
        lancementTermine = true
    }

    if (!etat.sessionVerifiee || !lancementTermine) {
        EcranLancement()
        return
    }

    NavHost(
        navController = navigation,
        startDestination = if (etat.connecte) Routes.ACCUEIL else Routes.CONNEXION
    ) {
        composable(Routes.CONNEXION) {
            ConnexionEcran(
                etat = etat,
                onConnexion = authViewModel::connexion,
                onAllerInscription = {
                    authViewModel.effacerErreur()
                    navigation.navigate(Routes.INSCRIPTION)
                }
            )
        }

        composable(Routes.INSCRIPTION) {
            InscriptionEcran(
                etat = etat,
                onInscription = authViewModel::inscription,
                onAllerConnexion = {
                    authViewModel.effacerErreur()
                    navigation.popBackStack()
                }
            )
        }

        // Liste des tontines (rechargee a chaque retour sur l'ecran)
        composable(Routes.ACCUEIL) {
            val tontinesViewModel: TontinesViewModel = viewModel(factory = fabrique)
            val etatTontines by tontinesViewModel.etat.collectAsState()
            LaunchedEffect(Unit) { tontinesViewModel.charger() }

            MesTontinesEcran(
                etat = etatTontines,
                nom = etat.nom ?: "",
                onOuvrir = { id -> navigation.navigate(Routes.detail(id)) },
                onRafraichir = tontinesViewModel::charger,
                onDeconnexion = authViewModel::deconnexion,
                onCreer = { navigation.navigate(Routes.CREATION) }
            )
        }

        // Creation d'une tontine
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
                onCreer = creationViewModel::creer
            )
        }

        // Tableau de bord d'une tontine (l'id est passe dans la route)
        composable(
            route = Routes.DETAIL,
            arguments = listOf(navArgument("id") { type = NavType.IntType })
        ) { entree ->
            val id = entree.arguments?.getInt("id") ?: 0
            val detailViewModel: DetailViewModel = viewModel(factory = fabrique)
            val etatDetail by detailViewModel.etat.collectAsState()
            LaunchedEffect(id) { detailViewModel.charger(id) }

            DetailTontineEcran(
                etat = etatDetail,
                onRetour = { navigation.popBackStack() },
                onRafraichir = detailViewModel::recharger,
                onSignaler = detailViewModel::signaler,
                onConfirmer = detailViewModel::confirmer,
                onCloturer = detailViewModel::cloturer,
                onFermerCelebration = detailViewModel::fermerCelebration
            )
        }
    }

    // Quand l'etat de connexion change, on va au bon ecran
    // et on vide l'historique de navigation.
    LaunchedEffect(etat.connecte) {
        allerA(navigation, if (etat.connecte) Routes.ACCUEIL else Routes.CONNEXION)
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