package com.bernadine.rondedor.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/*
 * Photo de profil choisie avec le selecteur de photos d'Android
 * (fonction de la plateforme, critere 4.2).
 * La photo est copiee, reduite, dans le dossier PRIVE de l'application.
 * Une petite version (400 px) est aussi envoyee au serveur pour que
 * les membres de mes tontines la voient (tchat, ronde, membres...).
 */
class PhotoProfil(private val context: Context) {

    private val fichier = File(context.filesDir, "photo_profil.jpg")

    /** Copie et reduit l'image choisie (fil d'arriere-plan). */
    suspend fun enregistrer(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            // 1. Lire seulement la taille de l'image
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }

            // 2. Reduire pour ne pas charger une photo de 12 Mpx en memoire
            var reduction = 1
            while (options.outWidth / reduction > 1024 || options.outHeight / reduction > 1024) reduction *= 2
            val image = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = reduction })
            } ?: return@withContext null

            fichier.outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            image
        } catch (e: Exception) {
            null
        }
    }

    /** Petite version JPEG (400 px max) a envoyer au serveur. */
    suspend fun versionReduite(): ByteArray? = withContext(Dispatchers.IO) {
        val image = if (fichier.exists()) BitmapFactory.decodeFile(fichier.path) else null
        image?.let {
            val echelle = minOf(1f, 400f / maxOf(it.width, it.height))
            val petite = Bitmap.createScaledBitmap(it, (it.width * echelle).toInt(), (it.height * echelle).toInt(), true)
            ByteArrayOutputStream().use { sortie ->
                petite.compress(Bitmap.CompressFormat.JPEG, 80, sortie)
                sortie.toByteArray()
            }
        }
    }

    /** Enregistre la photo recue du serveur (ex. connexion sur un nouveau telephone). */
    suspend fun enregistrerOctets(jpeg: ByteArray): Bitmap? = withContext(Dispatchers.IO) {
        val image = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size) ?: return@withContext null
        fichier.writeBytes(jpeg)
        image
    }

    /** Recharge la photo enregistree, ou null s'il n'y en a pas. */
    suspend fun lire(): Bitmap? = withContext(Dispatchers.IO) {
        if (fichier.exists()) BitmapFactory.decodeFile(fichier.path) else null
    }

    /** Supprime la photo (a la deconnexion : la prochaine personne ne la voit pas). */
    suspend fun supprimer() = withContext(Dispatchers.IO) { fichier.delete() }
}
