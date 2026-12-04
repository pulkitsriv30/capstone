package com.example.ai_assistive_navigation_app.ui

import androidx.camera.core.Preview
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai_assistive_navigation_app.R
import com.example.ai_assistive_navigation_app.ui.components.BottomNavItem
import com.example.ai_assistive_navigation_app.ui.components.PillBottomBar
import com.example.ai_assistive_navigation_app.ui.screens.assist.LiveAssistScreen
import com.example.ai_assistive_navigation_app.ui.screens.history.HistoryScreen
import com.example.ai_assistive_navigation_app.ui.screens.home.HomeScreen
import com.example.ai_assistive_navigation_app.ui.screens.settings.SettingsScreen
import com.example.ai_assistive_navigation_app.ui.screens.sos.SosScreen
import com.example.ai_assistive_navigation_app.ui.theme.AppTheme
import com.example.ai_assistive_navigation_app.ui.viewmodel.AssistViewModel
import com.example.ai_assistive_navigation_app.ui.viewmodel.HistoryViewModel
import com.example.ai_assistive_navigation_app.ui.viewmodel.SettingsViewModel
import com.example.ai_assistive_navigation_app.ui.viewmodel.SosViewModel

private const val CROSSFADE_MILLIS = 300
private const val RECENT_ENTRY_COUNT = 3

/**
 * The app shell: every route in one [NavHost], with the floating [PillBottomBar] drawn over it.
 *
 * The ViewModels are activity-scoped and passed in, so every route shares the same instances.
 * Permission requests are delegated to the activity, which owns the launchers.
 */
@Composable
fun AppRoot(
    assistViewModel: AssistViewModel,
    historyViewModel: HistoryViewModel,
    sosViewModel: SosViewModel,
    settingsViewModel: SettingsViewModel,
    onRequestAssistPermissions: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.colors.background),
    ) {
        AppNavHost(
            navController = navController,
            assistViewModel = assistViewModel,
            historyViewModel = historyViewModel,
            sosViewModel = sosViewModel,
            settingsViewModel = settingsViewModel,
            onRequestAssistPermissions = onRequestAssistPermissions,
            onRequestLocationPermission = onRequestLocationPermission,
        )
        AnimatedVisibility(
            // Live Assist is a full-screen camera view with its own back control. The route is
            // null until the graph is set, and waiting for it keeps the bar from flashing there
            // after a configuration change.
            visible = currentRoute != null && currentRoute != Routes.ASSIST,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding(),
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
            PillBottomBar(
                items = bottomNavItems(),
                selectedRoute = currentRoute,
                onSelect = { route -> navController.navigateToTab(route) },
            )
        }
    }
}

@Composable
private fun AppNavHost(
    navController: NavHostController,
    assistViewModel: AssistViewModel,
    historyViewModel: HistoryViewModel,
    sosViewModel: SosViewModel,
    settingsViewModel: SettingsViewModel,
    onRequestAssistPermissions: () -> Unit,
    onRequestLocationPermission: () -> Unit,
) {
    val assistActions = remember(assistViewModel, onRequestAssistPermissions) {
        AssistActions(assistViewModel, onRequestAssistPermissions)
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = Modifier.fillMaxSize(),
        enterTransition = { fadeIn(animationSpec = tween(CROSSFADE_MILLIS)) },
        exitTransition = { fadeOut(animationSpec = tween(CROSSFADE_MILLIS)) },
    ) {
        composable(Routes.HOME) {
            val assist by assistViewModel.uiState.collectAsStateWithLifecycle()
            val settings by settingsViewModel.uiState.collectAsStateWithLifecycle()
            val history by historyViewModel.uiState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current
            val isCurrent =
                navController.currentBackStackEntryAsState().value?.destination?.route == Routes.HOME

            // Capture-only binding to Home's lifecycle, so hold-to-talk and Describe work without a
            // preview. Live Assist hides the bar and every tab pops back to Home, so leaving Live
            // Assist always makes Home current again, and re-binding then replaces its preview
            // binding. Home is already composed during a predictive back gesture on Live Assist,
            // which the user may still cancel, so it binds only once it is current.
            LaunchedEffect(lifecycleOwner, assist.permissionsGranted, isCurrent) {
                if (assist.permissionsGranted && isCurrent) {
                    assistViewModel.attachCamera(lifecycleOwner, null)
                }
            }

            HomeScreen(
                assist = assist,
                settings = settings.settings,
                connection = settings.connection,
                recent = history.entries.take(RECENT_ENTRY_COUNT),
                onHoldStart = assistActions::holdStart,
                onHoldEnd = assistActions::holdEnd,
                onDescribe = assistActions::describe,
                onOpenLiveAssist = { navController.navigateToTab(Routes.ASSIST) },
                onOpenHistory = { navController.navigateToTab(Routes.HISTORY) },
                onOpenSos = { navController.navigateToTab(Routes.SOS) },
                onOpenSettings = { navController.navigateToTab(Routes.SETTINGS) },
                onReplayLast = { assistViewModel.replayLast() },
                onReplayEntry = { entry -> historyViewModel.replay(entry) },
                onDismissError = { assistViewModel.dismissError() },
            )
        }

        composable(Routes.ASSIST) {
            val assist by assistViewModel.uiState.collectAsStateWithLifecycle()
            var previewTarget by remember { mutableStateOf<PreviewTarget?>(null) }

            // Like Home, the camera is bound only once it may be used, so permissions granted from
            // this screen (hold-to-talk asks again) still start the preview and capture.
            LaunchedEffect(previewTarget, assist.permissionsGranted) {
                val target = previewTarget
                if (target != null && assist.permissionsGranted) {
                    assistViewModel.attachCamera(target.owner, target.surfaceProvider)
                }
            }

            LiveAssistScreen(
                assist = assist,
                onAttachPreview = { owner, surfaceProvider ->
                    previewTarget = PreviewTarget(owner, surfaceProvider)
                },
                onHoldStart = assistActions::holdStart,
                onHoldEnd = assistActions::holdEnd,
                onDescribe = assistActions::describe,
                onReplayLast = { assistViewModel.replayLast() },
                onStopSpeaking = { assistViewModel.stopSpeaking() },
                onDismissError = { assistViewModel.dismissError() },
                // Pops only Live Assist: a second activation during the exit fade finds it gone
                // and does nothing, instead of popping Home and leaving an empty screen.
                onBack = { navController.popBackStack(Routes.ASSIST, inclusive = true) },
            )
        }

        composable(Routes.HISTORY) {
            val history by historyViewModel.uiState.collectAsStateWithLifecycle()
            HistoryScreen(
                state = history,
                onReplay = { entry -> historyViewModel.replay(entry) },
                onDelete = { id -> historyViewModel.delete(id) },
                onClearAll = { historyViewModel.clearAll() },
            )
        }

        composable(Routes.SOS) {
            val sos by sosViewModel.uiState.collectAsStateWithLifecycle()
            SosScreen(
                state = sos,
                onActivate = { sosViewModel.activate() },
                onCancel = { sosViewModel.cancel() },
                onRequestLocationPermission = onRequestLocationPermission,
                onRefresh = { sosViewModel.refreshStatus() },
            )
        }

        composable(Routes.SETTINGS) {
            val settings by settingsViewModel.uiState.collectAsStateWithLifecycle()
            SettingsScreen(
                state = settings,
                onBackendUrlChange = { url -> settingsViewModel.setBackendUrl(url) },
                onUserNameChange = { name -> settingsViewModel.setUserName(name) },
                onSpeechRateChange = { rate -> settingsViewModel.setSpeechRate(rate) },
                onUseServerVoiceChange = { enabled -> settingsViewModel.setUseServerVoice(enabled) },
                onHapticsChange = { enabled -> settingsViewModel.setHapticsEnabled(enabled) },
                onCheckConnection = { settingsViewModel.checkConnection() },
            )
        }
    }
}

/** The surface Live Assist's camera preview draws on, and the lifecycle it belongs to. */
private data class PreviewTarget(
    val owner: LifecycleOwner,
    val surfaceProvider: Preview.SurfaceProvider,
)

/**
 * Camera and microphone actions shared by Home and Live Assist. Without both permissions they ask
 * for them again instead of reaching the ViewModel, which is what makes the request repeatable.
 */
private class AssistActions(
    private val viewModel: AssistViewModel,
    private val requestPermissions: () -> Unit,
) {
    // Read at call time: the hold gesture may hold on to these callbacks across recompositions.
    private val permissionsGranted: Boolean
        get() = viewModel.uiState.value.permissionsGranted

    fun holdStart() {
        if (permissionsGranted) viewModel.startListening() else requestPermissions()
    }

    // Without the permissions the press started nothing, so there is nothing to stop.
    fun holdEnd() {
        if (permissionsGranted) viewModel.stopListeningAndAsk()
    }

    fun describe() {
        if (permissionsGranted) viewModel.describeEnvironment() else requestPermissions()
    }
}

/** Tab navigation: one entry per tab above Home, each tab's state saved and restored. */
private fun NavController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun bottomNavItems(): List<BottomNavItem> = listOf(
    BottomNavItem(Routes.HOME, stringResource(R.string.nav_home), Icons.Rounded.Home),
    BottomNavItem(Routes.ASSIST, stringResource(R.string.nav_assist), Icons.Rounded.CameraAlt),
    BottomNavItem(Routes.HISTORY, stringResource(R.string.nav_history), Icons.Rounded.History),
    BottomNavItem(Routes.SOS, stringResource(R.string.nav_sos), Icons.Rounded.Warning),
    BottomNavItem(Routes.SETTINGS, stringResource(R.string.nav_settings), Icons.Rounded.Settings),
)
