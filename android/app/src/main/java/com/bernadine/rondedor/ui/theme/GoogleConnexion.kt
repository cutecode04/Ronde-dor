package com.bernadine.rondedor.ui

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.bernadine.rondedor.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

/** Resultat de la fenetre "Se connecter avec Google". */
sealed class ResultatGoogle {
    data class Jeton(val idToken: String) : ResultatGoogle()
    object Annule : ResultatGoogle()
    object NonConfigure : ResultatGoogle()
    data class Erreur(val message: String?) : ResultatGoogle()
}

/*
 * Connexion avec Google (Credential Manager d'Android).
 * Android affiche la liste des comptes Google du telephone ; on recoit
 * un "ID token" signe par Google, que l'API Flask verifie avant de
 * creer la session. L'identifiant client (type Web) se met dans
 * res/values/config.xml (google_web_client_id).
 */
suspend fun demanderJetonGoogle(contexte: Context): ResultatGoogle {
    val clientId = contexte.getString(R.string.google_web_client_id)
    if (clientId.isBlank()) return ResultatGoogle.NonConfigure

    val option = GetSignInWithGoogleOption.Builder(clientId).build()
    val requete = GetCredentialRequest.Builder().addCredentialOption(option).build()
    return try {
        val reponse = CredentialManager.create(contexte).getCredential(contexte, requete)
        val identifiant = reponse.credential
        if (identifiant is CustomCredential &&
            identifiant.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            ResultatGoogle.Jeton(GoogleIdTokenCredential.createFrom(identifiant.data).idToken)
        } else {
            ResultatGoogle.Erreur(null)
        }
    } catch (e: GetCredentialCancellationException) {
        ResultatGoogle.Annule
    } catch (e: GetCredentialException) {
        ResultatGoogle.Erreur(e.message)
    }
}
