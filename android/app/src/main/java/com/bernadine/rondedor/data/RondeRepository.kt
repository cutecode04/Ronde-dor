package com.bernadine.rondedor.data

import android.util.Log
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException

/** Erreur lorsque le serveur ne repond pas (affichee avec une ressource traduite). */
class ErreurReseau : Exception()

/*
 * Repository : point d'acces unique aux donnees (patron Repository).
 * Les ViewModel ne parlent jamais directement a Retrofit.
 * Chaque appel s'execute sur Dispatchers.IO (fil d'arriere-plan)
 * et renvoie un Result : succes avec la donnee, ou echec avec le message.
 */
class RondeRepository(private val session: SessionStore) {

    private val api = RetrofitClient.api
    private val gson = Gson()

    /** Execute un appel reseau hors du fil principal et transforme la reponse en Result. */
    private suspend fun <T> appeler(bloc: suspend () -> Response<T>): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                val reponse = bloc()
                val corps = reponse.body()
                if (reponse.isSuccessful && corps != null) {
                    Result.success(corps)
                } else {
                    Result.failure(Exception(lireMessageErreur(reponse)))
                }
            } catch (e: IOException) {
                // Trace technique dans Logcat pour le debogage (aucune donnee sensible)
                Log.e("RondeRepository", "Erreur reseau : ${e.message}", e)
                Result.failure(ErreurReseau())
            }
        }

    /** Lit le message {"erreur": "..."} renvoye par l'API. */
    private fun lireMessageErreur(reponse: Response<*>): String {
        return try {
            val texte = reponse.errorBody()?.string()
            gson.fromJson(texte, ErreurApi::class.java)?.erreur ?: "Erreur ${reponse.code()}"
        } catch (e: Exception) {
            "Erreur ${reponse.code()}"
        }
    }

    // ---------- Session ----------

    suspend fun connexion(courriel: String, motDePasse: String): Result<ConnexionReponse> {
        val resultat = appeler { api.connexion(ConnexionRequete(courriel, motDePasse)) }
        resultat.onSuccess { reponse ->
            RetrofitClient.jeton = reponse.jeton
            session.enregistrer(reponse.jeton, reponse.id, reponse.nom)
        }
        return resultat
    }

    suspend fun inscription(nom: String, courriel: String, motDePasse: String): Result<Utilisateur> =
        appeler { api.inscription(InscriptionRequete(nom, courriel, motDePasse)) }

    /** Au demarrage : recharge le jeton et verifie qu'il est encore valide. */
    suspend fun restaurerSession(): Boolean {
        val jeton = session.lireJeton() ?: return false
        RetrofitClient.jeton = jeton
        val valide = appeler { api.monProfil() }.isSuccess
        if (!valide) deconnexion()
        return valide
    }

    suspend fun deconnexion() {
        RetrofitClient.jeton = null
        session.effacer()
    }

    suspend fun nomUtilisateur(): String? = session.lireNom()

    // ---------- Tontines ----------

    suspend fun mesTontines() = appeler { api.mesTontines() }

    suspend fun rechercher(courriel: String) = appeler { api.rechercher(courriel) }

    suspend fun creerTontine(requete: NouvelleTontineRequete) = appeler { api.creerTontine(requete) }

    suspend fun tableauDeBord(tontineId: Int) = appeler { api.tableauDeBord(tontineId) }

    suspend fun historique(tontineId: Int) = appeler { api.historique(tontineId) }

    suspend fun signaler(cotisationId: Int) = appeler { api.signaler(cotisationId) }

    suspend fun confirmer(cotisationId: Int) = appeler { api.confirmer(cotisationId) }

    suspend fun cloturerTour(tontineId: Int) = appeler { api.cloturerTour(tontineId) }
}