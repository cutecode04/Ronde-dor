package com.bernadine.rondedor.data

/** Ce que le beneficiaire doit donner pour recevoir l'argent. */
enum class TypeIdentifiant { COURRIEL, TELEPHONE, TEXTE }

/**
 * Un moyen de paiement et les pays ou il est utilise.
 * code : enregistre dans la base (ex. "orange_money").
 */
data class MoyenPaiement(
    val code: String,
    val nom: String,
    val type: TypeIdentifiant,
    val pays: Set<String>      // codes ISO des pays ; vide = partout
)

/*
 * Moyens de paiement proposes selon le pays.
 * Ronde d'Or ne fait PAS le transfert : elle indique au membre a qui
 * et comment envoyer l'argent, dans l'application de son choix.
 * Pour ajouter un pays ou un service, il suffit de modifier cette liste.
 */
val MOYENS_PAIEMENT = listOf(
    // Amerique du Nord
    MoyenPaiement("interac", "Virement Interac", TypeIdentifiant.COURRIEL, setOf("CA")),
    MoyenPaiement("zelle", "Zelle", TypeIdentifiant.COURRIEL, setOf("US")),

    // Afrique : portefeuilles mobiles, differents selon le pays
    MoyenPaiement("mtn_momo", "MTN MoMo", TypeIdentifiant.TELEPHONE,
        setOf("CG", "CM", "CI", "BJ", "GN", "RW", "GH", "NG")),
    MoyenPaiement("airtel_money", "Airtel Money", TypeIdentifiant.TELEPHONE,
        setOf("CG", "CD", "TD", "GA", "NE", "RW", "KE", "MG")),
    MoyenPaiement("orange_money", "Orange Money", TypeIdentifiant.TELEPHONE,
        setOf("SN", "CI", "ML", "BF", "CM", "GN", "CD", "CF", "MG")),
    MoyenPaiement("wave", "Wave", TypeIdentifiant.TELEPHONE, setOf("SN", "CI", "ML", "BF")),
    MoyenPaiement("moov_money", "Moov Money", TypeIdentifiant.TELEPHONE,
        setOf("BJ", "TG", "CI", "BF", "NE", "ML", "GA", "TD")),
    MoyenPaiement("mpesa", "M-Pesa", TypeIdentifiant.TELEPHONE, setOf("KE", "CD")),

    // Europe
    MoyenPaiement("wero", "Wero", TypeIdentifiant.TELEPHONE, setOf("FR", "BE", "DE", "LU", "NL")),
    MoyenPaiement("lydia", "Lydia / Sumeria", TypeIdentifiant.TELEPHONE, setOf("FR")),
    MoyenPaiement("twint", "TWINT", TypeIdentifiant.TELEPHONE, setOf("CH")),
    MoyenPaiement("bizum", "Bizum", TypeIdentifiant.TELEPHONE, setOf("ES")),
    MoyenPaiement("mbway", "MB WAY", TypeIdentifiant.TELEPHONE, setOf("PT")),

    // Ailleurs
    MoyenPaiement("pix", "Pix", TypeIdentifiant.TEXTE, setOf("BR")),
    MoyenPaiement("upi", "UPI", TypeIdentifiant.TEXTE, setOf("IN")),

    // Partout : virement bancaire (coordonnees echangees dans le tchat)
    MoyenPaiement("virement", "Virement bancaire", TypeIdentifiant.TEXTE, emptySet())
)

/** Moyens disponibles dans un pays (le virement bancaire en dernier). */
fun moyensDuPays(codePays: String?): List<MoyenPaiement> =
    MOYENS_PAIEMENT.filter { it.pays.isEmpty() || codePays in it.pays }

/** Trouve un moyen par son code, ou null. */
fun moyenParCode(code: String?): MoyenPaiement? = MOYENS_PAIEMENT.firstOrNull { it.code == code }
