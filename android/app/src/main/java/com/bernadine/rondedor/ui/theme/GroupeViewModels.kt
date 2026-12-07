package com.bernadine.rondedor.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bernadine.rondedor.data.CodeInvitation
import com.bernadine.rondedor.data.MembreInfo
import com.bernadine.rondedor.data.NotificationRonde
import com.bernadine.rondedor.data.OrdreTirage
import com.bernadine.rondedor.data.Recu
import com.bernadine.rondedor.data.RondeRepository
import com.bernadine.rondedor.data.TableauDeBord
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/* ================================================================
 * ViewModel des ecrans du groupe : Recu, Membres, Inviter,
 * Tirage au sort, Notifications, et "Rejoindre avec un code".
 * ================================================================ */

/** Etat de l'ecran Recu de paiement. */
data class RecuEtat(val chargement: Boolean = false, val recu: Recu? = null, val message: MessageUi? = null)

class RecuViewModel(private val repo: RondeRepository) : ViewModel() {
    private val _etat = MutableStateFlow(RecuEtat())
    val etat: StateFlow<RecuEtat> = _etat.asStateFlow()

    fun charger(cotisationId: Int) {
        viewModelScope.launch {
            _etat.update { it.copy(chargement = true, message = null) }
            repo.recu(cotisationId)
                .onSuccess { r -> _etat.update { it.copy(chargement = false, recu = r) } }
                .onFailure { e -> _etat.update { it.copy(chargement = false, message = e.versMessageUi()) } }
        }
    }
}

/**
 * Etat des ecrans Membres, Inviter et Tirage : ils portent sur
 * une meme tontine, donc un seul ViewModel les sert.
 */
data class GroupeEtat(
    val chargement: Boolean = false,
    val tableau: TableauDeBord? = null,
    val membres: List<MembreInfo> = emptyList(),
    val invitation: CodeInvitation? = null,
    val ordre: List<OrdreTirage> = emptyList(),
    val tirageEnCours: Boolean = false,
    val message: MessageUi? = null
)

class GroupeViewModel(private val repo: RondeRepository) : ViewModel() {
    private val _etat = MutableStateFlow(GroupeEtat())
    val etat: StateFlow<GroupeEtat> = _etat.asStateFlow()

    /** Tontine et membres EN PARALLELE (async / await). */
    fun charger(tontineId: Int) {
        viewModelScope.launch {
            _etat.update { it.copy(chargement = true, message = null) }
            val (tableau, membres) = coroutineScope {
                val a = async { repo.tableauDeBord(tontineId) }
                val b = async { repo.membres(tontineId) }
                a.await() to b.await()
            }
            _etat.update {
                it.copy(
                    chargement = false,
                    tableau = tableau.getOrNull() ?: it.tableau,
                    membres = membres.getOrNull() ?: it.membres,
                    message = (tableau.exceptionOrNull() ?: membres.exceptionOrNull())?.versMessageUi()
                )
            }
        }
    }

    /** Code d'invitation de 7 jours (affiche en QR code). */
    fun creerCode(tontineId: Int) {
        viewModelScope.launch {
            repo.codeInvitation(tontineId)
                .onSuccess { code -> _etat.update { it.copy(invitation = code) } }
                .onFailure { e -> _etat.update { it.copy(message = e.versMessageUi()) } }
        }
    }

    /** Tirage au sort de l'ordre des beneficiaires. */
    fun tirer(tontineId: Int) {
        viewModelScope.launch {
            _etat.update { it.copy(tirageEnCours = true, message = null) }
            repo.tirage(tontineId)
                .onSuccess { ordre -> _etat.update { it.copy(tirageEnCours = false, ordre = ordre) } }
                .onFailure { e -> _etat.update { it.copy(tirageEnCours = false, message = e.versMessageUi()) } }
        }
    }
}

/** Etat des notifications (cloche de l'accueil et ecran Notifications). */
data class NotificationsEtat(
    val chargement: Boolean = false,
    val notifications: List<NotificationRonde> = emptyList(),
    val message: MessageUi? = null
) {
    val nonLues: Int get() = notifications.count { !it.lue }
}

class NotificationsViewModel(private val repo: RondeRepository) : ViewModel() {
    private val _etat = MutableStateFlow(NotificationsEtat())
    val etat: StateFlow<NotificationsEtat> = _etat.asStateFlow()

    fun charger() {
        viewModelScope.launch {
            _etat.update { it.copy(chargement = true, message = null) }
            repo.notifications()
                .onSuccess { liste -> _etat.update { it.copy(chargement = false, notifications = liste) } }
                .onFailure { e -> _etat.update { it.copy(chargement = false, message = e.versMessageUi()) } }
        }
    }

    /** "Tout marquer comme lu" (les cotisations a payer restent affichees). */
    fun toutLire() {
        viewModelScope.launch {
            repo.notificationsLues().onSuccess {
                _etat.update { e -> e.copy(notifications = e.notifications.map { n -> if (n.id > 0) n.copy(lue = true) else n }) }
            }
        }
    }
}

/** Etat de la fenetre "Rejoindre avec un code". */
data class RejoindreEtat(
    val ouvert: Boolean = false,
    val enCours: Boolean = false,
    val tontineRejointe: Int? = null,
    val message: MessageUi? = null
)

class RejoindreViewModel(private val repo: RondeRepository) : ViewModel() {
    private val _etat = MutableStateFlow(RejoindreEtat())
    val etat: StateFlow<RejoindreEtat> = _etat.asStateFlow()

    fun ouvrir() { _etat.value = RejoindreEtat(ouvert = true) }
    fun fermer() { _etat.value = RejoindreEtat() }

    fun rejoindre(code: String) {
        val propre = code.trim().uppercase()
        if (propre.isEmpty()) return
        viewModelScope.launch {
            _etat.update { it.copy(enCours = true, message = null) }
            repo.rejoindre(propre)
                .onSuccess { r -> _etat.value = RejoindreEtat(tontineRejointe = r.tontineId) }
                .onFailure { e -> _etat.update { it.copy(enCours = false, message = e.versMessageUi()) } }
        }
    }

    /** Apres la navigation vers la tontine rejointe. */
    fun termine() { _etat.value = RejoindreEtat() }
}
