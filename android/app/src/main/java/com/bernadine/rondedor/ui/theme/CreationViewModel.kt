package com.bernadine.rondedor.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bernadine.rondedor.R
import com.bernadine.rondedor.data.MembreRequete
import com.bernadine.rondedor.data.NouvelleTontineRequete
import com.bernadine.rondedor.data.RondeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode

/** Valeurs saisies dans le formulaire de creation. */
data class FormulaireTontine(
    val nom: String,
    val montantTexte: String,
    val devise: String,
    val frequenceTexte: String,
    val unite: String,          // "jours" ou "semaines"
    val dateDebut: String,      // format AAAA-MM-JJ
    val modeOrdre: String,      // "fixe", "inscription" ou "tirage"
    val mainsMax: Int
)

/** Un membre trouve par son courriel et ajoute a la future tontine. */
data class MembreAjoute(
    val id: Int,
    val nom: String,
    val courriel: String,
    val mains: Int = 1,
    val invite: Boolean = false     // pas encore de compte : on lui envoie une invitation
)

/** Etat de l'ecran de creation. */
data class CreationEtat(
    val membres: List<MembreAjoute> = emptyList(),
    val rechercheEnCours: Boolean = false,
    val enregistrement: Boolean = false,
    val message: MessageUi? = null,
    val tontineCreeeId: Int? = null     // non null = creation reussie
)

/*
 * ViewModel de la creation d'une tontine : recherche des membres,
 * validation du formulaire, puis envoi a l'API.
 */
class CreationViewModel(private val repo: RondeRepository) : ViewModel() {

    private val _etat = MutableStateFlow(CreationEtat())
    val etat: StateFlow<CreationEtat> = _etat.asStateFlow()

    /**
     * Ajoute un membre par son courriel. S'il n'a pas encore de compte,
     * l'API cree une invitation : il retrouvera la tontine en s'inscrivant.
     */
    fun ajouterMembre(courriel: String) {
        val courrielPropre = courriel.trim().lowercase()
        if (courrielPropre.isBlank()) return
        // Validation locale du format du courriel (critere 4.6)
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(courrielPropre).matches()) {
            afficherErreur(R.string.erreur_courriel)
            return
        }
        if (_etat.value.membres.any { it.courriel == courrielPropre }) {
            afficherErreur(R.string.erreur_membre_double)
            return
        }
        viewModelScope.launch {
            _etat.update { it.copy(rechercheEnCours = true, message = null) }
            val monId = repo.monId()
            repo.inviter(courrielPropre)
                .onSuccess { utilisateur ->
                    _etat.update { etat ->
                        when {
                            // L'organisatrice fait deja partie de la tontine
                            utilisateur.id == monId ->
                                etat.copy(rechercheEnCours = false, message = MessageUi(res = R.string.erreur_soi_meme))
                            etat.membres.any { it.id == utilisateur.id } ->
                                etat.copy(rechercheEnCours = false, message = MessageUi(res = R.string.erreur_membre_double))
                            else -> etat.copy(
                                rechercheEnCours = false,
                                message = null,
                                membres = etat.membres + MembreAjoute(
                                    utilisateur.id, utilisateur.nom, utilisateur.courriel,
                                    invite = utilisateur.invite == true
                                )
                            )
                        }
                    }
                }
                .onFailure { e -> _etat.update { it.copy(rechercheEnCours = false, message = e.versMessageUi()) } }
        }
    }

    fun retirerMembre(id: Int) {
        _etat.update { etat -> etat.copy(membres = etat.membres.filterNot { it.id == id }) }
    }

    fun changerMains(id: Int, mains: Int) {
        _etat.update { etat ->
            etat.copy(membres = etat.membres.map { if (it.id == id) it.copy(mains = mains.coerceAtLeast(1)) else it })
        }
    }

    /** Quand le maximum de mains baisse, on ramene chaque membre sous ce maximum. */
    fun ajusterMainsMax(max: Int) {
        _etat.update { etat -> etat.copy(membres = etat.membres.map { it.copy(mains = it.mains.coerceAtMost(max)) }) }
    }

    /** Valide le formulaire puis envoie la tontine a l'API. */
    fun creer(formulaire: FormulaireTontine) {
        if (formulaire.nom.isBlank()) { afficherErreur(R.string.erreur_champs); return }

        val montantCents = convertirEnCents(formulaire.montantTexte)
        if (montantCents == null || montantCents <= 0) { afficherErreur(R.string.erreur_montant); return }

        val frequence = formulaire.frequenceTexte.toIntOrNull()
        if (frequence == null || frequence <= 0) { afficherErreur(R.string.erreur_frequence); return }

        if (_etat.value.membres.isEmpty()) { afficherErreur(R.string.erreur_membres); return }

        val requete = NouvelleTontineRequete(
            nom = formulaire.nom.trim(),
            montantCents = montantCents,
            devise = formulaire.devise,
            frequenceValeur = frequence,
            frequenceUnite = formulaire.unite,
            dateDebut = formulaire.dateDebut,
            modeOrdre = formulaire.modeOrdre,
            mainsMax = formulaire.mainsMax,
            membres = _etat.value.membres.map { MembreRequete(it.id, it.mains) }
        )

        viewModelScope.launch {
            _etat.update { it.copy(enregistrement = true, message = null) }
            repo.creerTontine(requete)
                .onSuccess { reponse -> _etat.update { it.copy(enregistrement = false, tontineCreeeId = reponse.id) } }
                .onFailure { e -> _etat.update { it.copy(enregistrement = false, message = e.versMessageUi()) } }
        }
    }

    /**
     * Convertit le texte saisi en cents, sans erreur d'arrondi :
     * "50" -> 5000, "12,5" -> 1250, "9.99" -> 999. Renvoie null si invalide.
     */
    private fun convertirEnCents(texte: String): Long? = try {
        BigDecimal(texte.trim().replace(',', '.').replace(" ", ""))
            .movePointRight(2)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    } catch (e: Exception) {
        null
    }

    private fun afficherErreur(@StringRes message: Int) {
        _etat.update { it.copy(message = MessageUi(res = message)) }
    }
}