package com.bernadine.rondedor

import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import com.bernadine.rondedor.data.PhotoProfil
import com.bernadine.rondedor.data.Rappels
import com.bernadine.rondedor.data.ReglagesStore
import com.bernadine.rondedor.data.RondeRepository
import com.bernadine.rondedor.data.SessionStore
import com.bernadine.rondedor.ui.FabriqueViewModel
import com.bernadine.rondedor.ui.PhotosMembres
import com.bernadine.rondedor.ui.RondeDorApp
import com.bernadine.rondedor.ui.theme.RondeDorTheme

/*
 * Activite unique de l'application.
 * FragmentActivity (et non ComponentActivity) : la fenetre systeme
 * de l'empreinte digitale (BiometricPrompt) en a besoin.
 * Elle applique la langue choisie, cree le Repository et la fabrique
 * de ViewModel, puis affiche l'interface Compose avec le theme choisi.
 */
class MainActivity : FragmentActivity() {

    /** Applique la langue choisie dans Parametres AVANT l'affichage. */
    override fun attachBaseContext(nouveauContexte: Context) {
        super.attachBaseContext(ReglagesStore.appliquerLangue(nouveauContexte))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = RondeRepository(SessionStore(applicationContext))
        val fabrique = FabriqueViewModel(repository, PhotoProfil(applicationContext))
        // Photos des membres (tchat, ronde...) demandees au serveur par le Repository
        PhotosMembres.initialiser(repository)
        val reglagesStore = ReglagesStore(applicationContext)

        // Canal des notifications de rappel (nom dans la langue choisie)
        Rappels.creerCanal(this)

        setContent {
            val reglages by reglagesStore.reglages.collectAsState()
            // Theme choisi dans Apparence : palette (rose, bleu, emeraude, lilas) et mode
            RondeDorTheme(palette = reglages.palette, mode = reglages.mode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    // safeDrawingPadding : evite la barre d'etat et l'encoche
                    Box(modifier = Modifier.safeDrawingPadding()) {
                        RondeDorApp(fabrique, reglagesStore)
                    }
                }
            }
        }
    }
}
