package com.example.ai_assistive_navigation_app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.ai_assistive_navigation_app.R
import com.example.ai_assistive_navigation_app.data.AppSettings
import com.example.ai_assistive_navigation_app.data.AssistMode
import com.example.ai_assistive_navigation_app.data.AssistPhase
import com.example.ai_assistive_navigation_app.data.AssistUiState
import com.example.ai_assistive_navigation_app.data.ConnectionStatus
import com.example.ai_assistive_navigation_app.data.ContactNotified
import com.example.ai_assistive_navigation_app.data.GeoPoint
import com.example.ai_assistive_navigation_app.data.HealthInfo
import com.example.ai_assistive_navigation_app.data.HistoryEntry
import com.example.ai_assistive_navigation_app.data.HistoryUiState
import com.example.ai_assistive_navigation_app.data.SettingsUiState
import com.example.ai_assistive_navigation_app.data.SosPhase
import com.example.ai_assistive_navigation_app.data.SosUiState
import com.example.ai_assistive_navigation_app.ui.Routes
import com.example.ai_assistive_navigation_app.ui.components.BottomNavItem
import com.example.ai_assistive_navigation_app.ui.components.PillBottomBar
import com.example.ai_assistive_navigation_app.ui.screens.assist.LiveAssistScreen
import com.example.ai_assistive_navigation_app.ui.screens.history.HistoryScreen
import com.example.ai_assistive_navigation_app.ui.screens.home.HomeScreen
import com.example.ai_assistive_navigation_app.ui.screens.settings.SettingsScreen
import com.example.ai_assistive_navigation_app.ui.screens.sos.SosScreen
import com.example.ai_assistive_navigation_app.ui.theme.AppTheme
import com.example.ai_assistive_navigation_app.ui.theme.AssistiveTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders every screen in representative states to PNG files in app/build/screenshots, so the
 * design can be reviewed without a device. Robolectric has no Google Play services, so text uses
 * the platform sans-serif fallback instead of the downloadable Plus Jakarta Sans.
 *
 * Run: gradlew :app:testDebugUnitTest --tests "*ScreenRenderTest*"
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w393dp-h852dp-xxhdpi")
class ScreenRenderTest {

    @get:Rule
    val compose = createComposeRule()

    private fun render(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { AssistiveTheme(darkTheme = dark) { content() } }
        compose.waitForIdle()
        // captureToImage() waits for a real draw frame, which Robolectric's paused clock never
        // produces; Roborazzi draws the view hierarchy straight into a bitmap instead.
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    /** Draws [screen] under the floating bottom bar, the way AppRoot does. */
    @Composable
    private fun WithBar(selected: String, screen: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize().background(AppTheme.colors.background)) {
            screen()
            PillBottomBar(
                items = listOf(
                    BottomNavItem(Routes.HOME, stringResource(R.string.nav_home), Icons.Rounded.Home),
                    BottomNavItem(Routes.ASSIST, stringResource(R.string.nav_assist), Icons.Rounded.CameraAlt),
                    BottomNavItem(Routes.HISTORY, stringResource(R.string.nav_history), Icons.Rounded.History),
                    BottomNavItem(Routes.SOS, stringResource(R.string.nav_sos), Icons.Rounded.Warning),
                    BottomNavItem(Routes.SETTINGS, stringResource(R.string.nav_settings), Icons.Rounded.Settings),
                ),
                selectedRoute = selected,
                onSelect = {},
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
            )
        }
    }

    // ---- sample data ----

    private val now = System.currentTimeMillis()

    private val entries = listOf(
        HistoryEntry(
            id = "1", timestampMillis = now - 4 * 60_000L, mode = AssistMode.ASK,
            userQuery = "where are my keys",
            response = "Your keys are on the wooden table to your left, about an arm's length away, next to a blue mug.",
            navigationStatus = "found",
        ),
        HistoryEntry(
            id = "2", timestampMillis = now - 55 * 60_000L, mode = AssistMode.DESCRIBE, userQuery = null,
            response = "You are in a hallway. A door is ahead on your right, and a chair partly blocks the path on your left.",
            navigationStatus = "environment_described",
        ),
        HistoryEntry(
            id = "3", timestampMillis = now - 26 * 3_600_000L, mode = AssistMode.ASK,
            userQuery = "is the stove switched off",
            response = "I can't see the stove in this view. Try turning slightly to your right and ask again.",
            navigationStatus = "searching",
        ),
    )

    private val settings = AppSettings(backendUrl = "http://192.168.1.20:3000", userName = "Alex")

    private val answered = AssistUiState(
        phase = AssistPhase.IDLE, lastMode = AssistMode.ASK, lastQuery = "where are my keys",
        lastResponse = entries[0].response, navigationStatus = "found", cameraReady = true, permissionsGranted = true,
    )

    @Composable
    private fun Home(assist: AssistUiState, connection: ConnectionStatus = ConnectionStatus.ONLINE, recent: List<HistoryEntry> = entries) =
        WithBar(Routes.HOME) {
            HomeScreen(
                assist = assist, settings = settings, connection = connection, recent = recent,
                onHoldStart = {}, onHoldEnd = {}, onDescribe = {}, onOpenLiveAssist = {}, onOpenHistory = {},
                onOpenSos = {}, onOpenSettings = {}, onReplayLast = {}, onReplayEntry = {}, onDismissError = {},
            )
        }

    @Composable
    private fun Live(assist: AssistUiState) = LiveAssistScreen(
        assist = assist, onAttachPreview = { _, _ -> }, onHoldStart = {}, onHoldEnd = {}, onDescribe = {},
        onReplayLast = {}, onStopSpeaking = {}, onDismissError = {}, onBack = {},
    )

    @Composable
    private fun History(state: HistoryUiState) = WithBar(Routes.HISTORY) {
        HistoryScreen(state = state, onReplay = {}, onDelete = {}, onClearAll = {})
    }

    @Composable
    private fun Settings(state: SettingsUiState) = WithBar(Routes.SETTINGS) {
        SettingsScreen(
            state = state, onBackendUrlChange = {}, onUserNameChange = {}, onSpeechRateChange = {},
            onUseServerVoiceChange = {}, onHapticsChange = {}, onCheckConnection = {},
        )
    }

    @Composable
    private fun Sos(state: SosUiState) = WithBar(Routes.SOS) {
        SosScreen(state = state, onActivate = {}, onCancel = {}, onRequestLocationPermission = {}, onRefresh = {})
    }

    private val sosActive = SosUiState(
        phase = SosPhase.ACTIVE, sosId = "sos_1733212345", location = GeoPoint(28.61394, 77.20902, 12f), alertsSent = 2,
        contacts = listOf(
            ContactNotified("Mum", "sms", "delivered"),
            ContactNotified("Sam (neighbour)", "sms", "delivered"),
        ),
        activatedAtIso = "2026-12-03T10:42:00.000Z",
        message = "Emergency alert sent to 2 contacts.",
        locationPermissionGranted = true,
    )

    private val health = HealthInfo(ok = true, message = "Server is running", geminiConfigured = true, elevenlabsConfigured = true, latencyMs = 84)

    // ---- Home ----
    @Test fun home_idle() = render("home_idle") { Home(AssistUiState(permissionsGranted = true, cameraReady = true)) }
    @Test fun home_idle_dark() = render("home_idle_dark", dark = true) { Home(AssistUiState(permissionsGranted = true, cameraReady = true)) }
    @Test fun home_listening() = render("home_listening") { Home(AssistUiState(phase = AssistPhase.LISTENING, permissionsGranted = true)) }
    @Test fun home_answered() = render("home_answered") { Home(answered) }
    @Test fun home_answered_dark() = render("home_answered_dark", dark = true) { Home(answered) }
    @Test fun home_error() = render("home_error") {
        Home(AssistUiState(phase = AssistPhase.ERROR, permissionsGranted = true, errorMessage = "Couldn't reach the assistant at http://192.168.1.20:3000. Check that the server is running."), ConnectionStatus.OFFLINE)
    }
    @Test fun home_first_run() = render("home_first_run") { Home(AssistUiState(permissionsGranted = false), ConnectionStatus.UNKNOWN, emptyList()) }

    // ---- Live Assist ----
    @Test fun live_answered() = render("live_answered") { Live(answered) }
    @Test fun live_no_permission() = render("live_no_permission") { Live(AssistUiState(permissionsGranted = false)) }

    // ---- History ----
    @Test fun history_list() = render("history_list") { History(HistoryUiState(entries)) }
    @Test fun history_list_dark() = render("history_list_dark", dark = true) { History(HistoryUiState(entries)) }
    @Test fun history_empty() = render("history_empty") { History(HistoryUiState()) }

    // ---- Settings ----
    @Test fun settings_online() = render("settings_online") { Settings(SettingsUiState(settings, ConnectionStatus.ONLINE, health)) }
    @Test fun settings_dark() = render("settings_dark", dark = true) { Settings(SettingsUiState(settings, ConnectionStatus.ONLINE, health)) }

    // ---- SOS ----
    @Test fun sos_idle() = render("sos_idle") { Sos(SosUiState(locationPermissionGranted = true)) }
    @Test fun sos_needs_location() = render("sos_needs_location") { Sos(SosUiState(locationPermissionGranted = false)) }
    @Test fun sos_active() = render("sos_active") { Sos(sosActive) }
    @Test fun sos_active_dark() = render("sos_active_dark", dark = true) { Sos(sosActive) }
    @Test fun sos_error() = render("sos_error") {
        Sos(SosUiState(phase = SosPhase.ERROR, errorMessage = "Couldn't send the alert: the server did not respond.", locationPermissionGranted = true))
    }

    // ---- Large text (fontScale 2) on a small 360x640dp phone, as many low-vision users run it ----
    @Test @Config(qualifiers = SMALL, fontScale = 2f)
    fun font2_home_answered() = render("font2_home_answered") { Home(answered) }

    @Test @Config(qualifiers = SMALL, fontScale = 2f)
    fun font2_home_error() = render("font2_home_error") {
        Home(AssistUiState(phase = AssistPhase.ERROR, permissionsGranted = true, errorMessage = "Couldn't reach the assistant at http://192.168.1.20:3000. Check that the server is running."), ConnectionStatus.OFFLINE)
    }

    @Test @Config(qualifiers = SMALL, fontScale = 2f)
    fun font2_live_answered() = render("font2_live_answered") { Live(answered) }

    @Test @Config(qualifiers = SMALL, fontScale = 2f)
    fun font2_live_no_permission() = render("font2_live_no_permission") { Live(AssistUiState(permissionsGranted = false)) }

    @Test @Config(qualifiers = SMALL, fontScale = 2f)
    fun font2_history() = render("font2_history") { History(HistoryUiState(entries)) }

    @Test @Config(qualifiers = SMALL, fontScale = 2f)
    fun font2_settings() = render("font2_settings") { Settings(SettingsUiState(settings, ConnectionStatus.ONLINE, health)) }

    @Test @Config(qualifiers = SMALL, fontScale = 2f)
    fun font2_sos_active() = render("font2_sos_active") { Sos(sosActive) }

    private companion object {
        const val SMALL = "w360dp-h640dp-xhdpi"
    }
}
