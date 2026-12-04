package com.example.ai_assistive_navigation_app.network

import android.graphics.Bitmap
import android.graphics.Color
import com.example.ai_assistive_navigation_app.data.ContactNotified
import com.example.ai_assistive_navigation_app.data.GeoPoint
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant
import java.util.UUID

/**
 * Contract test: the app's real [NavigationApiClient] against the real Node backend, with the
 * backend's external AI services stubbed (Gemini answers fixed JSON, ElevenLabs answers fake MP3
 * bytes in scenario A or fails in scenario B).
 *
 * Every test is skipped unless CONTRACT_BACKEND_URL is set, so normal builds need no backend.
 * CONTRACT_TTS selects the expectations: "A" (audio answer, default) or "B" (JSON fallback).
 *
 *   CONTRACT_BACKEND_URL=http://127.0.0.1:3917 CONTRACT_TTS=A \
 *     gradle :app:testDebugUnitTest --tests "*NavigationApiContractTest*" --rerun
 *
 * The expected answers below must match the stubs in the launcher that starts the backend.
 * Robolectric runs it so the real org.json and android.graphics.Bitmap are used.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class NavigationApiContractTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val backendUrl: String? = System.getenv("CONTRACT_BACKEND_URL")?.takeIf { it.isNotBlank() }
    private val scenario: String = System.getenv("CONTRACT_TTS")?.trim()?.uppercase().orEmpty().ifEmpty { "A" }

    private lateinit var client: NavigationApiClient
    private lateinit var image: File
    private lateinit var audio: File

    @Before
    fun setUp() {
        assumeTrue("CONTRACT_BACKEND_URL is not set: backend contract tests skipped", backendUrl != null)
        assertTrue("CONTRACT_TTS must be A or B, was $scenario", scenario == "A" || scenario == "B")
        val url = backendUrl!!
        client = NavigationApiClient { url }
        image = writeJpeg(temp.newFile("frame.jpg"))
        audio = temp.newFile("query.m4a").apply { writeBytes(M4A_PLACEHOLDER) }
    }

    @Test
    fun health_mapsTheEnvelopeIntoHealthInfo() {
        val health = client.health()

        assertTrue("health should be ok, message was: ${health.message}", health.ok)
        assertEquals("Backend is running", health.message)
        assertEquals(true, health.geminiConfigured)
        assertEquals(true, health.elevenlabsConfigured)
        val latency = health.latencyMs ?: throw AssertionError("health should report a latency")
        assertTrue("latency should be non-negative, was $latency", latency >= 0)
    }

    @Test
    fun searchObject_returnsTranscriptSpokenTextStatusAndAudio() {
        val response = client.searchObject("contract-${UUID.randomUUID()}", audio, image).successValue()

        assertEquals(TRANSCRIPT, response.userQuery)
        assertEquals(SEARCH_ANSWER, response.textResponse)
        assertEquals("found", response.navigationStatus)
        assertScenarioAudio(response)
    }

    @Test
    fun describeEnvironment_returnsSpokenTextStatusAndAudio() {
        val response = client.describeEnvironment(image).successValue()

        assertEquals(ENVIRONMENT_ANSWER, response.textResponse)
        assertNull("environment answers carry no transcript", response.userQuery)
        assertEquals("environment_described", response.navigationStatus)
        assertScenarioAudio(response)
    }

    @Test
    fun sos_activateStatusDeactivateRoundTrip() {
        val deviceId = "contract-${UUID.randomUUID()}"
        val fix = GeoPoint(latitude = 28.6139, longitude = 77.209, accuracy = 4.5f)

        val activation = client.activateSos(deviceId, fix, trigger = "button", message = "Contract test SOS")
            .successValue()
        assertNotNull(UUID.fromString(activation.sosId))
        assertEquals(2, activation.alertsSent)
        assertEquals("Emergency contacts notified successfully", activation.message)

        val active = client.sosStatus(activation.sosId).successValue()
        assertTrue(active.active)
        val activatedAt = active.activatedAt ?: throw AssertionError("status should carry activatedAt")
        Instant.parse(activatedAt) // ISO-8601 from the backend
        assertEquals(fix, active.location)
        assertEquals(EXPECTED_CONTACTS, active.contactsNotified)
        assertEquals(2, active.alertsSent)

        val deactivation = client.deactivateSos(activation.sosId, deviceId).successValue()
        assertEquals("SOS emergency alert deactivated", deactivation.message)

        val resolved = client.sosStatus(activation.sosId).successValue()
        assertFalse(resolved.active)
        assertEquals(activatedAt, resolved.activatedAt)
        assertEquals(EXPECTED_CONTACTS, resolved.contactsNotified)
    }

    @Test
    fun sos_withoutLocation_reportsNoLocation() {
        val deviceId = "contract-${UUID.randomUUID()}"
        val activation = client.activateSos(deviceId, location = null, trigger = "button", message = "No fix")
            .successValue()

        val status = client.sosStatus(activation.sosId).successValue()
        assertTrue(status.active)
        assertNull(status.location)

        client.deactivateSos(activation.sosId, deviceId).successValue()
    }

    @Test
    fun searchObject_rejectedRequest_failsWithTheBackendsMessage() {
        // The backend rejects a blank sessionId with 400 before any AI call.
        val failure = client.searchObject(" ", audio, image).failure()

        assertEquals(400, failure.statusCode)
        assertTrue("message should carry the backend's text: ${failure.message}",
            failure.message.contains("sessionId is required"))
        assertHumanReadable(failure.message)
    }

    @Test
    fun sosStatus_unknownId_failsWith404AndTheBackendsMessage() {
        val unknown = UUID.randomUUID().toString()
        val failure = client.sosStatus(unknown).failure()

        assertEquals(404, failure.statusCode)
        assertTrue("message should carry the backend's text: ${failure.message}",
            failure.message.contains("No SOS alert found with ID: $unknown"))
        assertHumanReadable(failure.message)
    }

    private fun assertScenarioAudio(response: NavigationResponse) {
        if (scenario == "A") {
            assertArrayEquals("MP3 bytes from the stubbed ElevenLabs", FAKE_MP3, response.audioBytes)
        } else {
            assertNull("TTS failed, so the JSON fallback carries no audio", response.audioBytes)
        }
    }

    private fun assertHumanReadable(message: String) {
        for (raw in listOf("Exception", "\tat ", "{", "}", "\"success\"")) {
            assertFalse("message looks like a raw exception or JSON: $message", message.contains(raw))
        }
    }

    private fun <T> ApiResult<T>.successValue(): T = when (this) {
        is ApiResult.Success -> value
        is ApiResult.Failure -> throw AssertionError("expected success, got failure: $message (status $statusCode)")
    }

    private fun <T> ApiResult<T>.failure(): ApiResult.Failure = when (this) {
        is ApiResult.Success -> throw AssertionError("expected failure, got success: $value")
        is ApiResult.Failure -> this
    }

    /** A real 16x16 JPEG, encoded by the platform's Bitmap.compress. */
    private fun writeJpeg(file: File): File {
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(200, 120, 40)) }
        file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it)) }
        val bytes = file.readBytes()
        assertTrue("not a JPEG (no SOI marker)", bytes.size > 4 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte())
        assertTrue("not a JPEG (no EOI marker)", bytes[bytes.size - 2] == 0xFF.toByte() && bytes[bytes.size - 1] == 0xD9.toByte())
        return file
    }

    private companion object {
        const val TRANSCRIPT = "where are my keys"

        // Non-ASCII (e acute, em dash) and '+' prove the X-Response-Text header is URL-decoded.
        const val SEARCH_ANSWER = "Your keys are on the café table — 2+ steps to your left."
        const val ENVIRONMENT_ANSWER = "Hallway ahead is clear — a café chair + table sit on your right."

        val FAKE_MP3 = byteArrayOf(
            0x49, 0x44, 0x33, 0x04, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64, 0x00, 0x2A,
        )

        /** An MP4 "ftyp" box for an M4A file: enough for a placeholder, sent as audio/mp4. */
        val M4A_PLACEHOLDER = byteArrayOf(
            0x00, 0x00, 0x00, 0x18, 0x66, 0x74, 0x79, 0x70, // size 24, "ftyp"
            0x4D, 0x34, 0x41, 0x20, 0x00, 0x00, 0x00, 0x00, // "M4A ", minor version 0
            0x4D, 0x34, 0x41, 0x20, 0x6D, 0x70, 0x34, 0x32, // compatible: "M4A ", "mp42"
        )

        val EXPECTED_CONTACTS = listOf(
            ContactNotified(name = "Primary Emergency Contact", method = "sms", status = "delivered"),
            ContactNotified(name = "Secondary Emergency Contact", method = "sms", status = "delivered"),
        )
    }
}
