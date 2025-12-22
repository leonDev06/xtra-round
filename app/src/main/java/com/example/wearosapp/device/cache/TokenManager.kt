package com.example.wearosapp.device.cache

// DataStore Core & Preferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey

// Kotlin Coroutines & Flow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class TokenManager @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private val FCM_TOKEN_KEY = stringPreferencesKey("fcm_token")

    // Get token as a Flow (reactive updates)
    val fcmToken: Flow<String?> = dataStore.data
        .map { preferences -> preferences[FCM_TOKEN_KEY] }

    // Save token (suspend function for coroutines)
    suspend fun saveToken(token: String) {
        dataStore.edit { preferences ->
            preferences[FCM_TOKEN_KEY] = token
        }
    }
}