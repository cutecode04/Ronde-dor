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
    @SerializedName("mot_de_passe") val motDePasse: String,
    val pays: String,            // code ISO a 2 lettres (ex. CA, CG)
    val devise: String           // code ISO a 3 lettres (ex. CAD, XAF)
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
    val photo: String?,
    val pays: String? = null,
    val devise: String? = null,
    @SerializedName("tontines_organisees") val tontinesOrganisees: Int? = null,
    @SerializedName("cotisations_confirmees") val cotisationsConfirmees: Int? = null,
    val invite: Boolean? = null,     // true = invite, pas encore de compte actif
    // Pour recevoir le pot : moyen choisi selon le pays (ex. orange_money)
    // et identifiant (courriel ou numero de telephone)
    @SerializedName("moyen_paiement") val moyenPaiement: String? = null,
    @SerializedName("identifiant_paiement") val identifiantPaiement: String? = null
)

/** Invitation d'un membre par son courriel (meme sans compte). */
data class InvitationRequete(val courriel: String)

/** Modification du profil : seuls les champs non nuls sont changes. */
data class ProfilRequete(
    val nom: String? = null,
    val pays: String? = null,
    val devise: String? = null,
    @SerializedName("moyen_paiement") val moyenPaiement: String? = null,
    @SerializedName("identifiant_paiement") val identifiantPaiement: String? = null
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
    @SerializedName("pot_cents") val potCents: Long,
    // Pour la grande carte de l'accueil
    @SerializedName("beneficiaire_nom") val beneficiaireNom: String? = null,
    @SerializedName("date_limite") val dateLimite: String? = null,
    @SerializedName("membres_noms") val membresNoms: List<String>? = null,
    // Meme ordre que membres_noms : sert a afficher la photo de chacun
    @SerializedName("membres_ids") val membresIds: List<Int>? = null,
    // Equivalents indicatifs dans MA devise (null si c'est deja ma devise)
    @SerializedName("devise_utilisateur") val deviseUtilisateur: String? = null,
    @SerializedName("montant_converti_cents") val montantConvertiCents: Long? = null,
    @SerializedName("pot_converti_cents") val potConvertiCents: Long? = null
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
    @SerializedName("date_confirmation") val dateConfirmation: String?,
    @SerializedName("mode_paiement") val modePaiement: String? = null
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

// ---------- Suivi : frise des tours, calendrier, paiements ----------

/** Un tour de la frise (ecran Historique). statut : a_venir, en_cours, cloture */
data class TourInfo(
    val numero: Int,
    val statut: String,
    @SerializedName("date_limite") val dateLimite: String,
    @SerializedName("date_cloture") val dateCloture: String?,
    @SerializedName("beneficiaire_nom") val beneficiaireNom: String,
    @SerializedName("beneficiaire_main") val beneficiaireMain: Int,
    val confirmees: Int,
    val cotisations: Int
)

/** Une date limite a venir (ecran Calendrier et rappels). */
data class Echeance(
    @SerializedName("tour_id") val tourId: Int,
    val numero: Int,
    val statut: String,
    @SerializedName("date_limite") val dateLimite: String,
    @SerializedName("tontine_id") val tontineId: Int,
    @SerializedName("tontine_nom") val tontineNom: String,
    val devise: String,
    @SerializedName("montant_cents") val montantCents: Long,
    @SerializedName("beneficiaire_nom") val beneficiaireNom: String,
    @SerializedName("mes_mains") val mesMains: Int,
    @SerializedName("a_payer_cents") val aPayerCents: Long
)

/** Une de mes cotisations, toutes tontines confondues (ecran Paiements). */
data class MaCotisation(
    val id: Int,
    val statut: String,
    @SerializedName("montant_cents") val montantCents: Long,
    @SerializedName("main_numero") val mainNumero: Int,
    @SerializedName("tour_numero") val tourNumero: Int,
    @SerializedName("date_limite") val dateLimite: String,
    @SerializedName("tontine_id") val tontineId: Int,
    @SerializedName("tontine_nom") val tontineNom: String,
    val devise: String
)

// ---------- Tchat ----------

/** Un message du tchat d'une tontine. */
data class Message(
    val id: Int,
    val texte: String,
    @SerializedName("date_envoi") val dateEnvoi: String,
    @SerializedName("utilisateur_id") val utilisateurId: Int,
    val nom: String,
    @SerializedName("est_a_moi") val estAMoi: Boolean
)

data class MessageRequete(val texte: String)

// ---------- Paiement d'une cotisation ----------

/**
 * Comment payer une cotisation : directement au beneficiaire du tour,
 * avec le moyen qu'il a choisi (voir MoyensPaiement.kt).
 */
data class InfosPaiement(
    @SerializedName("cotisation_id") val cotisationId: Int,
    val statut: String,
    @SerializedName("montant_cents") val montantCents: Long,
    val devise: String,
    @SerializedName("tontine_nom") val tontineNom: String,
    @SerializedName("tour_numero") val tourNumero: Int,
    @SerializedName("date_limite") val dateLimite: String,
    @SerializedName("beneficiaire_nom") val beneficiaireNom: String,
    @SerializedName("beneficiaire_courriel") val beneficiaireCourriel: String,
    @SerializedName("beneficiaire_pays") val beneficiairePays: String?,
    @SerializedName("payeur_pays") val payeurPays: String? = null,
    // Equivalent indicatif dans la devise de la personne qui paie (taux du jour)
    @SerializedName("devise_payeur") val devisePayeur: String? = null,
    @SerializedName("montant_converti_cents") val montantConvertiCents: Long? = null,
    @SerializedName("date_taux") val dateTaux: String? = null,
    @SerializedName("je_suis_beneficiaire") val jeSuisBeneficiaire: Boolean,
    @SerializedName("moyen_paiement") val moyenPaiement: String?,
    @SerializedName("identifiant_paiement") val identifiantPaiement: String?,
    val reference: String
)

// ---------- Ecrans de la maquette : paiements, recu, membres, invitation ----------

/** "J'ai paye" : mode utilise (ex. "interac", "wave", "especes"). */
data class SignalementRequete(val mode: String?)

/** Une cotisation de la tontine, tous tours confondus (ecran Paiements). */
data class PaiementTontine(
    val id: Int,
    val statut: String,
    @SerializedName("montant_cents") val montantCents: Long,
    @SerializedName("mode_paiement") val modePaiement: String?,
    @SerializedName("date_confirmation") val dateConfirmation: String?,
    @SerializedName("tour_numero") val tourNumero: Int,
    @SerializedName("utilisateur_id") val utilisateurId: Int,
    val nom: String,
    @SerializedName("est_a_moi") val estAMoi: Boolean
)

/** Recu d'une cotisation. */
data class Recu(
    val id: Int,
    val statut: String,
    @SerializedName("montant_cents") val montantCents: Long,
    @SerializedName("mode_paiement") val modePaiement: String?,
    @SerializedName("date_signalement") val dateSignalement: String?,
    @SerializedName("date_confirmation") val dateConfirmation: String?,
    @SerializedName("tour_numero") val tourNumero: Int,
    @SerializedName("tontine_nom") val tontineNom: String,
    val devise: String,
    @SerializedName("de_nom") val deNom: String,
    @SerializedName("pour_nom") val pourNom: String,
    @SerializedName("confirme_par_nom") val confirmeParNom: String?,
    val reference: String
)

/** Un membre de la tontine (ecran Membres). */
data class MembreInfo(
    val id: Int,
    val nom: String,
    val role: String,
    val mains: Int,
    val invite: Boolean
)

data class PersonneInvitee(val nom: String, val courriel: String)

/** Code d'invitation (QR code) et personnes invitees sans compte. */
data class CodeInvitation(
    val code: String,
    @SerializedName("expire_le") val expireLe: String,
    @SerializedName("en_attente") val enAttente: List<PersonneInvitee>
)

data class CodeRequete(val code: String)

data class RejoindreReponse(@SerializedName("tontine_id") val tontineId: Int, val nom: String)

/** Ordre des beneficiaires apres le tirage au sort. */
data class OrdreTirage(val numero: Int, @SerializedName("date_limite") val dateLimite: String, val nom: String)

/** Donnees d'une notification : l'application compose le texte dans la bonne langue. */
data class DonneesNotification(
    val nom: String? = null,
    @SerializedName("montant_cents") val montantCents: Long? = null,
    val devise: String? = null,
    val tontine: String? = null,
    val tour: Int? = null,
    val texte: String? = null,
    @SerializedName("date_limite") val dateLimite: String? = null
)

data class NotificationRonde(
    val id: Int,
    val type: String,          // cotisation_a_payer, paiement_signale, paiement_confirme, nouveau_message...
    @SerializedName("tontine_id") val tontineId: Int?,
    @SerializedName("date_creation") val dateCreation: String,
    val lue: Boolean,
    val donnees: DonneesNotification
)

// ---------- Mot de passe et Google ----------

data class MotDePasseRequete(val ancien: String, val nouveau: String)
data class OubliRequete(val courriel: String)
data class ReinitialisationRequete(val courriel: String, val code: String, val nouveau: String)
data class GoogleRequete(@SerializedName("id_token") val idToken: String)
data class MessageReponse(val message: String?, val statut: String?)


/* ---------- Paiement MTN Mobile Money (Congo) ---------- */

/** Numero MTN qui paie (ex. "06 123 45 67"). */
data class MomoRequete(val numero: String, val operateur: String = "mtn")

/** Demande de paiement MTN : PENDING, puis SUCCESSFUL ou FAILED. */
data class MomoReponse(
    val reference: String,
    val statut: String,
    val mode: String? = null,
    val raison: String? = null,
    @SerializedName("transaction_id") val transactionId: String? = null
)

/** "sandbox" (API de test MTN) ou "simulation" (serveur sans cle MTN). */
data class MomoMode(val mode: String, val airtel: String? = null)
