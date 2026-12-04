package com.example.ai_assistive_navigation_app.ui.viewmodel

import android.util.Log
import androidx.camera.core.Preview
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai_assistive_navigation_app.data.AppSettings
import com.example.ai_assistive_navigation_app.data.AssistMode
import com.example.ai_assistive_navigation_app.data.AssistPhase
import com.example.ai_assistive_navigation_app.data.AssistUiState
import com.example.ai_assistive_navigation_app.data.HistoryEntry
import com.example.ai_assistive_navigation_app.data.HistoryRepository
import com.example.ai_assistive_navigation_app.data.SettingsRepository
import com.example.ai_assistive_navigation_app.media.AudioPlayer
import com.example.ai_assistive_navigation_app.media.AudioRecorder
import com.example.ai_assistive_navigation_app.media.CameraException
import com.example.ai_assistive_navigation_app.media.CameraManager
import com.example.ai_assistive_navigation_app.media.RecordingException
import com.example.ai_assistive_navigation_app.network.ApiResult
import com.example.ai_assistive_navigation_app.network.NavigationApiClient
import com.example.ai_assistive_navigation_app.network.NavigationResponse
import com.example.ai_assistive_navigation_app.services.Haptics
import com.example.ai_assistive_navigation_app.services.SpeechFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.resume

/**
 * Runs one request at a time: listen to a spoken question (skipped for a scene description),
 * capture a camera frame, ask the backend, then speak the answer.
 *
 * Every failure ends the request in [AssistPhase.ERROR] with a message, spoken aloud, and a
 * warning vibration.
 */
class AssistViewModel(
    private val apiClient: NavigationApiClient,
    private val settingsRepository: SettingsRepository,
    private val historyRepository: HistoryRepository,
    private val camera: CameraManager,
    private val recorder: AudioRecorder,
    private val audioPlayer: AudioPlayer,
    private val speech: SpeechFeedback,
    private val haptics: Haptics,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssistUiState())
    val uiState: StateFlow<AssistUiState> = _uiState.asStateFlow()

    // One per app run, as before: the backend counts search attempts per session.
    private val sessionId = UUID.randomUUID().toString()

    private var settings = AppSettings()

    // The last answer's server audio, so a replay sounds like the original.
    private var lastAudio: ByteArray? = null

    private var bindJob: Job? = null
    private var listenJob: Job? = null
    private var requestJob: Job? = null

    // Bumped whenever speech is replaced or stopped, so a late "finished" report from earlier
    // speech cannot end the current answer.
    private var speechToken = 0

    init {
        // onCleared() releases the shared engine, so a new screen session starts it again.
        speech.prepare()
        viewModelScope.launch {
            settingsRepository.settings
                .catch { e ->
                    if (e !is IOException) throw e
                    reportError("Your settings couldn't be read, so the defaults are in use: ${e.message}")
                }
                .collect { applySettings(it) }
        }
    }

    fun onPermissionsResult(cameraAndMicGranted: Boolean) {
        _uiState.update { it.copy(permissionsGranted = cameraAndMicGranted) }
    }

    /**
     * Binds the camera to [owner]'s lifecycle, with a preview when [surfaceProvider] is given,
     * replacing the previous screen's binding.
     */
    fun attachCamera(owner: LifecycleOwner, surfaceProvider: Preview.SurfaceProvider?) {
        if (!_uiState.value.permissionsGranted) return
        bindJob?.cancel()
        _uiState.update { it.copy(cameraReady = false) }
        bindJob = viewModelScope.launch {
            try {
                if (camera.bindCamera(owner, surfaceProvider)) {
                    _uiState.update { it.copy(cameraReady = true) }
                }
            } catch (e: CameraException) {
                reportError(e.message)
            }
        }
    }

    fun startListening() {
        val state = _uiState.value
        if (!state.permissionsGranted || state.phase.isBusy()) return
        silence()
        haptics.tick()
        _uiState.update { it.copy(phase = AssistPhase.LISTENING, errorMessage = null) }
        listenJob = viewModelScope.launch {
            // Spoken before the microphone opens, so the cue does not become part of the question.
            speakCue(CUE_LISTENING)
            try {
                recorder.start()
            } catch (e: RecordingException) {
                reportError(e.message)
            }
        }
    }

    fun stopListeningAndAsk() {
        if (_uiState.value.phase != AssistPhase.LISTENING) return
        if (!recorder.isRecording) {
            reportError("Nothing was recorded. Keep holding until you hear \"Listening\", then ask your question.")
            return
        }
        val question = try {
            recorder.stop()
        } catch (e: RecordingException) {
            reportError(e.message)
            return
        }
        startRequest(AssistMode.ASK, question)
    }

    fun cancelListening() {
        if (_uiState.value.phase != AssistPhase.LISTENING) return
        listenJob?.cancel()
        recorder.cancel()
        silence()
        _uiState.update { it.copy(phase = AssistPhase.IDLE) }
    }

    fun describeEnvironment() {
        val state = _uiState.value
        if (!state.permissionsGranted || state.phase.isBusy()) return
        silence()
        haptics.tick()
        startRequest(AssistMode.DESCRIBE, question = null)
    }

    fun replayLast() {
        val state = _uiState.value
        val response = state.lastResponse ?: return
        if (state.phase.isBusy()) return
        _uiState.update { it.copy(errorMessage = null) }
        speakAnswer(response, lastAudio)
    }

    fun stopSpeaking() {
        if (_uiState.value.phase != AssistPhase.SPEAKING) return
        silence()
        _uiState.update { it.copy(phase = AssistPhase.IDLE) }
    }

    fun dismissError() {
        // The error is read out in full, so dismissing it also ends that speech. Only in ERROR:
        // an errorMessage set during an answer must not cut the answer off.
        if (_uiState.value.phase == AssistPhase.ERROR) silence()
        _uiState.update {
            it.copy(
                phase = if (it.phase == AssistPhase.ERROR) AssistPhase.IDLE else it.phase,
                errorMessage = null,
            )
        }
    }

    override fun onCleared() {
        recorder.cancel()
        silence()
        speech.release()
    }

    private fun applySettings(newSettings: AppSettings) {
        settings = newSettings
        speech.setRate(newSettings.speechRate)
        haptics.enabled = newSettings.hapticsEnabled
    }

    private fun startRequest(mode: AssistMode, question: File?) {
        _uiState.update { it.copy(phase = AssistPhase.ANALYZING, errorMessage = null) }
        speech.speak(CUE_ANALYZING)
        requestJob = viewModelScope.launch {
            try {
                when (val result = ask(question)) {
                    is ApiResult.Success -> onAnswer(mode, result.value)
                    is ApiResult.Failure -> reportError(result.message)
                }
            } catch (e: CameraException) {
                reportError(e.message)
            } finally {
                question?.delete()
            }
        }
    }

    /** Captures a frame and sends it, with the recorded [question] when there is one. */
    private suspend fun ask(question: File?): ApiResult<NavigationResponse> {
        val frame = camera.captureFrame()
        return try {
            withContext(Dispatchers.IO) {
                if (question == null) {
                    apiClient.describeEnvironment(frame)
                } else {
                    apiClient.searchObject(sessionId, question, frame)
                }
            }
        } finally {
            frame.delete()
        }
    }

    private suspend fun onAnswer(mode: AssistMode, answer: NavigationResponse) {
        lastAudio = answer.audioBytes
        haptics.confirm()
        _uiState.update {
            it.copy(
                lastMode = mode,
                lastQuery = answer.userQuery,
                lastResponse = answer.textResponse,
                navigationStatus = answer.navigationStatus,
                errorMessage = null,
            )
        }
        speakAnswer(answer.textResponse, answer.audioBytes)
        // Finished even if a new request starts meanwhile, so the saved list and the file agree.
        withContext(NonCancellable) { saveToHistory(mode, answer) }
    }

    private suspend fun saveToHistory(mode: AssistMode, answer: NavigationResponse) {
        val entry = HistoryEntry(
            id = UUID.randomUUID().toString(),
            timestampMillis = System.currentTimeMillis(),
            mode = mode,
            userQuery = answer.userQuery,
            response = answer.textResponse,
            navigationStatus = answer.navigationStatus,
        )
        try {
            historyRepository.add(entry)
        } catch (e: IOException) {
            // The answer itself arrived, so this is reported without interrupting it.
            _uiState.update { it.copy(errorMessage = "This answer couldn't be saved to History: ${e.message}") }
        }
    }

    /** Speaks an answer with the server's voice when allowed and available, else on the device. */
    private fun speakAnswer(text: String, audio: ByteArray?) {
        silence()
        val token = speechToken
        _uiState.update { it.copy(phase = AssistPhase.SPEAKING) }
        if (audio != null && settings.useServerVoice) {
            audioPlayer.play(audio) { error ->
                if (error == null) {
                    onSpeechFinished(token, error = null)
                } else if (token == speechToken) {
                    // As before, audio that won't play is read out by the on-device voice instead.
                    Log.w(TAG, "Server voice failed, speaking on the device: $error")
                    speakOnDevice(text, token)
                }
            }
        } else {
            speakOnDevice(text, token)
        }
    }

    private fun speakOnDevice(text: String, token: Int) {
        speech.speak(text) { error -> onSpeechFinished(token, error) }
    }

    private fun onSpeechFinished(token: Int, error: String?) {
        if (token != speechToken || _uiState.value.phase != AssistPhase.SPEAKING) return
        if (error == null) {
            _uiState.update { it.copy(phase = AssistPhase.IDLE) }
        } else {
            reportError("The answer couldn't be read aloud. $error")
        }
    }

    /** Waits until [text] has been spoken, so the microphone does not record it. */
    private suspend fun speakCue(text: String) {
        val spoken = withTimeoutOrNull(CUE_TIMEOUT_MS) {
            suspendCancellableCoroutine<Unit> { continuation ->
                speech.speak(text) { continuation.resume(Unit) }
            }
        }
        // Still waiting on a stalled engine, the cue would otherwise be spoken into the recording.
        if (spoken == null) speech.stop()
    }

    /**
     * Ends whatever is in progress and tells the user by vibration and [message], spoken and shown.
     * The screens do not announce the message themselves, so this speech is its spoken channel.
     */
    private fun reportError(message: String) {
        listenJob?.cancel()
        requestJob?.cancel()
        // Stopped before speaking, so the message is neither recorded nor talked over.
        recorder.cancel()
        silence()
        haptics.warning()
        speech.speak("$SPOKEN_ERROR $message")
        _uiState.update { it.copy(phase = AssistPhase.ERROR, errorMessage = message) }
    }

    private fun silence() {
        speechToken++
        audioPlayer.stop()
        speech.stop()
    }

    private fun AssistPhase.isBusy() = this == AssistPhase.LISTENING || this == AssistPhase.ANALYZING

    private companion object {
        const val TAG = "AssistViewModel"
        const val CUE_LISTENING = "Listening"
        const val CUE_ANALYZING = "Analyzing"
        const val SPOKEN_ERROR = "Something went wrong."

        // Far longer than the cue takes to say; only a stalled speech engine reaches it.
        const val CUE_TIMEOUT_MS = 2_500L
    }
}
