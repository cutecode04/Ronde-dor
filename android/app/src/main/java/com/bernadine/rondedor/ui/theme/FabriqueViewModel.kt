package com.bernadine.rondedor.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.bernadine.rondedor.data.PhotoProfil
import com.bernadine.rondedor.data.RondeRepository

/*
 * Fabrique de ViewModel (patron Factory).
 * Android cree les ViewModel lui-meme : la fabrique lui explique
 * comment leur fournir le Repository dont ils ont besoin.
 */
class FabriqueViewModel(
    private val repo: RondeRepository,
    private val photoProfil: PhotoProfil
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(AuthViewModel::class.java) -> AuthViewModel(repo) as T
        modelClass.isAssignableFrom(TontinesViewModel::class.java) -> TontinesViewModel(repo) as T
        modelClass.isAssignableFrom(DetailViewModel::class.java) -> DetailViewModel(repo) as T
        modelClass.isAssignableFrom(CreationViewModel::class.java) -> CreationViewModel(repo) as T
        modelClass.isAssignableFrom(SuiviTontineViewModel::class.java) -> SuiviTontineViewModel(repo) as T
        modelClass.isAssignableFrom(RecuViewModel::class.java) -> RecuViewModel(repo) as T
        modelClass.isAssignableFrom(GroupeViewModel::class.java) -> GroupeViewModel(repo) as T
        modelClass.isAssignableFrom(NotificationsViewModel::class.java) -> NotificationsViewModel(repo) as T
        modelClass.isAssignableFrom(RejoindreViewModel::class.java) -> RejoindreViewModel(repo) as T
        modelClass.isAssignableFrom(HistoriqueViewModel::class.java) -> HistoriqueViewModel(repo) as T
        modelClass.isAssignableFrom(CompteViewModel::class.java) -> CompteViewModel(repo, photoProfil) as T
        modelClass.isAssignableFrom(TchatViewModel::class.java) -> TchatViewModel(repo) as T
        modelClass.isAssignableFrom(PaiementViewModel::class.java) -> PaiementViewModel(repo) as T
        else -> throw IllegalArgumentException("ViewModel inconnu : ${modelClass.name}")
    }
}