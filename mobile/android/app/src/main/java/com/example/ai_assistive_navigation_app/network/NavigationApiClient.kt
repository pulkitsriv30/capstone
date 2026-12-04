package com.example.ai_assistive_navigation_app.network

import com.example.ai_assistive_navigation_app.data.ContactNotified
import com.example.ai_assistive_navigation_app.data.GeoPoint
import com.example.ai_assistive_navigation_app.data.HealthInfo
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

/** Outcome of a backend call: the parsed value, or a message fit to show and announce. */
sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>

    /** [statusCode] is the HTTP status when the server answered, null when it was not reached. */
    data class Failure(val message: String, val statusCode: Int? = null) : ApiResult<Nothing>
}

/** An answer from /api/navigation/search or /api/navigation/environment. */
class NavigationResponse(
    val textResponse: String,
    /** Transcribed voice query; null for environment descriptions. */
    val userQuery: String?,
    /** searching | found | limit_reached | environment_described. */
    val navigationStatus: String?,
    /** ElevenLabs MP3; null when the backend's TTS failed and it sent JSON instead. */
    val audioBytes: ByteArray?,
)

data class SosActivation(
    val sosId: String,
    val alertsSent: Int,
    /** Empty when the backend sent none. */
    val message: String,
)

data class SosStatus(
    val active: Boolean,
    val activatedAt: String?,
    val location: GeoPoint?,
    val contactsNotified: List<ContactNotified>,
    val alertsSent: Int,
)

data class SosDeactivation(
    /** Empty when the backend sent none. */
    val message: String,
)

/**
 * Blocking client for the Node backend. Each call does network I/O on the calling thread, so
 * callers run it on Dispatchers.IO. Failures come back as [ApiResult.Failure], never as exceptions.
 *
 * @param baseUrl the backend address without "/api", read on every call so a changed setting
 *   applies to the next request. It may throw [IOException] when the setting cannot be read.
 */
class NavigationApiClient(private val baseUrl: () -> String) {

    // One navigation request runs speech-to-text, vision and TTS upstream before the first byte
    // comes back: up to 3 Gemini models at 30 s each for speech, the same for vision, and 30 s of
    // TTS, so about 210 s at worst. The read timeout must outlast that, or a late answer (or the
    // server's own error) is replaced by "took too long".
    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(240, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    // Health and SOS touch no AI service, so a slow answer means the server is not reachable.
    private val quickClient = client.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    fun searchObject(sessionId: String, audioFile: File, imageFile: File): ApiResult<NavigationResponse> {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("sessionId", sessionId)
            .addFormDataPart("audio", audioFile.name, audioFile.asRequestBody(AUDIO_MP4))
            .addFormDataPart("image", imageFile.name, imageFile.asRequestBody(IMAGE_JPEG))
            .build()
        return execute(client, listOf("navigation", "search"), body, ::parseNavigation)
    }

    fun describeEnvironment(imageFile: File): ApiResult<NavigationResponse> {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("image", imageFile.name, imageFile.asRequestBody(IMAGE_JPEG))
            .build()
        return execute(client, listOf("navigation", "environment"), body, ::parseNavigation)
    }

    /** GET /api/health. Never fails: an unreachable server is reported as `ok = false`. */
    fun health(): HealthInfo {
        val startedAt = System.nanoTime()
        val result = execute(quickClient, listOf("health"), requestBody = null) { response ->
            val json = JSONObject(response.bodyString())
            val services = json.optJSONObject("services")
            ApiResult.Success(
                HealthInfo(
                    ok = json.optBoolean("success"),
                    message = json.nonBlankString("message") ?: "The server sent no status message.",
                    geminiConfigured = services?.booleanOrNull("geminiConfigured"),
                    elevenlabsConfigured = services?.booleanOrNull("elevenlabsConfigured"),
                    latencyMs = (System.nanoTime() - startedAt) / NANOS_PER_MILLI,
                )
            )
        }
        return when (result) {
            is ApiResult.Success -> result.value
            is ApiResult.Failure -> HealthInfo(
                ok = false,
                message = result.message,
                geminiConfigured = null,
                elevenlabsConfigured = null,
                latencyMs = null,
            )
        }
    }

    /** POST /api/sos/activate. A null [location] sends no coordinates at all. */
    fun activateSos(
        deviceId: String,
        location: GeoPoint?,
        trigger: String,
        message: String,
    ): ApiResult<SosActivation> {
        val json = JSONObject()
            .put("deviceId", deviceId)
            .put("trigger", trigger)
            .put("message", message)
        // Omitted rather than null: the backend takes any present latitude as a fix, and would
        // turn a null one into 0.
        if (location != null) {
            json.put("latitude", location.latitude)
            json.put("longitude", location.longitude)
            location.accuracy?.let { json.put("accuracy", it.toDouble()) }
        }
        return execute(quickClient, listOf("sos", "activate"), json.toJsonBody()) { response ->
            response.parseEnvelope { body ->
                ApiResult.Success(
                    SosActivation(
                        sosId = body.getString("sosId"),
                        alertsSent = body.optInt("alertsSent"),
                        message = body.nonBlankString("message").orEmpty(),
                    )
                )
            }
        }
    }

    /** GET /api/sos/status/{sosId}. */
    fun sosStatus(sosId: String): ApiResult<SosStatus> =
        execute(quickClient, listOf("sos", "status", sosId), requestBody = null) { response ->
            response.parseEnvelope { body ->
                val data = body.getJSONObject("data")
                val contacts = data.optJSONArray("contactsNotified")
                ApiResult.Success(
                    SosStatus(
                        active = data.getBoolean("active"),
                        activatedAt = data.nonBlankString("activatedAt"),
                        location = data.optJSONObject("location")?.toGeoPoint(),
                        contactsNotified = if (contacts == null) {
                            emptyList()
                        } else {
                            List(contacts.length()) { i -> contacts.getJSONObject(i).toContact() }
                        },
                        alertsSent = data.optInt("alertsSent"),
                    )
                )
            }
        }

    /** POST /api/sos/deactivate. */
    fun deactivateSos(sosId: String, deviceId: String): ApiResult<SosDeactivation> {
        val json = JSONObject()
            .put("sosId", sosId)
            .put("deviceId", deviceId)
        return execute(quickClient, listOf("sos", "deactivate"), json.toJsonBody()) { response ->
            response.parseEnvelope { body ->
                ApiResult.Success(SosDeactivation(message = body.nonBlankString("message").orEmpty()))
            }
        }
    }

    /**
     * Sends a GET (no [requestBody]) or POST to {baseUrl}/api/[pathSegments] and parses a 2xx
     * response with [parse]. Other statuses become a failure carrying the backend's `message`.
     */
    private fun <T> execute(
        httpClient: OkHttpClient,
        pathSegments: List<String>,
        requestBody: RequestBody?,
        parse: (Response) -> ApiResult<T>,
    ): ApiResult<T> {
        val base = try {
            baseUrl().trim().trimEnd('/')
        } catch (e: IOException) {
            return ApiResult.Failure("Couldn't read the backend address from settings: ${e.message}")
        }
        val urlBuilder = base.toHttpUrlOrNull()?.newBuilder()
            ?: return ApiResult.Failure("The backend address \"$base\" is not a valid http or https URL.")
        urlBuilder.addPathSegment("api")
        pathSegments.forEach { urlBuilder.addPathSegment(it) }
        val request = Request.Builder()
            .url(urlBuilder.build())
            .apply { if (requestBody == null) get() else post(requestBody) }
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) parse(response) else response.toFailure()
            }
        } catch (e: SocketTimeoutException) {
            ApiResult.Failure("The server at $base took too long to respond.")
        } catch (e: IOException) {
            ApiResult.Failure("Couldn't reach the server at $base: ${e.message}")
        } catch (e: JSONException) {
            ApiResult.Failure("Unexpected response from the server: ${e.message}")
        } catch (e: IllegalArgumentException) {
            // URLDecoder rejects a header that is not valid percent-encoding.
            ApiResult.Failure("Unexpected response from the server: ${e.message}")
        }
    }

    companion object {
        /**
         * Turns a typed backend address into the stored form: trimmed, no trailing slash and no
         * "/api" suffix. Null when it is not an http:// or https:// URL with a host.
         */
        fun normalizeBaseUrl(input: String): String? {
            val trimmed = input.trim().trimEnd('/').removeSuffix("/api").trimEnd('/')
            val scheme = trimmed.substringBefore("://", missingDelimiterValue = "").lowercase()
            if (scheme != "http" && scheme != "https") return null
            return trimmed.takeIf { it.toHttpUrlOrNull() != null }
        }
    }
}

private const val NANOS_PER_MILLI = 1_000_000L

private val AUDIO_MP4 = "audio/mp4".toMediaType()
private val IMAGE_JPEG = "image/jpeg".toMediaType()
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

private fun JSONObject.toJsonBody() = toString().toRequestBody(JSON_MEDIA_TYPE)

private fun Response.bodyString(): String = body?.string().orEmpty()

/**
 * The backend answers with MP3 plus URL-encoded text headers when its TTS worked, and with JSON
 * text alone when it did not, so the app can speak the answer on the device instead.
 */
private fun parseNavigation(response: Response): ApiResult<NavigationResponse> {
    if (response.header("Content-Type").orEmpty().contains("audio")) {
        val text = response.decodedHeader("X-Response-Text")
            ?: return ApiResult.Failure("The server sent audio without the text of the answer.")
        return ApiResult.Success(
            NavigationResponse(
                textResponse = text,
                userQuery = response.decodedHeader("X-User-Query"),
                navigationStatus = response.header("X-Navigation-Status")?.takeIf { it.isNotBlank() },
                audioBytes = response.body?.bytes()?.takeIf { it.isNotEmpty() },
            )
        )
    }
    return response.parseEnvelope { json ->
        val text = json.nonBlankString("textResponse")
            ?: return@parseEnvelope ApiResult.Failure("The server returned an empty answer.")
        ApiResult.Success(
            NavigationResponse(
                textResponse = text,
                userQuery = json.nonBlankString("userQuery"),
                navigationStatus = json.nonBlankString("status"),
                audioBytes = null,
            )
        )
    }
}

/** Parses the backend's `{ success, ... }` envelope; `success: false` becomes a failure. */
private fun <T> Response.parseEnvelope(parse: (JSONObject) -> ApiResult<T>): ApiResult<T> {
    val json = JSONObject(bodyString())
    if (!json.optBoolean("success")) {
        return ApiResult.Failure(json.nonBlankString("message") ?: "The server reported a failure.", code)
    }
    return parse(json)
}

private fun Response.toFailure(): ApiResult.Failure {
    val raw = bodyString()
    val serverMessage = try {
        JSONObject(raw).nonBlankString("message")
    } catch (e: JSONException) {
        null // Not the backend's JSON envelope (a proxy's error page, say): the status line remains.
    }
    val detail = serverMessage ?: message.ifBlank { "request failed" }
    // Errors are read aloud to blind users, so the message leads with plain words; the status
    // code stays in statusCode for callers and in brackets for support.
    val lead = when (code) {
        429 -> "The assistant server is busy"
        404 -> "The server couldn't find that"
        in 500..599 -> "The assistant server had a problem"
        else -> "The server didn't accept the request"
    }
    return ApiResult.Failure("$lead (error $code): $detail", code)
}

private fun Response.decodedHeader(name: String): String? =
    header(name)?.let { URLDecoder.decode(it, "UTF-8") }?.takeIf { it.isNotBlank() }

private fun JSONObject.nonBlankString(name: String): String? =
    if (isNull(name)) null else getString(name).takeIf { it.isNotBlank() }

private fun JSONObject.booleanOrNull(name: String): Boolean? =
    if (isNull(name)) null else getBoolean(name)

private fun JSONObject.toGeoPoint(): GeoPoint? {
    if (isNull("latitude") || isNull("longitude")) return null
    return GeoPoint(
        latitude = getDouble("latitude"),
        longitude = getDouble("longitude"),
        accuracy = if (isNull("accuracy")) null else getDouble("accuracy").toFloat(),
    )
}

private fun JSONObject.toContact() = ContactNotified(
    name = optString("name"),
    method = optString("method"),
    status = optString("status"),
)
