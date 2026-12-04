package com.example.ai_assistive_navigation_app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

// Top level, so the whole process shares one DataStore for the file.
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * The user's settings, saved on the device. Reads and writes throw [java.io.IOException] when the
 * settings file cannot be accessed; callers report that rather than carry on with defaults.
 */
class SettingsRepository(context: Context) {

    private val dataStore = context.applicationContext.settingsDataStore

    /** The saved settings; anything never set has its [AppSettings] default. */
    val settings: Flow<AppSettings> = dataStore.data
        .map { it.toAppSettings() }
        .distinctUntilChanged()

    suspend fun current(): AppSettings = settings.first()

    /** The id sent with SOS requests, created and saved the first time it is needed. */
    suspend fun ensureDeviceId(): String {
        val saved = dataStore.edit { preferences ->
            if (preferences[Keys.DEVICE_ID].isNullOrBlank()) {
                preferences[Keys.DEVICE_ID] = "android-" + UUID.randomUUID().toString().take(DEVICE_ID_HEX_DIGITS)
            }
        }
        return checkNotNull(saved[Keys.DEVICE_ID])
    }

    /**
     * The id of an SOS alert this phone raised and has not seen end, or null. Kept on disk so the
     * alert can still be tracked and cancelled after the app is closed or its process killed.
     */
    suspend fun activeSosId(): String? = dataStore.data.first()[Keys.ACTIVE_SOS_ID]

    /** Saves [sosId] as the live alert, or forgets it when null. */
    suspend fun setActiveSosId(sosId: String?) {
        dataStore.edit { preferences ->
            if (sosId == null) {
                preferences.remove(Keys.ACTIVE_SOS_ID)
            } else {
                preferences[Keys.ACTIVE_SOS_ID] = sosId
            }
        }
    }

    /** [url] must already be normalised: no trailing slash and no "/api". */
    suspend fun setBackendUrl(url: String) = set(Keys.BACKEND_URL, url)

    suspend fun setUserName(name: String) = set(Keys.USER_NAME, name)

    suspend fun setSpeechRate(rate: Float) = set(Keys.SPEECH_RATE, rate)

    suspend fun setUseServerVoice(enabled: Boolean) = set(Keys.USE_SERVER_VOICE, enabled)

    suspend fun setHapticsEnabled(enabled: Boolean) = set(Keys.HAPTICS_ENABLED, enabled)

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private object Keys {
        val BACKEND_URL = stringPreferencesKey("backend_url")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val ACTIVE_SOS_ID = stringPreferencesKey("active_sos_id")
        val USER_NAME = stringPreferencesKey("user_name")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val USE_SERVER_VOICE = booleanPreferencesKey("use_server_voice")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    }

    private companion object {
        const val DEVICE_ID_HEX_DIGITS = 8
        val DEFAULTS = AppSettings()

        fun Preferences.toAppSettings() = AppSettings(
            backendUrl = this[Keys.BACKEND_URL] ?: DEFAULTS.backendUrl,
            deviceId = this[Keys.DEVICE_ID].orEmpty(),
            userName = this[Keys.USER_NAME].orEmpty(),
            speechRate = this[Keys.SPEECH_RATE] ?: DEFAULTS.speechRate,
            useServerVoice = this[Keys.USE_SERVER_VOICE] ?: DEFAULTS.useServerVoice,
            hapticsEnabled = this[Keys.HAPTICS_ENABLED] ?: DEFAULTS.hapticsEnabled,
        )
    }
}
