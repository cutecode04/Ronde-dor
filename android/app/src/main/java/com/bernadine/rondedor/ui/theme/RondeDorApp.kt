package com.bernadine.rondedor.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.bernadine.rondedor.R

/** Noms des routes de navigation. */
object Routes {
    const val CONNEXION = "connexion"
    const val INSCRIPTION = "inscription"
    const val ACCUEIL = "accueil"
}

/*
 * Point d'entree de l'interface : verifie la session, puis
 * affiche le bon ecran grace a la navigation Compose.
 */
@Composable
fun RondeDorApp(fabrique: FabriqueViewModel) {
    val navigation = rememberNavController()
    val authViewModel: AuthViewModel = viewModel(factory = fabrique)
    val etat by authViewModel.etat.collectAsState()

    // Pendant la verification de la session : roue de chargement
    if (!etat.sessionVerifiee) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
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
        composable(Routes.ACCUEIL) {
            // Ecran temporaire : remplace par "Mes tontines" a l'etape A5
            AccueilTemporaire(nom = etat.nom ?: "", onDeconnexion = authViewModel::deconnexion)
        }
    }

    // Quand l'etat de connexion change, on va au bon ecran
    // et on vide l'historique (le bouton Retour ne revient pas a la connexion).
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

@Composable
fun AccueilTemporaire(nom: String, onDeconnexion: () -> Unit) {
    FormulaireCentre {
        EnTeteApplication()
        Text(stringResource(R.string.bonjour, nom), style = MaterialTheme.typography.titleLarge)
        OutlinedButton(onClick = onDeconnexion) {
            Text(stringResource(R.string.deconnexion))
        }
    }
}