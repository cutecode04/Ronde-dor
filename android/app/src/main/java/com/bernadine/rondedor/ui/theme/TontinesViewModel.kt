package com.bernadine.rondedor.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bernadine.rondedor.data.RondeRepository
import com.bernadine.rondedor.data.TontineResume
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Etat de l'ecran "Mes tontines". */
data class TontinesEtat(
    val chargement: Boolean = false,
    val tontines: List<TontineResume> = emptyList(),
    val message: MessageUi? = null
)

/* ViewModel de la liste des tontines (MVVM). */
class TontinesViewModel(private val repo: RondeRepository) : ViewModel() {

    private val _etat = MutableStateFlow(TontinesEtat())
    val etat: StateFlow<TontinesEtat> = _etat.asStateFlow()

    /** Charge (ou recharge) la liste depuis l'API, hors du fil principal. */
    fun charger() {
        viewModelScope.launch {
            _etat.update { it.copy(chargement = true, message = null) }
            repo.mesTontines()
                .onSuccess { liste -> _etat.update { it.copy(chargement = false, tontines = liste) } }
                .onFailure { e -> _etat.update { it.copy(chargement = false, message = e.versMessageUi()) } }
        }
    }
}