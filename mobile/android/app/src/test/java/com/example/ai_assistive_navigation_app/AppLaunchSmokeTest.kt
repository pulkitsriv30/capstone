package com.example.ai_assistive_navigation_app

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Grants camera and microphone before the activity launches, for the test it annotates. */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class GrantCameraAndMic

/**
 * Launches the real MainActivity, so AssistiveApp -> AppContainer -> ViewModels -> NavHost ->
 * screens all run together, and drives the app the way a first-time user would.
 *
 * No backend runs during the test: the default address http://localhost:3000 is unreachable, so
 * the launch health check has to end OFFLINE rather than crash.
 *
 * Robolectric limits handled here, not app defects: there is no camera hardware (CameraX cannot
 * find a back camera), and no system permission dialog, so a permission answer is delivered by
 * calling onRequestPermissionsResult directly.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w393dp-h852dp-xxhdpi")
class AppLaunchSmokeTest {

    private val permissionRule = TestRule { base, description ->
        object : Statement() {
            override fun evaluate() {
                if (description.getAnnotation(GrantCameraAndMic::class.java) != null) {
                    shadowOf(ApplicationProvider.getApplicationContext<AssistiveApp>())
                        .grantPermissions(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                }
                base.evaluate()
            }
        }
    }

    private val compose = createAndroidComposeRule<MainActivity>()

    // The grant has to be in place before the compose rule launches the activity.
    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(permissionRule).around(compose)

    // ---- helpers ----

    private fun tab(label: String) = compose.onNode(
        hasContentDescription(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab),
    )

    private fun heading(text: String) = compose.onNode(
        hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading),
    )

    private fun string(id: Int): String = compose.activity.getString(id)

    private fun exists(matcher: SemanticsMatcher): Boolean =
        compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(matcher: SemanticsMatcher, timeoutMillis: Long = TIMEOUT_MS) {
        compose.waitUntil(timeoutMillis) { exists(matcher) }
    }

    private fun homeShown() {
        heading("What would you like to know?").assertIsDisplayed()
    }

    private fun savedBackendUrl(): String = runBlocking {
        ApplicationProvider.getApplicationContext<AssistiveApp>().container.settingsRepository.current().backendUrl
    }

    // ---- 1. Permissions denied (the default) ----

    @Test
    fun launch_withoutPermissions_showsHomeAndPermissionPanel() {
        compose.waitForIdle()
        homeShown()
        heading("Camera and microphone needed").assertIsDisplayed()
        compose.onNode(hasText("Allow access")).assertExists()
        compose.onNode(hasText("Allow camera and microphone to start")).assertExists()

        // The launch request reached the platform.
        val request = shadowOf(compose.activity).lastRequestedPermission
        assertNotNull("MainActivity should ask for camera and microphone on first launch", request)
        assertTrue(request.requestedPermissions.contains(Manifest.permission.CAMERA))
        assertTrue(request.requestedPermissions.contains(Manifest.permission.RECORD_AUDIO))

        // The user answers "Don't allow" (Robolectric has no permission dialog, so the answer is
        // delivered the way the platform would). The app stays up and keeps the panel.
        compose.runOnUiThread {
            @Suppress("DEPRECATION")
            compose.activity.onRequestPermissionsResult(
                request.requestCode,
                request.requestedPermissions,
                IntArray(request.requestedPermissions.size) { PackageManager.PERMISSION_DENIED },
            )
        }
        compose.waitForIdle()
        homeShown()
        heading("Camera and microphone needed").assertIsDisplayed()

        // The launch health check against the unreachable default backend ends OFFLINE.
        waitFor(hasContentDescription("Assistant offline"))
        println("[smoke] Home after denied permissions:\n" + compose.onRoot().printToString())
    }

    // ---- 2. Tab navigation ----

    @Test
    fun bottomBar_navigatesEveryTab_andLiveAssistBackReturnsHome() {
        compose.waitForIdle()
        homeShown()
        tab(string(R.string.nav_home)).assertIsDisplayed().assertIsSelected()

        tab(string(R.string.nav_history)).performClick()
        compose.waitForIdle()
        heading("History").assertIsDisplayed()
        tab(string(R.string.nav_history)).assertIsSelected()

        tab(string(R.string.nav_sos)).performClick()
        compose.waitForIdle()
        heading("Emergency").assertIsDisplayed()
        tab(string(R.string.nav_sos)).assertIsSelected()

        tab(string(R.string.nav_settings)).performClick()
        compose.waitForIdle()
        heading("Settings").assertIsDisplayed()
        tab(string(R.string.nav_settings)).assertIsSelected()

        tab(string(R.string.nav_home)).performClick()
        compose.waitForIdle()
        homeShown()
        tab(string(R.string.nav_home)).assertIsSelected()

        // Live Assist: full screen, no bottom bar, its own back control.
        tab(string(R.string.nav_assist)).performClick()
        compose.waitForIdle()
        heading("Camera and microphone needed").assertIsDisplayed()
        assertTrue(
            "The bottom bar should be hidden on Live Assist",
            compose.onAllNodes(hasContentDescription(string(R.string.nav_home))).fetchSemanticsNodes().isEmpty(),
        )
        compose.onNode(hasContentDescription("Back")).performClick()
        compose.waitForIdle()
        homeShown()
        tab(string(R.string.nav_home)).assertIsDisplayed().assertIsSelected()
        tab(string(R.string.nav_assist)).assertIsDisplayed()
    }

    // ---- 3. Permissions granted: Home binds the camera ----

    @Test
    @GrantCameraAndMic
    fun launch_withPermissions_bindsCameraOrShowsExplicitError() {
        compose.waitForIdle()
        homeShown()
        // No launch request when both permissions are already granted.
        assertEquals(null, shadowOf(compose.activity).lastRequestedPermission)
        // The permission panel is gone.
        assertTrue(compose.onAllNodes(hasText("Camera and microphone needed")).fetchSemanticsNodes().isEmpty())

        // Robolectric has no camera: binding must end in the error panel, not a crash or a hang.
        waitFor(hasText("Something went wrong", substring = true), CAMERA_TIMEOUT_MS)
        println("[smoke] Home with permissions granted:\n" + compose.onRoot().printToString())
    }

    // ---- 4. Settings: backend address ----

    @Test
    fun settings_backendUrl_rejectsInvalid_andSavesValid() {
        compose.waitForIdle()
        tab(string(R.string.nav_settings)).performClick()
        compose.waitForIdle()
        heading("Settings").assertIsDisplayed()
        val before = savedBackendUrl()

        val field = compose.onNode(hasSetTextAction() and hasText("Backend address"))

        // Invalid: no scheme. Rejected with a visible error, nothing saved.
        commit(field, "not a server")
        compose.onNode(hasText("Start the address with http:// or https://.")).assertIsDisplayed()
        assertEquals(before, savedBackendUrl())

        // Invalid: the right scheme, but not an address the network client can parse.
        commit(field, "http://[::1:3000")
        compose.onNode(hasText("That isn't a valid server address", substring = true)).assertIsDisplayed()
        assertEquals(before, savedBackendUrl())

        // Valid: a closed local port. Saved normalised (no trailing slash), then checked against the
        // new address, and that check ends OFFLINE. The waits are on what the screen shows: under
        // Robolectric, waitUntil only pumps frames (which deliver the focus-loss commit) when its
        // condition reads the compose tree.
        commit(field, "http://127.0.0.1:9/")
        waitFor(hasSetTextAction() and hasText("http://127.0.0.1:9"))
        assertEquals("http://127.0.0.1:9", savedBackendUrl())
        assertTrue(compose.onAllNodes(hasText("That isn't a valid server address", substring = true)).fetchSemanticsNodes().isEmpty())
        waitFor(hasText("Couldn't reach the server at http://127.0.0.1:9", substring = true))
        compose.onNode(hasText("Can't reach the server. Check the address and that the backend is running.")).assertExists()
        println("[smoke] Settings after saving a valid address:\n" + compose.onRoot().printToString())
    }

    /** Types [text] into [field] and presses the keyboard's Done, which ends editing. */
    private fun commit(field: SemanticsNodeInteraction, text: String) {
        field.performClick()
        field.performTextReplacement(text)
        field.performImeAction()
        compose.waitForIdle()
    }

    private companion object {
        const val TIMEOUT_MS = 20_000L
        const val CAMERA_TIMEOUT_MS = 30_000L
    }
}
