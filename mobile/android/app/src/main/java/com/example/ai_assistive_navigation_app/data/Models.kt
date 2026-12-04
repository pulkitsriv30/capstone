package com.example.ai_assistive_navigation_app.data

/**
 * Shared models and UI state for the whole app.
 *
 * Every screen, ViewModel and service codes against these types, so change them
 * only together with all of their users.
 */

/** What the user asked the assistant to do. */
enum class AssistMode {
    /** Voice question about the camera frame (POST /api/navigation/search). */
    ASK,

    /** One-shot scene description (POST /api/navigation/environment). */
    DESCRIBE,
}

/** Where the assistant is in a single request. */
enum class AssistPhase { IDLE, LISTENING, ANALYZING, SPEAKING, ERROR }

/** One answered request, persisted on the device. */
data class HistoryEntry(
    val id: String,
    val timestampMillis: Long,
    val mode: AssistMode,
    /** Transcribed voice query; null for DESCRIBE. */
    val userQuery: String?,
    val response: String,
    /** Backend X-Navigation-Status / "status": searching | found | limit_reached | environment_described. */
    val navigationStatus: String?,
)

data class AssistUiState(
    val phase: AssistPhase = AssistPhase.IDLE,
    val lastMode: AssistMode? = null,
    val lastQuery: String? = null,
    val lastResponse: String? = null,
    val navigationStatus: String? = null,
    val errorMessage: String? = null,
    val cameraReady: Boolean = false,
    /** CAMERA and RECORD_AUDIO both granted. */
    val permissionsGranted: Boolean = false,
)

data class AppSettings(
    /** Base URL of the Node backend, without a trailing slash and without "/api". */
    val backendUrl: String = DEFAULT_BACKEND_URL,
    /** Stable id sent with SOS requests; generated once on first launch. */
    val deviceId: String = "",
    /** Optional name shown in the Home greeting. */
    val userName: String = "",
    /** Native TextToSpeech rate, 0.5f..2.0f. */
    val speechRate: Float = 1.0f,
    /** Play the backend's ElevenLabs audio when it is returned; false always uses on-device TTS. */
    val useServerVoice: Boolean = true,
    val hapticsEnabled: Boolean = true,
) {
    companion object {
        /** Reached from a USB-connected phone after `adb reverse tcp:3000 tcp:3000`. */
        const val DEFAULT_BACKEND_URL = "http://localhost:3000"
    }
}

enum class ConnectionStatus { UNKNOWN, CHECKING, ONLINE, OFFLINE }

/** Parsed GET /api/health result. */
data class HealthInfo(
    val ok: Boolean,
    val message: String,
    val geminiConfigured: Boolean?,
    val elevenlabsConfigured: Boolean?,
    val latencyMs: Long?,
)

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val connection: ConnectionStatus = ConnectionStatus.UNKNOWN,
    val health: HealthInfo? = null,
)

data class HistoryUiState(
    val entries: List<HistoryEntry> = emptyList(),
)

enum class SosPhase { IDLE, LOCATING, SENDING, ACTIVE, CANCELLING, ERROR }

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    /** Horizontal accuracy in metres, when known. */
    val accuracy: Float?,
)

data class ContactNotified(
    val name: String,
    val method: String,
    val status: String,
)

data class SosUiState(
    val phase: SosPhase = SosPhase.IDLE,
    val sosId: String? = null,
    val location: GeoPoint? = null,
    val alertsSent: Int = 0,
    val contacts: List<ContactNotified> = emptyList(),
    val activatedAtIso: String? = null,
    /** Human-readable message from the backend. */
    val message: String? = null,
    val errorMessage: String? = null,
    val locationPermissionGranted: Boolean = false,
)
