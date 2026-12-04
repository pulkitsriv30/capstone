package com.example.ai_assistive_navigation_app.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai_assistive_navigation_app.data.ConnectionStatus
import com.example.ai_assistive_navigation_app.data.HealthInfo
import com.example.ai_assistive_navigation_app.data.SettingsRepository
import com.example.ai_assistive_navigation_app.data.SettingsUiState
import com.example.ai_assistive_navigation_app.network.NavigationApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Edits the saved settings and checks whether the backend is reachable.
 *
 * [SettingsUiState] has no error field, so a rejected address or a failed save is reported
 * through [SettingsUiState.health], which the screen shows and announces.
 */
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val apiClient: NavigationApiClient,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private var checkJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings
                .catch { e ->
                    if (e !is IOException) throw e
                    reportProblem("Your saved settings couldn't be read: ${e.message}", e)
                }
                .collect { settings -> _uiState.update { it.copy(settings = settings) } }
        }
    }

    /** Saves a new backend address, then checks it, since the last check was of the old one. */
    fun setBackendUrl(url: String) {
        val normalized = NavigationApiClient.normalizeBaseUrl(url)
        if (normalized == null) {
            reportProblem(
                "\"${url.trim()}\" isn't a server address, so it wasn't saved. Use http:// or " +
                    "https:// and the server's address, for example http://192.168.1.20:3000.",
            )
            return
        }
        if (normalized == _uiState.value.settings.backendUrl) return
        viewModelScope.launch {
            try {
                settingsRepository.setBackendUrl(normalized)
            } catch (e: IOException) {
                reportProblem("The server address couldn't be saved: ${e.message}", e)
                return@launch
            }
            checkConnection()
        }
    }

    fun setUserName(name: String) = save("Your name") { settingsRepository.setUserName(name) }

    fun setSpeechRate(rate: Float) = save("The speech rate") {
        settingsRepository.setSpeechRate(rate.coerceIn(MIN_SPEECH_RATE, MAX_SPEECH_RATE))
    }

    fun setUseServerVoice(enabled: Boolean) = save("The voice choice") {
        settingsRepository.setUseServerVoice(enabled)
    }

    fun setHapticsEnabled(enabled: Boolean) = save("The vibration setting") {
        settingsRepository.setHapticsEnabled(enabled)
    }

    /** Asks the backend for its health; a new check replaces one still running. */
    fun checkConnection() {
        checkJob?.cancel()
        _uiState.update { it.copy(connection = ConnectionStatus.CHECKING) }
        checkJob = viewModelScope.launch {
            val health = withContext(Dispatchers.IO) { apiClient.health() }
            _uiState.update {
                it.copy(
                    connection = if (health.ok) ConnectionStatus.ONLINE else ConnectionStatus.OFFLINE,
                    health = health,
                )
            }
        }
    }

    private fun save(setting: String, write: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                write()
            } catch (e: IOException) {
                reportProblem("$setting couldn't be saved: ${e.message}", e)
            }
        }
    }

    private fun reportProblem(message: String, cause: IOException? = null) {
        if (cause != null) Log.e(TAG, message, cause)
        _uiState.update {
            it.copy(
                health = HealthInfo(
                    ok = false,
                    message = message,
                    geminiConfigured = null,
                    elevenlabsConfigured = null,
                    latencyMs = null,
                ),
            )
        }
    }

    private companion object {
        const val TAG = "SettingsViewModel"

        // The documented range of AppSettings.speechRate, which the screen's slider also uses.
        const val MIN_SPEECH_RATE = 0.5f
        const val MAX_SPEECH_RATE = 2.0f
    }
}
