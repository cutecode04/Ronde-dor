package com.bernadine.rondedor.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bernadine.rondedor.data.InfosPaiement
import com.bernadine.rondedor.data.Message
import com.bernadine.rondedor.data.RondeRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/* ================================================================
 * TCHAT : messages d'une tontine
 * ================================================================ */

data class TchatEtat(
    val chargement: Boolean = true,
    val nomTontine: String = "",
    val nombreMembres: Int = 0,
    val messages: List<Message> = emptyList(),
    val envoiEnCours: Boolean = false,
    val message: MessageUi? = null
)

/*
 * Le serveur Flask ne "pousse" pas les messages : l'application
 * lui demande les nouveaux messages toutes les 4 secondes
 * (coroutine en boucle, arretee automatiquement quand on quitte
 * l'ecran, car le ViewModel est alors detruit).
 */
class TchatViewModel(private val repo: RondeRepository) : ViewModel() {
    private val _etat = MutableStateFlow(TchatEtat())
    val etat: StateFlow<TchatEtat> = _etat.asStateFlow()

    private var tontineId = 0
    private var boucle: Job? = null

    fun demarrer(id: Int) {
        if (boucle != null && id == tontineId) return
        tontineId = id
        boucle?.cancel()
        boucle = viewModelScope.launch {
            repo.tableauDeBord(id).onSuccess { tableau ->
                _etat.update { it.copy(nomTontine = tableau.tontine.nom, nombreMembres = tableau.cotisations.map { c -> c.nom }.distinct().size) }
            }
            while (isActive) {
                chargerNouveaux()
                delay(4000)
            }
        }
    }

    /** Demande seulement les messages plus recents que le dernier recu. */
    private suspend fun chargerNouveaux() {
        val dernier = _etat.value.messages.lastOrNull()?.id ?: 0
        repo.messages(tontineId, dernier)
            .onSuccess { nouveaux ->
                _etat.update { etat ->
                    val ids = etat.messages.map { it.id }.toSet()
                    etat.copy(chargement = false, message = null, messages = etat.messages + nouveaux.filter { it.id !in ids })
                }
            }
            .onFailure { e -> _etat.update { it.copy(chargement = false, message = e.versMessageUi()) } }
    }

    fun envoyer(texte: String) {
        val propre = texte.trim()
        if (propre.isEmpty()) return
        viewModelScope.launch {
            _etat.update { it.copy(envoiEnCours = true, message = null) }
            repo.envoyerMessage(tontineId, propre)
                .onSuccess { envoye ->
                    _etat.update { etat ->
                        etat.copy(
                            envoiEnCours = false,
                            messages = if (etat.messages.any { it.id == envoye.id }) etat.messages else etat.messages + envoye
                        )
                    }
                }
                .onFailure { e -> _etat.update { it.copy(envoiEnCours = false, message = e.versMessageUi()) } }
        }
    }
}

/* ================================================================
 * PAIEMENT D'UNE COTISATION (Interac ou Mobile Money)
 * ================================================================ */

data class PaiementEtat(
    val ouvert: Boolean = false,
    val chargement: Boolean = false,
    val infos: InfosPaiement? = null,
    val envoiEnCours: Boolean = false,
    val message: MessageUi? = null,
    // Paiement MTN MoMo directement dans l'application
    val momoMode: String? = null,      // MTN : "sandbox" ou "simulation"
    val airtelMode: String? = null,    // Airtel : "simulation"
    val momoEtape: EtapeMomo = EtapeMomo.AUCUNE,
    val momoRaison: String? = null
)

/** Etapes du paiement MTN MoMo affichees dans la fenetre. */
enum class EtapeMomo { AUCUNE, ENVOI, ATTENTE, REUSSI, ECHEC, DELAI }

/*
 * L'argent ne passe pas par l'application : elle indique a qui
 * l'envoyer (Interac ou Mobile Money) avec une reference, puis
 * le membre declare "J'ai envoye le paiement" et l'organisatrice confirme.
 */
class PaiementViewModel(private val repo: RondeRepository) : ViewModel() {
    private val _etat = MutableStateFlow(PaiementEtat())
    val etat: StateFlow<PaiementEtat> = _etat.asStateFlow()

    // Action a faire apres le signalement (recharger l'ecran d'ou l'on vient)
    private var apresSignalement: () -> Unit = {}

    fun ouvrir(cotisationId: Int, apres: () -> Unit) {
        apresSignalement = apres
        _etat.value = PaiementEtat(ouvert = true, chargement = true)
        viewModelScope.launch {
            repo.infosPaiement(cotisationId)
                .onSuccess { infos -> _etat.update { it.copy(chargement = false, infos = infos) } }
                .onFailure { e -> _etat.update { it.copy(chargement = false, message = e.versMessageUi()) } }
        }
        // Mode MTN du serveur (sandbox ou simulation), affiche dans la fenetre
        viewModelScope.launch {
            repo.modeMomo().onSuccess { m -> _etat.update { it.copy(momoMode = m.mode, airtelMode = m.airtel) } }
        }
    }

    fun fermer() {
        suivi?.cancel()
        _etat.value = PaiementEtat()
    }

    private var suivi: Job? = null

    /**
     * Paiement Mobile Money (MTN MoMo ou Airtel Money) : le serveur envoie la demande, puis
     * l'application demande l'etat toutes les 3 secondes (2 minutes max).
     * SUCCESSFUL => la cotisation est deja confirmee par le serveur.
     */
    fun payerMomo(numero: String, operateur: String) {
        val infos = _etat.value.infos ?: return
        suivi?.cancel()
        suivi = viewModelScope.launch {
            _etat.update { it.copy(momoEtape = EtapeMomo.ENVOI, momoRaison = null, message = null) }
            val demande = repo.payerMomo(infos.cotisationId, numero, operateur).getOrElse { e ->
                _etat.update { it.copy(momoEtape = EtapeMomo.AUCUNE, message = e.versMessageUi()) }
                return@launch
            }
            _etat.update { it.copy(momoEtape = EtapeMomo.ATTENTE) }
            repeat(40) {
                delay(3000)
                val r = repo.statutMomo(demande.reference).getOrNull() ?: return@repeat
                when (r.statut) {
                    "SUCCESSFUL" -> {
                        _etat.update { it.copy(momoEtape = EtapeMomo.REUSSI) }
                        apresSignalement()   // l'ecran d'origine se met a jour
                        return@launch
                    }
                    "FAILED" -> {
                        _etat.update { it.copy(momoEtape = EtapeMomo.ECHEC, momoRaison = r.raison) }
                        return@launch
                    }
                }
            }
            _etat.update { it.copy(momoEtape = EtapeMomo.DELAI) }
        }
    }

    /** "J'ai envoye le paiement" : la cotisation passe a "signalee". */
    fun confirmerEnvoi() {
        val infos = _etat.value.infos ?: return
        viewModelScope.launch {
            _etat.update { it.copy(envoiEnCours = true, message = null) }
            // Le mode utilise (ex. interac, wave) apparait ensuite sur le recu
            repo.signaler(infos.cotisationId, infos.moyenPaiement ?: "virement")
                .onSuccess {
                    fermer()
                    apresSignalement()
                }
                .onFailure { e -> _etat.update { it.copy(envoiEnCours = false, message = e.versMessageUi()) } }
        }
    }
}
