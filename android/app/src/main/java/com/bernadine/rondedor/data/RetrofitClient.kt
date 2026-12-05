package com.bernadine.rondedor.data

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/*
 * Client Retrofit unique pour toute l'application (patron Singleton).
 * L'intercepteur ajoute automatiquement le jeton a CHAQUE requete,
 * au lieu de le repeter dans chaque fonction de l'ApiService.
 */
object RetrofitClient {

    // Adresse de l'API : 127.0.0.1 sur le telephone, redirige vers
    // l'ordinateur avec la commande "adb reverse tcp:5000 tcp:5000".
    // Fonctionne avec l'emulateur ET un telephone branche en USB.
    const val URL_BASE = "http://127.0.0.1:5000/"

    // Jeton de la session en cours (null = personne n'est connecte)
    @Volatile
    var jeton: String? = null

    private val client = OkHttpClient.Builder()
        .addInterceptor { chaine ->
            val requete = chaine.request()
            val jetonActuel = jeton
            val requeteFinale = if (jetonActuel != null) {
                requete.newBuilder()
                    .header("Authorization", "Bearer $jetonActuel")
                    .build()
            } else {
                requete
            }
            chaine.proceed(requeteFinale)
        }
        .build()

    val api: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(URL_BASE)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}