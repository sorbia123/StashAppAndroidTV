package com.github.damontecres.stashapp.mobile.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

data class UserPreferences(
    val serverUrl: String = "",
    val apiKey: String = "",
    val username: String = "",
    val password: String = "",
    val pinCode: String = "",
    val isPinSetupDone: Boolean = false,
    val allowScreenshots: Boolean = false,
    val allowScreenshotsTimestamp: Long = 0L,
    val appTheme: String = "system",
    val useYouTubePlayer: Boolean = true
)

class UserPreferencesRepository(private val context: Context) {

    private object PreferencesKeys {
        val SERVER_URL = stringPreferencesKey("server_url")
        val API_KEY = stringPreferencesKey("api_key")
        val USERNAME = stringPreferencesKey("username")
        val PASSWORD = stringPreferencesKey("password")
        val PIN_CODE = stringPreferencesKey("pin_code")
        val PIN_SETUP_DONE = booleanPreferencesKey("pin_setup_done")
        val ALLOW_SCREENSHOTS = booleanPreferencesKey("allow_screenshots")
        val ALLOW_SCREENSHOTS_TIMESTAMP = longPreferencesKey("allow_screenshots_timestamp")
        val APP_THEME = stringPreferencesKey("app_theme")
        val USE_YOUTUBE_PLAYER = booleanPreferencesKey("use_youtube_player")
    }

    val userPreferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { preferences ->
        UserPreferences(
            serverUrl = preferences[PreferencesKeys.SERVER_URL].orEmpty(),
            apiKey = preferences[PreferencesKeys.API_KEY].orEmpty(),
            username = preferences[PreferencesKeys.USERNAME].orEmpty(),
            password = preferences[PreferencesKeys.PASSWORD].orEmpty(),
            pinCode = preferences[PreferencesKeys.PIN_CODE].orEmpty(),
            isPinSetupDone = preferences[PreferencesKeys.PIN_SETUP_DONE] ?: false,
            allowScreenshots = preferences[PreferencesKeys.ALLOW_SCREENSHOTS] ?: false,
            allowScreenshotsTimestamp = preferences[PreferencesKeys.ALLOW_SCREENSHOTS_TIMESTAMP] ?: 0L,
            appTheme = preferences[PreferencesKeys.APP_THEME] ?: "system",
            useYouTubePlayer = preferences[PreferencesKeys.USE_YOUTUBE_PLAYER] ?: true
        )
    }

    suspend fun saveServerConfig(url: String, key: String, user: String, pass: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.SERVER_URL] = url
            preferences[PreferencesKeys.API_KEY] = key
            preferences[PreferencesKeys.USERNAME] = user
            preferences[PreferencesKeys.PASSWORD] = pass
        }
    }

    suspend fun savePin(pin: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.PIN_CODE] = pin
            preferences[PreferencesKeys.PIN_SETUP_DONE] = true
        }
    }

    suspend fun setAllowScreenshots(allow: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.ALLOW_SCREENSHOTS] = allow
            if (allow) {
                preferences[PreferencesKeys.ALLOW_SCREENSHOTS_TIMESTAMP] = System.currentTimeMillis()
            } else {
                preferences.remove(PreferencesKeys.ALLOW_SCREENSHOTS_TIMESTAMP)
            }
        }
    }

    suspend fun setAppTheme(theme: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.APP_THEME] = theme
        }
    }

    suspend fun setUseYouTubePlayer(use: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.USE_YOUTUBE_PLAYER] = use
        }
    }
}
