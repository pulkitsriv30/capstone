package com.example.ai_assistive_navigation_app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai_assistive_navigation_app.data.GeoPoint
import com.example.ai_assistive_navigation_app.data.SettingsRepository
import com.example.ai_assistive_navigation_app.data.SosPhase
import com.example.ai_assistive_navigation_app.data.SosUiState
import com.example.ai_assistive_navigation_app.media.AudioPlayer
import com.example.ai_assistive_navigation_app.network.ApiResult
import com.example.ai_assistive_navigation_app.network.NavigationApiClient
import com.example.ai_assistive_navigation_app.network.SosStatus
import com.example.ai_assistive_navigation_app.services.Haptics
import com.example.ai_assistive_navigation_app.services.LocationProvider
import com.example.ai_assistive_navigation_app.services.SpeechFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Raises, tracks and cancels an emergency alert. Location is best effort: an alert without one
 * still goes out, and its message says so.
 */
class SosViewModel(
    private val apiClient: NavigationApiClient,
    private val settingsRepository: SettingsRepository,
    private val location: LocationProvider,
    private val audioPlayer: AudioPlayer,
    private val speech: SpeechFeedback,
    private val haptics: Haptics,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SosUiState(locationPermissionGranted = location.hasPermission()))
    val uiState: StateFlow<SosUiState> = _uiState.asStateFlow()

    private var statusJob: Job? = null

    init {
        // An alert raised before the app was closed or its process killed may still be live, and
        // must stay cancellable: show it as live and let its status confirm or end it.
        viewModelScope.launch {
            val savedId = try {
                settingsRepository.activeSosId()
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(errorMessage = "Couldn't check for an emergency alert sent earlier: ${e.message}")
                }
                return@launch
            }
            val state = _uiState.value
            if (savedId != null && state.phase == SosPhase.IDLE && state.sosId == null) {
                _uiState.update { it.copy(phase = SosPhase.ACTIVE, sosId = savedId) }
                loadStatus(savedId)
            }
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(locationPermissionGranted = granted) }
    }

    fun activate() {
        val current = _uiState.value
        val phase = current.phase
        if (phase != SosPhase.IDLE && phase != SosPhase.ERROR) return
        // An earlier alert may still be live (its cancel failed): a new one would replace its id
        // and leave it running with no way to cancel it. Its status shows whether it is live.
        if (current.sosId != null) {
            loadStatus(current.sosId)
            return
        }
        statusJob?.cancel()
        haptics.tick()
        val canLocate = location.hasPermission()
        _uiState.update {
            it.copy(
                phase = if (canLocate) SosPhase.LOCATING else SosPhase.SENDING,
                errorMessage = null,
                message = null,
            )
        }
        viewModelScope.launch {
            val fix = if (canLocate) location.currentLocation() else null
            _uiState.update { it.copy(phase = SosPhase.SENDING, location = fix) }
            val deviceId = try {
                settingsRepository.ensureDeviceId()
            } catch (e: IOException) {
                failActivation("The alert wasn't sent because this phone's id couldn't be read: ${e.message}")
                return@launch
            }
            // Not cancellable: once the alert has gone out, its id is saved even if the app is
            // closing, so the alert can still be cancelled when the app is opened again.
            val (result, saveError) = withContext(NonCancellable + Dispatchers.IO) {
                val sent = apiClient.activateSos(deviceId, fix, trigger = TRIGGER, message = ALERT_MESSAGE)
                val saveFailure = if (sent is ApiResult.Success) {
                    try {
                        settingsRepository.setActiveSosId(sent.value.sosId)
                        null
                    } catch (e: IOException) {
                        e
                    }
                } else {
                    null
                }
                sent to saveFailure
            }
            when (result) {
                is ApiResult.Success -> {
                    val activation = result.value
                    haptics.confirm()
                    announce("Emergency alert sent")
                    val saveNote = saveError?.let {
                        "If the app closes, this alert can't be cancelled from it, because it couldn't be saved: ${it.message}"
                    }
                    _uiState.update {
                        it.copy(
                            phase = SosPhase.ACTIVE,
                            sosId = activation.sosId,
                            alertsSent = activation.alertsSent,
                            contacts = emptyList(),
                            activatedAtIso = null,
                            message = listOfNotNull(activationMessage(activation.message, fix, canLocate), saveNote)
                                .joinToString(" ")
                                .ifEmpty { null },
                        )
                    }
                    // The activation answer has no contacts or send time; the status has both.
                    loadStatus(activation.sosId)
                }
                is ApiResult.Failure -> failActivation(result.message)
            }
        }
    }

    fun cancel() {
        val state = _uiState.value
        val sosId = state.sosId ?: return
        if (state.phase != SosPhase.ACTIVE && state.phase != SosPhase.ERROR) return
        statusJob?.cancel()
        _uiState.update { it.copy(phase = SosPhase.CANCELLING, errorMessage = null) }
        viewModelScope.launch {
            val deviceId = try {
                settingsRepository.ensureDeviceId()
            } catch (e: IOException) {
                failCancel("The alert wasn't cancelled because this phone's id couldn't be read: ${e.message}")
                return@launch
            }
            when (val result = withContext(Dispatchers.IO) { apiClient.deactivateSos(sosId, deviceId) }) {
                is ApiResult.Success -> {
                    haptics.confirm()
                    announce("Emergency alert cancelled")
                    _uiState.update { SosUiState(locationPermissionGranted = it.locationPermissionGranted) }
                    forgetSavedAlert()
                }
                is ApiResult.Failure -> if (result.statusCode == HTTP_NOT_FOUND) {
                    forgetUnknownAlert()
                } else {
                    failCancel("The alert couldn't be cancelled: ${result.message}")
                }
            }
        }
    }

    fun refreshStatus() {
        val state = _uiState.value
        val sosId = state.sosId ?: return
        if (state.phase != SosPhase.ACTIVE && state.phase != SosPhase.ERROR) return
        loadStatus(sosId, userRequested = true)
    }

    /**
     * [userRequested] is true for the Refresh button: the user is waiting to hear the outcome.
     * The automatic checks (after sending, on app start) stay quiet, as their own steps speak.
     */
    private fun loadStatus(sosId: String, userRequested: Boolean = false) {
        statusJob?.cancel()
        statusJob = viewModelScope.launch {
            when (val result = withContext(Dispatchers.IO) { apiClient.sosStatus(sosId) }) {
                is ApiResult.Success -> {
                    applyStatus(result.value)
                    if (userRequested && result.value.active) announce("The emergency alert is still active")
                }
                is ApiResult.Failure -> if (result.statusCode == HTTP_NOT_FOUND) {
                    forgetUnknownAlert()
                } else {
                    // The screen announces this error while ACTIVE; in ERROR it leaves speaking to us.
                    if (userRequested && _uiState.value.phase == SosPhase.ERROR) {
                        announce("The alert's status couldn't be checked")
                    }
                    // The phase stays: an alert that went out is still live, whatever this check says.
                    _uiState.update { it.copy(errorMessage = "The alert's status couldn't be checked: ${result.message}") }
                }
            }
        }
    }

    private suspend fun applyStatus(status: SosStatus) {
        if (!status.active) {
            announce("The emergency alert is no longer active")
            _uiState.update { SosUiState(locationPermissionGranted = it.locationPermissionGranted) }
            forgetSavedAlert()
            return
        }
        _uiState.update {
            it.copy(
                phase = SosPhase.ACTIVE,
                alertsSent = status.alertsSent,
                contacts = status.contactsNotified,
                activatedAtIso = status.activatedAt,
                location = status.location,
                errorMessage = null,
            )
        }
    }

    // The server answers 404 for an alert it has no record of, typically after it restarted,
    // so nothing is live to cancel or track.
    private suspend fun forgetUnknownAlert() {
        announce("There is no active emergency alert")
        _uiState.update {
            SosUiState(
                locationPermissionGranted = it.locationPermissionGranted,
                errorMessage = "The server has no record of this alert, so it isn't active. " +
                    "The server may have restarted since the alert was sent.",
            )
        }
        forgetSavedAlert()
    }

    // The alert has ended, so it is no longer restored when the app opens. Not cancellable, so
    // leaving the screen right then can't leave an ended alert saved as live.
    private suspend fun forgetSavedAlert() {
        try {
            withContext(NonCancellable) { settingsRepository.setActiveSosId(null) }
        } catch (e: IOException) {
            _uiState.update {
                val note = "This phone couldn't forget the ended alert, so it may be shown again " +
                    "when the app opens: ${e.message}"
                it.copy(errorMessage = listOfNotNull(it.errorMessage, note).joinToString(" "))
            }
        }
    }

    // An earlier alert's sosId is kept, so an alert that may still be live stays cancellable.
    private fun failActivation(message: String) {
        haptics.warning()
        announce("Emergency alert not sent")
        _uiState.update { it.copy(phase = SosPhase.ERROR, errorMessage = message) }
    }

    private fun failCancel(message: String) {
        haptics.warning()
        announce("The emergency alert couldn't be cancelled")
        _uiState.update { it.copy(phase = SosPhase.ERROR, errorMessage = message) }
    }

    // Interrupts an answer still playing, so the two are never heard over each other.
    private fun announce(text: String) {
        audioPlayer.stop()
        speech.speak(text)
    }

    private fun activationMessage(serverMessage: String, fix: GeoPoint?, canLocate: Boolean): String? {
        val locationNote = when {
            fix != null -> null
            !canLocate -> "Your location wasn't included because location access is off."
            else -> "Your location couldn't be found, so it wasn't included."
        }
        return listOfNotNull(serverMessage.asSentence(), locationNote)
            .joinToString(" ")
            .ifEmpty { null }
    }

    private fun String.asSentence(): String? {
        val text = trim()
        if (text.isEmpty()) return null
        return if (text.last() in ".!?") text else "$text."
    }

    private companion object {
        const val TRIGGER = "button"
        const val ALERT_MESSAGE = "Emergency SOS raised from the mobile app."
        const val HTTP_NOT_FOUND = 404
    }
}
