package com.bernadine.rondedor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.bernadine.rondedor.data.RondeRepository
import com.bernadine.rondedor.data.SessionStore
import com.bernadine.rondedor.ui.FabriqueViewModel
import com.bernadine.rondedor.ui.RondeDorApp
import com.bernadine.rondedor.ui.theme.RondeDorTheme

/*
 * Activite unique de l'application.
 * Elle cree le Repository et la fabrique de ViewModel,
 * puis affiche l'interface Compose.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = RondeRepository(SessionStore(applicationContext))
        val fabrique = FabriqueViewModel(repository)

        setContent {
            RondeDorTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    // safeDrawingPadding : evite la barre d'etat et l'encoche
                    Box(modifier = Modifier.safeDrawingPadding()) {
                        RondeDorApp(fabrique)
                    }
                }
            }
        }
    }
}