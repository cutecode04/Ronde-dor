package com.bernadine.rondedor.data

import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/*
 * Interface Retrofit : une fonction par route de l'API Flask.
 * Les fonctions "suspend" s'executent dans une coroutine,
 * jamais sur le fil principal (critere 4.3).
 */
interface ApiService {

    @POST("api/auth/inscription")
    suspend fun inscription(@Body requete: InscriptionRequete): Response<Utilisateur>

    @POST("api/auth/connexion")
    suspend fun connexion(@Body requete: ConnexionRequete): Response<ConnexionReponse>

    @GET("api/utilisateurs/moi")
    suspend fun monProfil(): Response<Utilisateur>

    @PUT("api/utilisateurs/moi")
    suspend fun modifierProfil(@Body requete: ProfilRequete): Response<Utilisateur>

    // Photo de profil : envoyee en JPEG, visible par les membres des memes tontines
    @PUT("api/utilisateurs/moi/photo")
    suspend fun envoyerPhoto(@Body image: RequestBody): Response<MessageReponse>

    @GET("api/utilisateurs/{id}/photo")
    suspend fun photo(@Path("id") utilisateurId: Int): Response<ResponseBody>

    @POST("api/utilisateurs/inviter")
    suspend fun inviter(@Body requete: InvitationRequete): Response<Utilisateur>

    @GET("api/utilisateurs/recherche")
    suspend fun rechercher(@Query("courriel") courriel: String): Response<Utilisateur>

    @GET("api/tontines")
    suspend fun mesTontines(): Response<List<TontineResume>>

    @POST("api/tontines")
    suspend fun creerTontine(@Body requete: NouvelleTontineRequete): Response<CreationReponse>

    @GET("api/tontines/{id}/tableau-de-bord")
    suspend fun tableauDeBord(@Path("id") tontineId: Int): Response<TableauDeBord>

    @GET("api/tontines/{id}/historique")
    suspend fun historique(@Path("id") tontineId: Int): Response<List<TourHistorique>>

    @PUT("api/cotisations/{id}/signaler")
    suspend fun signaler(@Path("id") cotisationId: Int, @Body requete: SignalementRequete): Response<StatutReponse>

    @PUT("api/cotisations/{id}/confirmer")
    suspend fun confirmer(@Path("id") cotisationId: Int): Response<StatutReponse>

    @PUT("api/tontines/{id}/cloturer-tour")
    suspend fun cloturerTour(@Path("id") tontineId: Int): Response<ClotureReponse>

    @GET("api/tontines/{id}/tours")
    suspend fun tours(@Path("id") tontineId: Int): Response<List<TourInfo>>

    @GET("api/calendrier")
    suspend fun calendrier(): Response<List<Echeance>>

    @GET("api/mes-cotisations")
    suspend fun mesCotisations(): Response<List<MaCotisation>>

    @GET("api/tontines/{id}/messages")
    suspend fun messages(@Path("id") tontineId: Int, @Query("apres") apres: Int): Response<List<Message>>

    @POST("api/tontines/{id}/messages")
    suspend fun envoyerMessage(@Path("id") tontineId: Int, @Body requete: MessageRequete): Response<Message>

    @GET("api/cotisations/{id}/paiement")
    suspend fun infosPaiement(@Path("id") cotisationId: Int): Response<InfosPaiement>

    // ---------- Ecrans de la maquette ----------

    @GET("api/tontines/{id}/paiements")
    suspend fun paiementsTontine(@Path("id") tontineId: Int): Response<List<PaiementTontine>>

    @GET("api/cotisations/{id}/recu")
    suspend fun recu(@Path("id") cotisationId: Int): Response<Recu>

    @GET("api/tontines/{id}/membres")
    suspend fun membres(@Path("id") tontineId: Int): Response<List<MembreInfo>>

    @POST("api/tontines/{id}/code")
    suspend fun codeInvitation(@Path("id") tontineId: Int): Response<CodeInvitation>

    @POST("api/invitations/rejoindre")
    suspend fun rejoindre(@Body requete: CodeRequete): Response<RejoindreReponse>

    @POST("api/tontines/{id}/tirage")
    suspend fun tirage(@Path("id") tontineId: Int): Response<List<OrdreTirage>>

    @GET("api/notifications")
    suspend fun notifications(): Response<List<NotificationRonde>>

    @PUT("api/notifications/lues")
    suspend fun notificationsLues(): Response<MessageReponse>

    @PUT("api/utilisateurs/moi/mot-de-passe")
    suspend fun changerMotDePasse(@Body requete: MotDePasseRequete): Response<MessageReponse>

    @POST("api/auth/mot-de-passe-oublie")
    suspend fun motDePasseOublie(@Body requete: OubliRequete): Response<MessageReponse>

    @POST("api/auth/reinitialiser")
    suspend fun reinitialiser(@Body requete: ReinitialisationRequete): Response<MessageReponse>

    @POST("api/auth/google")
    suspend fun connexionGoogle(@Body requete: GoogleRequete): Response<ConnexionReponse>

    // ---------- Paiement MTN Mobile Money ----------
    @GET("api/momo/mode")
    suspend fun modeMomo(): Response<MomoMode>

    @POST("api/cotisations/{id}/momo")
    suspend fun payerMomo(@Path("id") cotisationId: Int, @Body requete: MomoRequete): Response<MomoReponse>

    @GET("api/momo/{reference}")
    suspend fun statutMomo(@Path("reference") reference: String): Response<MomoReponse>
}
