package com.bernadine.rondedor.data

import com.google.gson.annotations.SerializedName

/*
 * Modeles de donnees echanges avec l'API Flask.
 * @SerializedName fait le lien entre les noms Python (snake_case)
 * et les noms Kotlin (camelCase).
 * Les montants sont en cents (Long) : pas d'erreur d'arrondi.
 */

// ---------- Authentification ----------
data class InscriptionRequete(
    val nom: String,
    val courriel: String,
    @SerializedName("mot_de_passe") val motDePasse: String
)

data class ConnexionRequete(
    val courriel: String,
    @SerializedName("mot_de_passe") val motDePasse: String
)

data class ConnexionReponse(
    val jeton: String,
    val id: Int,
    val nom: String,
    val photo: String?
)

data class Utilisateur(
    val id: Int,
    val nom: String,
    val courriel: String,
    val photo: String?
)

// ---------- Tontines ----------
data class TontineResume(
    val id: Int,
    val nom: String,
    @SerializedName("montant_cents") val montantCents: Long,
    val devise: String,
    @SerializedName("frequence_valeur") val frequenceValeur: Int,
    @SerializedName("frequence_unite") val frequenceUnite: String,
    @SerializedName("date_debut") val dateDebut: String,
    val role: String,
    @SerializedName("nombre_tours") val nombreTours: Int,
    @SerializedName("tours_clotures") val toursClotures: Int,
    @SerializedName("tour_en_cours") val tourEnCours: Int?,
    @SerializedName("pot_cents") val potCents: Long
)

data class MembreRequete(
    @SerializedName("utilisateur_id") val utilisateurId: Int,
    val mains: Int
)

data class NouvelleTontineRequete(
    val nom: String,
    @SerializedName("montant_cents") val montantCents: Long,
    val devise: String,
    @SerializedName("frequence_valeur") val frequenceValeur: Int,
    @SerializedName("frequence_unite") val frequenceUnite: String,
    @SerializedName("date_debut") val dateDebut: String,
    @SerializedName("mode_ordre") val modeOrdre: String,
    @SerializedName("mains_max") val mainsMax: Int,
    val membres: List<MembreRequete>
)

data class CreationReponse(
    val id: Int,
    @SerializedName("nombre_tours") val nombreTours: Int,
    @SerializedName("pot_cents") val potCents: Long
)

// ---------- Tableau de bord ----------
data class TontineDetail(
    val id: Int,
    val nom: String,
    @SerializedName("montant_cents") val montantCents: Long,
    val devise: String,
    @SerializedName("frequence_valeur") val frequenceValeur: Int,
    @SerializedName("frequence_unite") val frequenceUnite: String,
    @SerializedName("date_debut") val dateDebut: String,
    @SerializedName("mode_ordre") val modeOrdre: String
)

data class TourEnCours(
    val id: Int,
    val numero: Int,
    @SerializedName("date_limite") val dateLimite: String,
    @SerializedName("beneficiaire_id") val beneficiaireId: Int,
    @SerializedName("beneficiaire_nom") val beneficiaireNom: String,
    @SerializedName("beneficiaire_main") val beneficiaireMain: Int
)

data class Cotisation(
    val id: Int,
    val statut: String,          // en_attente, signalee, confirmee, en_retard
    @SerializedName("montant_cents") val montantCents: Long,
    @SerializedName("main_numero") val mainNumero: Int,
    @SerializedName("utilisateur_id") val utilisateurId: Int,
    val nom: String,
    @SerializedName("est_a_moi") val estAMoi: Boolean,
    @SerializedName("date_signalement") val dateSignalement: String?,
    @SerializedName("date_confirmation") val dateConfirmation: String?
)

data class TableauDeBord(
    val tontine: TontineDetail,
    @SerializedName("mon_role") val monRole: String,
    @SerializedName("nombre_tours") val nombreTours: Int,
    @SerializedName("pot_cents") val potCents: Long,
    @SerializedName("tour_en_cours") val tourEnCours: TourEnCours?,  // null = tontine terminee
    val cotisations: List<Cotisation>,
    @SerializedName("total_confirme_cents") val totalConfirmeCents: Long
)

// ---------- Actions et historique ----------
data class StatutReponse(val id: Int, val statut: String)

data class ClotureReponse(
    @SerializedName("tour_cloture") val tourCloture: Int,
    @SerializedName("tour_suivant") val tourSuivant: Int?,
    @SerializedName("tontine_terminee") val tontineTerminee: Boolean
)

data class TourHistorique(
    val numero: Int,
    @SerializedName("date_limite") val dateLimite: String,
    @SerializedName("date_cloture") val dateCloture: String?,
    @SerializedName("beneficiaire_nom") val beneficiaireNom: String,
    @SerializedName("beneficiaire_main") val beneficiaireMain: Int,
    @SerializedName("pot_verse_cents") val potVerseCents: Long?
)

/** Corps des reponses d'erreur de l'API : {"erreur": "..."} */
data class ErreurApi(val erreur: String?)