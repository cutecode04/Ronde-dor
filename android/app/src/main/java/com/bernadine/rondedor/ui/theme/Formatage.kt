package com.bernadine.rondedor.ui

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.bernadine.rondedor.R
import com.bernadine.rondedor.data.ErreurReseau
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * Formate un montant en cents selon la devise de la tontine
 * et la langue du telephone (ex. 50,00 $ CA ou CA$50.00).
 */
fun formaterMontant(cents: Long, devise: String): String {
    val format = NumberFormat.getCurrencyInstance(Locale.getDefault())
    try {
        format.currency = Currency.getInstance(devise)
    } catch (e: IllegalArgumentException) {
        // Code de devise inconnu : on garde la devise par defaut
    }
    return format.format(cents / 100.0)
}

/** Message a afficher : ressource traduite (ex. erreur reseau) ou texte de l'API. */
data class MessageUi(@StringRes val res: Int? = null, val texte: String? = null)

/** Transforme une erreur en message affichable. */
fun Throwable?.versMessageUi(): MessageUi =
    if (this is ErreurReseau) MessageUi(res = R.string.erreur_reseau)
    else MessageUi(texte = this?.message)

/** Affiche un message d'erreur, s'il y en a un. */
@Composable
fun AfficherMessage(message: MessageUi?) {
    val texte = message?.res?.let { stringResource(it) } ?: message?.texte
    if (texte != null) {
        Text(texte, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    }
}