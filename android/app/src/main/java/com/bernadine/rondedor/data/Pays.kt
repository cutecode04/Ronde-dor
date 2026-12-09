package com.bernadine.rondedor.data

import java.util.Currency
import java.util.Locale

/** Continent d'un pays (titres de la liste "Choisir un pays"). */
enum class Continent { AFRIQUE, AMERIQUE, EUROPE, ASIE }

/** Un pays : code ISO, devise ISO, indicatif telephonique et continent. */
data class Pays(val code: String, val devise: String, val indicatif: String, val continent: Continent) {

    /** Nom du pays dans la langue de l'application (ex. "Congo-Brazzaville", "Canada"). */
    fun nom(): String = Locale("", code).getDisplayCountry(Locale.getDefault()).ifBlank { code }

    /** Nom de la devise dans la langue de l'application (ex. "franc CFA (BEAC)"). */
    fun nomDevise(): String = nomDevise(devise)
}

/** Nom traduit d'une devise a partir de son code ISO, ou le code s'il est inconnu. */
fun nomDevise(devise: String): String = try {
    Currency.getInstance(devise).getDisplayName(Locale.getDefault())
} catch (e: IllegalArgumentException) {
    devise
}

/*
 * Tous les pays connus (gardes pour l'affichage des anciens profils).
 * Les noms ne sont PAS ecrits ici : Android les traduit lui-meme
 * selon la langue choisie (critere 4.5, internationalisation).
 */
val TOUS_LES_PAYS = listOf(
    // Afrique
    Pays("BJ", "XOF", "+229", Continent.AFRIQUE), Pays("BF", "XOF", "+226", Continent.AFRIQUE),
    Pays("BI", "BIF", "+257", Continent.AFRIQUE), Pays("CM", "XAF", "+237", Continent.AFRIQUE),
    Pays("CV", "CVE", "+238", Continent.AFRIQUE), Pays("CF", "XAF", "+236", Continent.AFRIQUE),
    Pays("KM", "KMF", "+269", Continent.AFRIQUE), Pays("CG", "XAF", "+242", Continent.AFRIQUE),
    Pays("CD", "CDF", "+243", Continent.AFRIQUE), Pays("CI", "XOF", "+225", Continent.AFRIQUE),
    Pays("DJ", "DJF", "+253", Continent.AFRIQUE), Pays("GA", "XAF", "+241", Continent.AFRIQUE),
    Pays("GH", "GHS", "+233", Continent.AFRIQUE), Pays("GN", "GNF", "+224", Continent.AFRIQUE),
    Pays("GQ", "XAF", "+240", Continent.AFRIQUE), Pays("KE", "KES", "+254", Continent.AFRIQUE),
    Pays("MG", "MGA", "+261", Continent.AFRIQUE), Pays("ML", "XOF", "+223", Continent.AFRIQUE),
    Pays("MA", "MAD", "+212", Continent.AFRIQUE), Pays("MU", "MUR", "+230", Continent.AFRIQUE),
    Pays("NE", "XOF", "+227", Continent.AFRIQUE), Pays("NG", "NGN", "+234", Continent.AFRIQUE),
    Pays("RW", "RWF", "+250", Continent.AFRIQUE), Pays("SN", "XOF", "+221", Continent.AFRIQUE),
    Pays("TD", "XAF", "+235", Continent.AFRIQUE), Pays("TG", "XOF", "+228", Continent.AFRIQUE),
    Pays("TN", "TND", "+216", Continent.AFRIQUE), Pays("DZ", "DZD", "+213", Continent.AFRIQUE),
    // Amerique
    Pays("CA", "CAD", "+1", Continent.AMERIQUE), Pays("US", "USD", "+1", Continent.AMERIQUE),
    Pays("HT", "HTG", "+509", Continent.AMERIQUE), Pays("MX", "MXN", "+52", Continent.AMERIQUE),
    Pays("BR", "BRL", "+55", Continent.AMERIQUE),
    // Europe
    Pays("FR", "EUR", "+33", Continent.EUROPE), Pays("BE", "EUR", "+32", Continent.EUROPE),
    Pays("CH", "CHF", "+41", Continent.EUROPE), Pays("LU", "EUR", "+352", Continent.EUROPE),
    Pays("DE", "EUR", "+49", Continent.EUROPE), Pays("IT", "EUR", "+39", Continent.EUROPE),
    Pays("ES", "EUR", "+34", Continent.EUROPE), Pays("PT", "EUR", "+351", Continent.EUROPE),
    Pays("NL", "EUR", "+31", Continent.EUROPE), Pays("GB", "GBP", "+44", Continent.EUROPE),
    // Asie et Moyen-Orient
    Pays("AE", "AED", "+971", Continent.ASIE), Pays("IN", "INR", "+91", Continent.ASIE),
    Pays("CN", "CNY", "+86", Continent.ASIE), Pays("JP", "JPY", "+81", Continent.ASIE)
)

/*
 * Version 2 : Ronde d'Or est reservee au Congo-Brazzaville.
 * Un seul pays propose (choix du pays, devise FCFA, MTN MoMo / Airtel Money).
 */
const val PAYS_UNIQUE = "CG"

/** Version Congo : franc CFA (CEMAC) partout. */
const val DEVISE_UNIQUE = "XAF"
val LISTE_PAYS: List<Pays> = TOUS_LES_PAYS.filter { it.code == PAYS_UNIQUE }

/** Trouve un pays par son code, ou le Congo-Brazzaville par defaut. */
fun paysParCode(code: String?): Pays =
    TOUS_LES_PAYS.firstOrNull { it.code == code } ?: TOUS_LES_PAYS.first { it.code == PAYS_UNIQUE }
