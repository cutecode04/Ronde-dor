package com.bernadine.rondedor.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

// Fichier DataStore prive a l'application (inaccessible aux autres applications)
private val Context.dataStore by preferencesDataStore(name = "session")

/*
 * Memorise la session (jeton, id, nom) pour que l'utilisateur
 * reste connecte quand il rouvre l'application.
 * Le mot de passe n'est JAMAIS stocke sur l'appareil.
 */
class SessionStore(private val context: Context) {

    private val cleJeton = stringPreferencesKey("jeton")
    private val cleId = intPreferencesKey("id")
    private val cleNom = stringPreferencesKey("nom")

    suspend fun enregistrer(jeton: String, id: Int, nom: String) {
        context.dataStore.edit { preferences ->
            preferences[cleJeton] = jeton
            preferences[cleId] = id
            preferences[cleNom] = nom
        }
    }

    suspend fun lireJeton(): String? = context.dataStore.data.first()[cleJeton]

    suspend fun lireNom(): String? = context.dataStore.data.first()[cleNom]

    suspend fun lireId(): Int? = context.dataStore.data.first()[cleId]

    suspend fun effacer() {
        context.dataStore.edit { it.clear() }
    }
}