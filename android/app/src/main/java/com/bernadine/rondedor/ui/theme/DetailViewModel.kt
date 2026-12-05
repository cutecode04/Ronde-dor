package com.bernadine.rondedor.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bernadine.rondedor.data.Cotisation
import com.bernadine.rondedor.data.RondeRepository
import com.bernadine.rondedor.data.TableauDeBord
import com.bernadine.rondedor.data.TourHistorique
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Etat de l'ecran de detail d'une tontine. */
data class DetailEtat(
    val chargement: Boolean = false,
    val tableau: TableauDeBord? = null,
    val historique: List<TourHistorique> = emptyList(),
    val actionEnCours: Boolean = false,
    val message: MessageUi? = null,
    // Augmente a chaque paiement confirme : sert a jouer un son (etape A7)
    val confirmations: Int = 0,
    // Cotisation qui vient d'etre confirmee : affiche l'ecran de celebration
    val celebration: Cotisation? = null
)

/*
 * ViewModel du tableau de bord : tour en cours, cotisations,
 * actions (signaler, confirmer, cloturer) et historique.
 */
class DetailViewModel(private val repo: RondeRepository) : ViewModel() {

    private val _etat = MutableStateFlow(DetailEtat())
    val etat: StateFlow<DetailEtat> = _etat.asStateFlow()

    private var tontineId = 0

    fun charger(id: Int) {
        tontineId = id
        recharger()
    }

    /**
     * Recharge le tableau de bord ET l'historique.
     * Les deux appels reseau sont lances EN PARALLELE (async),
     * puis on attend les deux resultats (critere 4.3).
     */
    fun recharger() {
        viewModelScope.launch {
            _etat.update { it.copy(chargement = true, message = null) }
            val (resultatTableau, resultatHistorique) = coroutineScope {
                val tableau = async { repo.tableauDeBord(tontineId) }
                val historique = async { repo.historique(tontineId) }
                tableau.await() to historique.await()
            }
            _etat.update {
                it.copy(
                    chargement = false,
                    tableau = resultatTableau.getOrNull() ?: it.tableau,
                    historique = resultatHistorique.getOrNull() ?: it.historique,
                    message = resultatTableau.exceptionOrNull()?.versMessageUi()
                )
            }
        }
    }

    /** Execute une action sur l'API, puis recharge l'ecran si elle reussit. */
    private fun action(appel: suspend () -> Result<*>, apresSucces: () -> Unit = {}) {
        viewModelScope.launch {
            _etat.update { it.copy(actionEnCours = true, message = null) }
            val resultat = appel()
            _etat.update { it.copy(actionEnCours = false) }
            if (resultat.isSuccess) {
                apresSucces()
                recharger()
            } else {
                _etat.update { it.copy(message = resultat.exceptionOrNull().versMessageUi()) }
            }
        }
    }

    fun signaler(cotisationId: Int) = action({ repo.signaler(cotisationId) })

    fun confirmer(cotisationId: Int) {
        val cotisation = _etat.value.tableau?.cotisations?.firstOrNull { it.id == cotisationId }
        action({ repo.confirmer(cotisationId) }) {
            _etat.update { it.copy(confirmations = it.confirmations + 1, celebration = cotisation) }
        }
    }

    fun fermerCelebration() {
        _etat.update { it.copy(celebration = null) }
    }

    fun cloturer() = action({ repo.cloturerTour(tontineId) })
}