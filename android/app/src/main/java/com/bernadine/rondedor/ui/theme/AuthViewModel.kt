package com.bernadine.rondedor.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bernadine.rondedor.R
import com.bernadine.rondedor.data.ErreurReseau
import com.bernadine.rondedor.data.RondeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Etat des ecrans de connexion et d'inscription.
 * erreurRes : message traduit (ressource), erreurTexte : message de l'API.
 */
data class AuthEtat(
    val sessionVerifiee: Boolean = false,
    val connecte: Boolean = false,
    val nom: String? = null,
    val chargement: Boolean = false,
    @StringRes val erreurRes: Int? = null,
    val erreurTexte: String? = null,
    // Mot de passe oublie : 0 = rien, 1 = code envoye, 2 = mot de passe change
    val etapeOubli: Int = 0,
    val oubliEnCours: Boolean = false,
    val oubliMessage: MessageUi? = null
)

/*
 * ViewModel de l'authentification (architecture MVVM).
 * Il survit a la rotation de l'ecran et lance les appels reseau
 * dans viewModelScope (coroutines, hors du fil principal).
 * L'interface observe "etat" (patron Observer).
 */
class AuthViewModel(private val repo: RondeRepository) : ViewModel() {

    private val _etat = MutableStateFlow(AuthEtat())
    val etat: StateFlow<AuthEtat> = _etat.asStateFlow()

    init {
        // Au demarrage : la personne est-elle deja connectee ?
        viewModelScope.launch {
            val valide = repo.restaurerSession()
            val nom = if (valide) repo.nomUtilisateur() else null
            _etat.update { it.copy(sessionVerifiee = true, connecte = valide, nom = nom) }
        }
    }

    fun connexion(courriel: String, motDePasse: String) {
        // Validation locale avant d'appeler l'API
        if (courriel.isBlank() || motDePasse.isBlank()) {
            afficherErreur(R.string.erreur_champs)
            return
        }
        viewModelScope.launch {
            _etat.update { it.copy(chargement = true, erreurRes = null, erreurTexte = null) }
            repo.connexion(courriel.trim(), motDePasse)
                .onSuccess { reponse ->
                    _etat.update { it.copy(chargement = false, connecte = true, nom = reponse.nom) }
                }
                .onFailure { e -> afficherEchec(e) }
        }
    }

    fun inscription(
        nom: String,
        courriel: String,
        motDePasse: String,
        confirmation: String,
        pays: String,
        devise: String
    ) {
        when {
            nom.isBlank() || courriel.isBlank() || motDePasse.isBlank() -> {
                afficherErreur(R.string.erreur_champs); return
            }
            motDePasse.length < 8 -> {
                afficherErreur(R.string.erreur_mdp_court); return
            }
            motDePasse != confirmation -> {
                afficherErreur(R.string.erreur_mdp_different); return
            }
        }
        viewModelScope.launch {
            _etat.update { it.copy(chargement = true, erreurRes = null, erreurTexte = null) }
            val resultat = repo.inscription(nom.trim(), courriel.trim(), motDePasse, pays, devise)
            if (resultat.isSuccess) {
                // Compte cree : on connecte directement la personne
                connexion(courriel, motDePasse)
            } else {
                afficherEchec(resultat.exceptionOrNull())
            }
        }
    }

    /** Connexion avec Google : le serveur verifie le jeton. */
    fun connexionGoogle(idToken: String) {
        viewModelScope.launch {
            _etat.update { it.copy(chargement = true, erreurRes = null, erreurTexte = null) }
            repo.connexionGoogle(idToken)
                .onSuccess { reponse -> _etat.update { it.copy(chargement = false, connecte = true, nom = reponse.nom) } }
                .onFailure { e -> afficherEchec(e) }
        }
    }

    /** Message affiche sous les boutons (ex. "Google non configure"). */
    fun afficherInfo(@StringRes message: Int) = afficherErreur(message)

    /** Mot de passe oublie, etape 1 : envoyer un code par courriel. */
    fun demanderCode(courriel: String) {
        if (courriel.isBlank()) {
            _etat.update { it.copy(oubliMessage = MessageUi(res = R.string.erreur_champs)) }
            return
        }
        viewModelScope.launch {
            _etat.update { it.copy(oubliEnCours = true, oubliMessage = null) }
            repo.motDePasseOublie(courriel.trim())
                .onSuccess { _etat.update { it.copy(oubliEnCours = false, etapeOubli = 1) } }
                .onFailure { e -> _etat.update { it.copy(oubliEnCours = false, oubliMessage = e.versMessageUi()) } }
        }
    }

    /** Etape 2 : code recu + nouveau mot de passe. */
    fun reinitialiser(courriel: String, code: String, nouveau: String) {
        if (nouveau.length < 8) {
            _etat.update { it.copy(oubliMessage = MessageUi(res = R.string.erreur_mdp_court)) }
            return
        }
        viewModelScope.launch {
            _etat.update { it.copy(oubliEnCours = true, oubliMessage = null) }
            repo.reinitialiser(courriel.trim(), code.trim(), nouveau)
                .onSuccess { _etat.update { it.copy(oubliEnCours = false, etapeOubli = 2) } }
                .onFailure { e -> _etat.update { it.copy(oubliEnCours = false, oubliMessage = e.versMessageUi()) } }
        }
    }

    fun fermerOubli() {
        _etat.update { it.copy(etapeOubli = 0, oubliMessage = null, oubliEnCours = false) }
    }

    fun deconnexion() {
        viewModelScope.launch {
            repo.deconnexion()
            _etat.value = AuthEtat(sessionVerifiee = true)
        }
    }

    /** Efface le message d'erreur (ex. en changeant d'ecran). */
    fun effacerErreur() {
        _etat.update { it.copy(erreurRes = null, erreurTexte = null) }
    }

    private fun afficherErreur(@StringRes message: Int) {
        _etat.update { it.copy(chargement = false, erreurRes = message, erreurTexte = null) }
    }

    private fun afficherEchec(e: Throwable?) {
        if (e is ErreurReseau) {
            afficherErreur(R.string.erreur_reseau)
        } else {
            _etat.update { it.copy(chargement = false, erreurRes = null, erreurTexte = e?.message) }
        }
    }
}