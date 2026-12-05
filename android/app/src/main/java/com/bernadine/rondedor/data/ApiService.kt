package com.bernadine.rondedor.data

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
    suspend fun signaler(@Path("id") cotisationId: Int): Response<StatutReponse>

    @PUT("api/cotisations/{id}/confirmer")
    suspend fun confirmer(@Path("id") cotisationId: Int): Response<StatutReponse>

    @PUT("api/tontines/{id}/cloturer-tour")
    suspend fun cloturerTour(@Path("id") tontineId: Int): Response<ClotureReponse>
}