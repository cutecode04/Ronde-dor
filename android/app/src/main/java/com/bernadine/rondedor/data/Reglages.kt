package com.bernadine.rondedor.data

import android.content.Context
import android.content.res.Configuration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Reglages de l'application, choisis dans Parametres et Apparence.
 * langue : "fr" ou "en"
 * palette : "rose" (Rose poudre), "bleu" (Bleu nuit et or), "emeraude", "lilas"
 * mode : "clair", "auto" (comme le telephone) ou "sombre"
 */
data class Reglages(
    val langue: String = "fr",
    val palette: String = "rose",
    val mode: String = "clair",
    val rappels: Boolean = true,
    val messages: Boolean = true,
    val nouveautes: Boolean = false,
    val verrouEmpreinte: Boolean = false
)

/*
 * Memorise les reglages sur l'appareil.
 * On utilise SharedPreferences (et non DataStore) parce que la langue
 * doit etre lue TOUT DE SUITE, avant l'affichage de l'activite
 * (attachBaseContext), et SharedPreferences permet une lecture immediate.
 * L'interface observe "reglages" (StateFlow) : un changement de theme
 * s'applique sans redemarrer l'application.
 */
class ReglagesStore(context: Context) {

    private val preferences = context.getSharedPreferences(FICHIER, Context.MODE_PRIVATE)

    private val _reglages = MutableStateFlow(lire())
    val reglages: StateFlow<Reglages> = _reglages.asStateFlow()

    private fun lire() = Reglages(
        langue = preferences.getString(CLE_LANGUE, null) ?: langueParDefaut(),
        palette = preferences.getString(CLE_PALETTE, "rose") ?: "rose",
        mode = preferences.getString(CLE_MODE, "clair") ?: "clair",
        rappels = preferences.getBoolean(CLE_RAPPELS, true),
        messages = preferences.getBoolean(CLE_MESSAGES, true),
        nouveautes = preferences.getBoolean(CLE_NOUVEAUTES, false),
        verrouEmpreinte = preferences.getBoolean(CLE_VERROU, false)
    )

    fun changerLangue(langue: String) = enregistrer { putString(CLE_LANGUE, langue) }
    fun changerPalette(palette: String) = enregistrer { putString(CLE_PALETTE, palette) }
    fun changerMode(mode: String) = enregistrer { putString(CLE_MODE, mode) }
    fun changerMessages(actifs: Boolean) = enregistrer { putBoolean(CLE_MESSAGES, actifs) }
    fun changerNouveautes(actives: Boolean) = enregistrer { putBoolean(CLE_NOUVEAUTES, actives) }
    fun changerRappels(actifs: Boolean) = enregistrer { putBoolean(CLE_RAPPELS, actifs) }
    fun changerVerrou(actif: Boolean) = enregistrer { putBoolean(CLE_VERROU, actif) }

    private fun enregistrer(modification: android.content.SharedPreferences.Editor.() -> Unit) {
        preferences.edit().apply(modification).apply()
        _reglages.value = lire()
    }

    companion object {
        private const val FICHIER = "reglages"
        private const val CLE_LANGUE = "langue"
        private const val CLE_PALETTE = "palette"
        private const val CLE_MODE = "mode"
        private const val CLE_MESSAGES = "messages"
        private const val CLE_NOUVEAUTES = "nouveautes"
        private const val CLE_RAPPELS = "rappels"
        private const val CLE_VERROU = "verrou_empreinte"

        /**
         * Premiere ouverture : francais, la langue principale de l'application.
         * L'anglais se choisit ensuite dans Parametres.
         */
        private fun langueParDefaut(): String = "fr"

        /**
         * Renvoie un contexte dont les ressources sont dans la langue choisie
         * (strings.xml ou values-en/strings.xml). Appele dans attachBaseContext.
         */
        fun appliquerLangue(base: Context): Context {
            val langue = base.getSharedPreferences(FICHIER, Context.MODE_PRIVATE)
                .getString(CLE_LANGUE, null) ?: langueParDefaut()
            val locale = Locale(langue, Locale.getDefault().country)
            Locale.setDefault(locale)   // aussi pour NumberFormat et les dates
            val configuration = Configuration(base.resources.configuration)
            configuration.setLocale(locale)
            return base.createConfigurationContext(configuration)
        }
    }
}
