package com.bernadine.rondedor.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.bernadine.rondedor.MainActivity
import com.bernadine.rondedor.R
import com.bernadine.rondedor.ui.formaterDate
import com.bernadine.rondedor.ui.formaterMontant
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

/*
 * Rappels de paiement (criteres 4.2 et 4.3).
 * WorkManager lance RappelWorker en arriere-plan toutes les 12 heures,
 * meme si l'application est fermee. Le travail interroge l'API
 * (route /api/calendrier) et affiche une notification pour chaque
 * cotisation a payer aujourd'hui ou demain.
 */
object Rappels {

    private const val CANAL = "rappels_paiement"
    private const val TRAVAIL_PERIODIQUE = "rappels_periodiques"

    /** Canal de notification (obligatoire depuis Android 8). */
    fun creerCanal(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                CANAL,
                context.getString(R.string.canal_rappels),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = context.getString(R.string.canal_rappels_description) }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
        }
    }

    /** Planifie la verification toutes les 12 heures (KEEP : pas de doublon). */
    fun planifier(context: Context) {
        val contraintes = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val travail = PeriodicWorkRequestBuilder<RappelWorker>(12, TimeUnit.HOURS)
            .setConstraints(contraintes)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(TRAVAIL_PERIODIQUE, ExistingPeriodicWorkPolicy.KEEP, travail)
    }

    /** Arrete les rappels (l'utilisatrice les a desactives). */
    fun annuler(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(TRAVAIL_PERIODIQUE)
    }

    /** Envoie tout de suite un rappel de demonstration (bouton dans Parametres). */
    fun tester(context: Context) {
        val travail = OneTimeWorkRequestBuilder<RappelWorker>()
            .setInputData(workDataOf(RappelWorker.CLE_DEMO to true))
            .build()
        WorkManager.getInstance(context).enqueue(travail)
    }

    /** Affiche une notification, si la permission est accordee. */
    fun notifier(context: Context, id: Int, titre: String, texte: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        // Toucher la notification ouvre l'application
        val ouvrir = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(titre)
            .setContentText(texte)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texte))
            .setContentIntent(ouvrir)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // Permission retiree entre-temps : on n'affiche rien
        }
    }
}

/**
 * Travail en arriere-plan (CoroutineWorker : s'execute hors du fil principal).
 */
class RappelWorker(contexte: Context, parametres: WorkerParameters) : CoroutineWorker(contexte, parametres) {

    override suspend fun doWork(): Result {
        val demo = inputData.getBoolean(CLE_DEMO, false)
        // Textes dans la langue choisie dans l'application
        val context = ReglagesStore.appliquerLangue(applicationContext)
        val reglages = ReglagesStore(applicationContext).reglages.value
        if (!demo && !reglages.rappels) return Result.success()

        // Personne n'est connecte : aucun rappel
        val jeton = SessionStore(applicationContext).lireJeton() ?: return Result.success()
        RetrofitClient.jeton = jeton

        val echeances = try {
            val reponse = RetrofitClient.api.calendrier()
            if (!reponse.isSuccessful) return Result.success()   // ex. jeton expire
            reponse.body().orEmpty()
        } catch (e: IOException) {
            return Result.retry()   // serveur injoignable : WorkManager reessaiera plus tard
        }

        val aPayer = echeances.filter { it.aPayerCents > 0 }

        if (demo) {
            val prochaine = aPayer.firstOrNull()
            if (prochaine == null) {
                Rappels.notifier(context, 1, context.getString(R.string.rappel_titre), context.getString(R.string.rappel_rien))
            } else {
                envoyer(context, prochaine)
            }
            return Result.success()
        }

        // Cotisations dont la date limite est aujourd'hui ou demain (ou depassee)
        val demain = dateIso(1)
        val dejaEnvoyes = applicationContext.getSharedPreferences("rappels_envoyes", Context.MODE_PRIVATE)
        aPayer.filter { it.dateLimite <= demain }.forEach { echeance ->
            val cle = "${echeance.tourId}-${echeance.dateLimite}"
            if (!dejaEnvoyes.getBoolean(cle, false)) {
                envoyer(context, echeance)
                dejaEnvoyes.edit().putBoolean(cle, true).apply()
            }
        }
        return Result.success()
    }

    private fun envoyer(context: Context, echeance: Echeance) {
        val montant = formaterMontant(echeance.aPayerCents, echeance.devise)
        val texte = if (echeance.dateLimite < dateIso(0)) {
            context.getString(R.string.rappel_retard, montant, echeance.tontineNom)
        } else {
            context.getString(R.string.rappel_texte, montant, echeance.tontineNom, formaterDate(echeance.dateLimite))
        }
        Rappels.notifier(context, echeance.tourId, context.getString(R.string.rappel_titre), texte)
    }

    /** Date du jour + n jours, au format AAAA-MM-JJ (comme l'API). */
    private fun dateIso(jours: Int): String {
        val calendrier = Calendar.getInstance()
        calendrier.add(Calendar.DAY_OF_YEAR, jours)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendrier.time)
    }

    companion object {
        const val CLE_DEMO = "demo"
    }
}
