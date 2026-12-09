package com.bernadine.rondedor.data

import android.util.Log
import okhttp3.MediaType
import okhttp3.RequestBody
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

    suspend fun connexion(courriel: String, motDePasse: String): Result<ConnexionReponse> =
        ouvrirSession(appeler { api.connexion(ConnexionRequete(courriel, motDePasse)) })

    /** Connexion avec Google : le serveur verifie le jeton aupres de Google. */
    suspend fun connexionGoogle(idToken: String): Result<ConnexionReponse> =
        ouvrirSession(appeler { api.connexionGoogle(GoogleRequete(idToken)) })

    /** Memorise la session apres une connexion reussie. */
    private suspend fun ouvrirSession(resultat: Result<ConnexionReponse>): Result<ConnexionReponse> {
        resultat.onSuccess { reponse ->
            RetrofitClient.jeton = reponse.jeton
            session.enregistrer(reponse.jeton, reponse.id, reponse.nom)
        }
        return resultat
    }

    suspend fun motDePasseOublie(courriel: String) = appeler { api.motDePasseOublie(OubliRequete(courriel)) }

    suspend fun reinitialiser(courriel: String, code: String, nouveau: String) =
        appeler { api.reinitialiser(ReinitialisationRequete(courriel, code, nouveau)) }

    suspend fun changerMotDePasse(ancien: String, nouveau: String) =
        appeler { api.changerMotDePasse(MotDePasseRequete(ancien, nouveau)) }

    suspend fun inscription(
        nom: String,
        courriel: String,
        motDePasse: String,
        pays: String,
        devise: String
    ): Result<Utilisateur> =
        appeler { api.inscription(InscriptionRequete(nom, courriel, motDePasse, pays, devise)) }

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

    // ---------- Profil ----------

    suspend fun monProfil() = appeler { api.monProfil() }

    /** Change le nom, le pays ou la devise par defaut (champs null = inchanges). */
    suspend fun modifierProfil(nom: String? = null, pays: String? = null, devise: String? = null): Result<Utilisateur> =
        modifierProfil(ProfilRequete(nom, pays, devise))

    /** Modifie le profil (nom, pays, devise, informations pour recevoir le pot). */
    suspend fun modifierProfil(requete: ProfilRequete): Result<Utilisateur> {
        val resultat = appeler { api.modifierProfil(requete) }
        // Le nom memorise sur l'appareil suit la modification
        resultat.onSuccess { profil ->
            val jeton = session.lireJeton()
            if (jeton != null) session.enregistrer(jeton, profil.id, profil.nom)
        }
        return resultat
    }

    // ---------- Tontines ----------

    suspend fun mesTontines() = appeler { api.mesTontines() }

    suspend fun rechercher(courriel: String) = appeler { api.rechercher(courriel) }

    /** Trouve le compte de ce courriel, ou cree une invitation s'il n'existe pas. */
    suspend fun inviter(courriel: String) = appeler { api.inviter(InvitationRequete(courriel)) }

    /** Id de la personne connectee (memorise sur l'appareil). */
    suspend fun monId(): Int? = session.lireId()

    suspend fun creerTontine(requete: NouvelleTontineRequete) = appeler { api.creerTontine(requete) }

    suspend fun tableauDeBord(tontineId: Int) = appeler { api.tableauDeBord(tontineId) }

    suspend fun historique(tontineId: Int) = appeler { api.historique(tontineId) }

    suspend fun signaler(cotisationId: Int, mode: String? = null) =
        appeler { api.signaler(cotisationId, SignalementRequete(mode)) }

    suspend fun confirmer(cotisationId: Int) = appeler { api.confirmer(cotisationId) }

    suspend fun cloturerTour(tontineId: Int) = appeler { api.cloturerTour(tontineId) }

    // ---------- Suivi ----------

    suspend fun tours(tontineId: Int) = appeler { api.tours(tontineId) }

    suspend fun calendrier() = appeler { api.calendrier() }

    suspend fun mesCotisations() = appeler { api.mesCotisations() }

    // ---------- Tchat et paiement ----------

    suspend fun messages(tontineId: Int, apres: Int) = appeler { api.messages(tontineId, apres) }

    suspend fun envoyerMessage(tontineId: Int, texte: String) =
        appeler { api.envoyerMessage(tontineId, MessageRequete(texte)) }

    suspend fun infosPaiement(cotisationId: Int) = appeler { api.infosPaiement(cotisationId) }

    // ---------- Ecrans de la maquette ----------

    suspend fun paiementsTontine(tontineId: Int) = appeler { api.paiementsTontine(tontineId) }

    suspend fun recu(cotisationId: Int) = appeler { api.recu(cotisationId) }

    suspend fun membres(tontineId: Int) = appeler { api.membres(tontineId) }

    suspend fun codeInvitation(tontineId: Int) = appeler { api.codeInvitation(tontineId) }

    suspend fun rejoindre(code: String) = appeler { api.rejoindre(CodeRequete(code)) }

    suspend fun tirage(tontineId: Int) = appeler { api.tirage(tontineId) }

    suspend fun notifications() = appeler { api.notifications() }

    suspend fun notificationsLues() = appeler { api.notificationsLues() }

    // ---------- Photos de profil ----------

    /** Envoie ma photo (JPEG reduit) au serveur pour que les membres la voient. */
    suspend fun envoyerPhoto(jpeg: ByteArray) =
        appeler { api.envoyerPhoto(RequestBody.create(MediaType.parse("image/jpeg"), jpeg)) }

    /** Photo d'un membre (octets JPEG), ou null s'il n'en a pas. */
    suspend fun photo(utilisateurId: Int): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val reponse = api.photo(utilisateurId)
            if (reponse.isSuccessful) reponse.body()?.bytes() else null
        } catch (e: IOException) {
            null
        }
    }

    // ---------- Paiement MTN Mobile Money ----------

    suspend fun modeMomo() = appeler { api.modeMomo() }

    /** Lance la demande de paiement MTN sur le numero du membre. */
    suspend fun payerMomo(cotisationId: Int, numero: String, operateur: String) =
        appeler { api.payerMomo(cotisationId, MomoRequete(numero, operateur)) }

    /** Etat de la demande : PENDING, SUCCESSFUL ou FAILED. */
    suspend fun statutMomo(reference: String) = appeler { api.statutMomo(reference) }
}
