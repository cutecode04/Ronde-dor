package com.bernadine.rondedor.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bernadine.rondedor.data.MembreInfo
import com.bernadine.rondedor.data.PaiementTontine
import com.bernadine.rondedor.R
import com.bernadine.rondedor.data.Pays
import com.bernadine.rondedor.data.PhotoProfil
import com.bernadine.rondedor.data.ProfilRequete
import com.bernadine.rondedor.data.RondeRepository
import com.bernadine.rondedor.data.TableauDeBord
import com.bernadine.rondedor.data.TontineResume
import com.bernadine.rondedor.data.TourInfo
import com.bernadine.rondedor.data.Utilisateur
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/* ================================================================
 * ViewModel des ecrans de suivi et du compte (architecture MVVM).
 * Chaque appel reseau s'execute dans viewModelScope (coroutines).
 * ================================================================ */

/**
 * Etat des onglets Calendrier et Paiements (maquette) :
 * une tontine choisie, ses tours, ses paiements et ses membres.
 */
data class SuiviEtat(
    val chargement: Boolean = false,
    val tontines: List<TontineResume> = emptyList(),
    val tontineId: Int? = null,
    val tours: List<TourInfo> = emptyList(),
    val paiements: List<PaiementTontine> = emptyList(),
    val membres: List<MembreInfo> = emptyList(),
    val message: MessageUi? = null
) {
    val tontine: TontineResume? get() = tontines.firstOrNull { it.id == tontineId }
}

/** ViewModel partage par les onglets Calendrier et Paiements. */
class SuiviTontineViewModel(private val repo: RondeRepository) : ViewModel() {
    private val _etat = MutableStateFlow(SuiviEtat())
    val etat: StateFlow<SuiviEtat> = _etat.asStateFlow()

    /** Charge mes tontines, puis la tontine choisie (la premiere en cours par defaut). */
    fun charger() {
        viewModelScope.launch {
            _etat.update { it.copy(chargement = true, message = null) }
            repo.mesTontines()
                .onSuccess { liste ->
                    val choix = _etat.value.tontineId?.takeIf { id -> liste.any { it.id == id } }
                        ?: liste.firstOrNull { it.tourEnCours != null }?.id
                        ?: liste.firstOrNull()?.id
                    _etat.update { it.copy(tontines = liste, tontineId = choix) }
                    if (choix != null) chargerTontine(choix) else _etat.update { it.copy(chargement = false) }
                }
                .onFailure { e -> _etat.update { it.copy(chargement = false, message = e.versMessageUi()) } }
        }
    }

    fun choisir(id: Int) {
        _etat.update { it.copy(tontineId = id, tours = emptyList(), paiements = emptyList(), membres = emptyList()) }
        viewModelScope.launch { chargerTontine(id) }
    }

    /** Tours, paiements et membres EN PARALLELE (async / await). */
    private suspend fun chargerTontine(id: Int) {
        _etat.update { it.copy(chargement = true, message = null) }
        val (tours, paiements, membres) = coroutineScope {
            val a = async { repo.tours(id) }
            val b = async { repo.paiementsTontine(id) }
            val c = async { repo.membres(id) }
            Triple(a.await(), b.await(), c.await())
        }
        _etat.update {
            it.copy(
                chargement = false,
                tours = tours.getOrNull() ?: emptyList(),
                paiements = paiements.getOrNull() ?: emptyList(),
                membres = membres.getOrNull() ?: emptyList(),
                message = (tours.exceptionOrNull() ?: paiements.exceptionOrNull() ?: membres.exceptionOrNull())?.versMessageUi()
            )
        }
    }
}

/** Etat de l'ecran Historique (frise de tous les tours). */
data class HistoriqueEtat(
    val chargement: Boolean = false,
    val tableau: TableauDeBord? = null,
    val tours: List<TourInfo> = emptyList(),
    val message: MessageUi? = null
)

class HistoriqueViewModel(private val repo: RondeRepository) : ViewModel() {
    private val _etat = MutableStateFlow(HistoriqueEtat())
    val etat: StateFlow<HistoriqueEtat> = _etat.asStateFlow()

    /** Charge la tontine et ses tours EN PARALLELE (async / await). */
    fun charger(tontineId: Int) {
        viewModelScope.launch {
            _etat.update { it.copy(chargement = true, message = null) }
            val (tableau, tours) = coroutineScope {
                val a = async { repo.tableauDeBord(tontineId) }
                val b = async { repo.tours(tontineId) }
                a.await() to b.await()
            }
            _etat.update {
                it.copy(
                    chargement = false,
                    tableau = tableau.getOrNull() ?: it.tableau,
                    tours = tours.getOrNull() ?: it.tours,
                    message = (tours.exceptionOrNull() ?: tableau.exceptionOrNull())?.versMessageUi()
                )
            }
        }
    }
}

/** Etat du compte : profil, photo, pays et devise par defaut. */
data class CompteEtat(
    val chargement: Boolean = false,
    val profil: Utilisateur? = null,
    val photo: Bitmap? = null,
    val message: MessageUi? = null
)

/*
 * ViewModel du compte, partage par les ecrans Accueil, Profil,
 * Parametres et Nouvelle tontine (devise par defaut).
 */
class CompteViewModel(
    private val repo: RondeRepository,
    private val photoProfil: PhotoProfil
) : ViewModel() {
    private val _etat = MutableStateFlow(CompteEtat())
    val etat: StateFlow<CompteEtat> = _etat.asStateFlow()

    fun charger() {
        viewModelScope.launch {
            val monId = repo.monId()
            // Nouveau telephone : on recupere la photo enregistree sur le serveur
            val enregistree = photoProfil.lire()
            val octetsServeur = if (enregistree == null && monId != null) repo.photo(monId) else null
            val photo = enregistree ?: octetsServeur?.let { photoProfil.enregistrerOctets(it) }
            if (monId != null && photo != null) PhotosMembres.mettre(monId, photo)
            // Photo choisie avant la mise a jour : le serveur ne l'a pas encore, on l'envoie
            if (enregistree != null && monId != null && repo.photo(monId) == null) {
                photoProfil.versionReduite()?.let { repo.envoyerPhoto(it) }
            }
            _etat.update { it.copy(chargement = true, message = null, photo = photo) }
            repo.monProfil()
                .onSuccess { profil -> _etat.update { it.copy(chargement = false, profil = profil) } }
                .onFailure { e -> _etat.update { it.copy(chargement = false, message = e.versMessageUi()) } }
        }
    }

    /** Nouveau pays : la devise par defaut suit le pays choisi. */
    fun changerPays(pays: Pays) {
        viewModelScope.launch {
            repo.modifierProfil(pays = pays.code, devise = pays.devise)
                .onSuccess { charger() }
                .onFailure { e -> _etat.update { it.copy(message = e.versMessageUi()) } }
        }
    }

    /** Moyen pour RECEVOIR le pot (ex. "wave") et identifiant (courriel ou numero). */
    fun changerReception(moyen: String, identifiant: String) {
        viewModelScope.launch {
            repo.modifierProfil(ProfilRequete(moyenPaiement = moyen, identifiantPaiement = identifiant.trim()))
                .onSuccess { charger() }
                .onFailure { e -> _etat.update { it.copy(message = e.versMessageUi()) } }
        }
    }

    /** Changer le mot de passe (Parametres > Securite). */
    fun changerMotDePasse(ancien: String, nouveau: String) {
        viewModelScope.launch {
            repo.changerMotDePasse(ancien, nouveau)
                .onSuccess { _etat.update { it.copy(message = MessageUi(res = R.string.mot_de_passe_change)) } }
                .onFailure { e -> _etat.update { it.copy(message = e.versMessageUi()) } }
        }
    }

    fun changerNom(nom: String) {
        if (nom.isBlank()) return
        viewModelScope.launch {
            repo.modifierProfil(nom = nom.trim())
                .onSuccess { charger() }
                .onFailure { e -> _etat.update { it.copy(message = e.versMessageUi()) } }
        }
    }

    /** Photo choisie dans le selecteur de photos. */
    fun changerPhoto(uri: Uri) {
        viewModelScope.launch {
            val image = photoProfil.enregistrer(uri) ?: return@launch
            _etat.update { it.copy(photo = image) }
            // Visible tout de suite dans le tchat, la ronde, les membres...
            repo.monId()?.let { PhotosMembres.mettre(it, image) }
            // ... et envoyee au serveur pour que les autres membres la voient
            photoProfil.versionReduite()?.let { jpeg ->
                repo.envoyerPhoto(jpeg).onFailure { e -> _etat.update { it.copy(message = e.versMessageUi()) } }
            }
        }
    }

    /** A la deconnexion : on oublie le profil et la photo de cette personne. */
    fun oublier() {
        viewModelScope.launch {
            photoProfil.supprimer()
            PhotosMembres.vider()
            _etat.value = CompteEtat()
        }
    }
}
