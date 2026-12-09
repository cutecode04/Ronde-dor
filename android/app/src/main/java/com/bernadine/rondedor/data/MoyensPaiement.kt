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
 * Version Congo : seulement les deux portefeuilles mobiles du pays.
 * MTN MoMo (numeros 06) et Airtel Money (numeros 05 et 04).
 */
val MOYENS_PAIEMENT = listOf(
    MoyenPaiement("mtn_momo", "MTN MoMo", TypeIdentifiant.TELEPHONE, setOf("CG")),
    MoyenPaiement("airtel_money", "Airtel Money", TypeIdentifiant.TELEPHONE, setOf("CG"))
)

/** Moyens disponibles dans un pays. */
fun moyensDuPays(@Suppress("UNUSED_PARAMETER") codePays: String?): List<MoyenPaiement> =
    MOYENS_PAIEMENT   // Congo seulement : toujours MTN MoMo et Airtel Money

/** Trouve un moyen par son code, ou null. */
fun moyenParCode(code: String?): MoyenPaiement? = MOYENS_PAIEMENT.firstOrNull { it.code == code }
