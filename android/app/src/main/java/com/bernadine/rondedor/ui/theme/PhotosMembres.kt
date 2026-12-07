package com.bernadine.rondedor.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.bernadine.rondedor.data.RondeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * Photos des membres (tchat, ronde, membres, paiements...).
 * Chaque photo est demandee UNE fois au serveur, puis gardee en
 * memoire pendant que l'application est ouverte (cache).
 * mutableStateMapOf : quand une photo arrive, Compose redessine
 * automatiquement les avatars qui l'affichent.
 */
object PhotosMembres {

    private lateinit var repo: RondeRepository

    // id de l'utilisateur -> photo (null = cette personne n'a pas de photo)
    private val photos = mutableStateMapOf<Int, ImageBitmap?>()
    private val enCours = mutableSetOf<Int>()

    fun initialiser(repository: RondeRepository) {
        repo = repository
    }

    /** Photo deja chargee, ou null. */
    fun photo(utilisateurId: Int): ImageBitmap? = photos[utilisateurId]

    /** Demande la photo au serveur si on ne l'a pas encore. */
    suspend fun charger(utilisateurId: Int) {
        if (!::repo.isInitialized || photos.containsKey(utilisateurId) || !enCours.add(utilisateurId)) return
        try {
            val octets = repo.photo(utilisateurId)
            val image = octets?.let {
                withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
            }
            photos[utilisateurId] = image
        } finally {
            enCours.remove(utilisateurId)
        }
    }

    /** Ma nouvelle photo : visible tout de suite partout, sans attendre le serveur. */
    fun mettre(utilisateurId: Int, image: Bitmap?) {
        photos[utilisateurId] = image?.asImageBitmap()
    }

    /** A la deconnexion : on oublie toutes les photos. */
    fun vider() {
        photos.clear()
    }
}
