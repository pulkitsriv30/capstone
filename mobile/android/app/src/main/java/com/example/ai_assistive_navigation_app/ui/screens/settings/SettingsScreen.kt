package com.example.ai_assistive_navigation_app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ai_assistive_navigation_app.R
import com.example.ai_assistive_navigation_app.data.AppSettings
import com.example.ai_assistive_navigation_app.data.ConnectionStatus
import com.example.ai_assistive_navigation_app.data.HealthInfo
import com.example.ai_assistive_navigation_app.data.SettingsUiState
import com.example.ai_assistive_navigation_app.network.NavigationApiClient
import com.example.ai_assistive_navigation_app.ui.components.ConnectionPill
import com.example.ai_assistive_navigation_app.ui.components.InfoCard
import com.example.ai_assistive_navigation_app.ui.components.Scene
import com.example.ai_assistive_navigation_app.ui.components.SceneArt
import com.example.ai_assistive_navigation_app.ui.theme.AppTheme
import com.example.ai_assistive_navigation_app.ui.theme.AssistiveTheme
import com.example.ai_assistive_navigation_app.ui.theme.BottomBarClearance
import com.example.ai_assistive_navigation_app.ui.theme.MinTouchTarget
import com.example.ai_assistive_navigation_app.ui.theme.Radii
import com.example.ai_assistive_navigation_app.ui.theme.Spacing
import kotlin.math.roundToInt

private const val MIN_SPEECH_RATE = 0.5f
private const val MAX_SPEECH_RATE = 2.0f

// 0.1x increments from 0.5x to 2.0x: 16 positions, 14 of them between the two ends.
private const val SPEECH_RATE_STEPS = 14

private val UrlSchemes = listOf("http://", "https://")

private val IconBadgeSize = 40.dp
private val SmallIconSize = 18.dp
private val AboutArtHeight = 120.dp

/**
 * Profile, server, voice and feedback preferences.
 *
 * The text fields show their own text while being edited, because saved settings come back
 * asynchronously and would otherwise overwrite what is being typed.
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onBackendUrlChange: (String) -> Unit,
    onUserNameChange: (String) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onUseServerVoiceChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onCheckConnection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.colors.background)
            // Content scrolls below the status bar rather than underneath its icons.
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(
                start = Spacing.xl,
                top = Spacing.lg,
                end = Spacing.xl,
                // The shell floats the bottom bar above the navigation bar.
                bottom = BottomBarClearance + navigationBarBottom,
            ),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        SettingsHeader()
        ProfileCard(userName = state.settings.userName, onUserNameChange = onUserNameChange)
        ServerCard(
            backendUrl = state.settings.backendUrl,
            connection = state.connection,
            health = state.health,
            onBackendUrlChange = onBackendUrlChange,
            onCheckConnection = onCheckConnection,
        )
        VoiceCard(
            speechRate = state.settings.speechRate,
            useServerVoice = state.settings.useServerVoice,
            onSpeechRateChange = onSpeechRateChange,
            onUseServerVoiceChange = onUseServerVoiceChange,
        )
        FeedbackCard(
            hapticsEnabled = state.settings.hapticsEnabled,
            onHapticsChange = onHapticsChange,
        )
        AboutCard()
    }
}

@Composable
private fun SettingsHeader() {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.displaySmall,
            color = AppTheme.colors.ink,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Your name, server connection, voice and feedback.",
            style = MaterialTheme.typography.bodyLarge,
            color = AppTheme.colors.inkMuted,
        )
    }
}

/** An [InfoCard] whose title is a TalkBack heading, so each section can be jumped to directly. */
@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit,
) {
    InfoCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(IconBadgeSize)
                        .background(color = AppTheme.colors.accentSoft, shape = CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = AppTheme.colors.ink)
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = AppTheme.colors.ink,
                    modifier = Modifier.semantics { heading() },
                )
            }
            content()
        }
    }
}

@Composable
private fun ProfileCard(userName: String, onUserNameChange: (String) -> Unit) {
    SettingsCard(title = "Profile", icon = Icons.Rounded.Person) {
        Text(
            text = "Optional. Used to greet you on the Home screen.",
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.inkMuted,
        )
        NameField(storedName = userName, onNameChange = onUserNameChange)
    }
}

/**
 * Saved on every keystroke. Storage echoes each keystroke back a moment later, so once typed in
 * the field keeps its own text: it is never behind storage, while a late echo would be.
 */
@Composable
private fun NameField(storedName: String, onNameChange: (String) -> Unit) {
    var text by remember { mutableStateOf(storedName) }
    var edited by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    // Until the first keystroke, show what is saved, including a name that loads late.
    LaunchedEffect(storedName) {
        if (!edited) text = storedName
    }

    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            edited = true
            onNameChange(it)
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(text = "Your name") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        shape = RoundedCornerShape(Radii.sm),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AppTheme.colors.ink,
            focusedLabelColor = AppTheme.colors.ink,
            cursorColor = AppTheme.colors.ink,
        ),
    )
}

@Composable
private fun ServerCard(
    backendUrl: String,
    connection: ConnectionStatus,
    health: HealthInfo?,
    onBackendUrlChange: (String) -> Unit,
    onCheckConnection: () -> Unit,
) {
    SettingsCard(title = "Server", icon = Icons.Rounded.Dns) {
        BackendUrlField(storedUrl = backendUrl, onCommit = onBackendUrlChange)
        Text(
            text = "Phone plugged in by USB: run adb reverse tcp:3000 tcp:3000 on your computer, " +
                "then use http://localhost:3000. On the same Wi-Fi: use your computer's LAN IP " +
                "address, for example http://192.168.1.20:3000.",
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.inkMuted,
        )
        ConnectionStatusLine(connection = connection)
        CheckConnectionButton(
            checking = connection == ConnectionStatus.CHECKING,
            onClick = onCheckConnection,
        )
        if (health != null) HealthDetails(health = health)
    }
}

/**
 * Saved only when editing ends (Done, focus loss or leaving the screen), never per keystroke, so
 * a half-typed address is never handed to the network client.
 */
@Composable
private fun BackendUrlField(storedUrl: String, onCommit: (String) -> Unit) {
    var text by remember { mutableStateOf(storedUrl) }
    // Typing not saved yet. Saved values never replace it, so an address that loads late can't
    // wipe an edit, and an untouched field never writes a stale address back.
    var edited by remember { mutableStateOf(false) }
    var urlError by remember { mutableStateOf<String?>(null) }
    val currentStoredUrl by rememberUpdatedState(storedUrl)
    val currentOnCommit by rememberUpdatedState(onCommit)
    val focusManager = LocalFocusManager.current

    // A saved value arriving with no unsaved typing: the first load, or the echo of a commit.
    LaunchedEffect(storedUrl) {
        if (!edited) text = storedUrl
    }

    fun commit() {
        if (!edited) return
        val candidate = text.trim()
        val problem = backendUrlProblem(candidate)
        urlError = problem
        if (problem != null) return
        text = candidate
        edited = false
        if (candidate != currentStoredUrl) currentOnCommit(candidate)
    }

    // Leaving the screen mid-edit may dispose the field without a focus-change callback. A
    // commit clears the edited flag, so the edit is saved once whichever way editing ends.
    DisposableEffect(Unit) {
        onDispose { commit() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                edited = true
                urlError = null
            },
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focus -> if (!focus.isFocused) commit() }
                .semantics {
                    val message = urlError
                    if (message != null) error(message)
                },
            label = { Text(text = "Backend address") },
            singleLine = true,
            isError = urlError != null,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            shape = RoundedCornerShape(Radii.sm),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AppTheme.colors.ink,
                focusedLabelColor = AppTheme.colors.ink,
                cursorColor = AppTheme.colors.ink,
            ),
        )
        FieldMessage(
            errorMessage = urlError,
            hint = "Saved when you press Done or leave the field.",
        )
    }
}

/**
 * The hint and the error share one text node, so TalkBack announces the error when it replaces
 * the hint. It is a live region only while showing an error, which keeps typing quiet.
 */
@Composable
private fun FieldMessage(errorMessage: String?, hint: String) {
    Row(
        modifier = Modifier.padding(horizontal = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
    ) {
        if (errorMessage != null) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = AppTheme.colors.danger,
                modifier = Modifier.size(SmallIconSize),
            )
        }
        Text(
            text = errorMessage ?: hint,
            style = MaterialTheme.typography.bodyMedium,
            color = if (errorMessage != null) AppTheme.colors.danger else AppTheme.colors.inkMuted,
            modifier = Modifier.semantics {
                if (errorMessage != null) liveRegion = LiveRegionMode.Assertive
            },
        )
    }
}

/** Why [url] can't be used as the backend address, or null when it can. */
private fun backendUrlProblem(url: String): String? {
    val scheme = UrlSchemes.firstOrNull { url.startsWith(it, ignoreCase = true) }
    return when {
        url.isEmpty() -> "Enter the server address, for example http://192.168.1.20:3000."
        scheme == null -> "Start the address with http:// or https://."
        url.length == scheme.length -> "Add the computer's address after $scheme."
        url.any { it.isWhitespace() } -> "Remove the spaces from the address."
        // What the ViewModel saves; anything it rejects must be reported here, where it is announced.
        NavigationApiClient.normalizeBaseUrl(url) == null ->
            "That isn't a valid server address. Check it, for example http://192.168.1.20:3000."
        else -> null
    }
}

@Composable
private fun ConnectionStatusLine(connection: ConnectionStatus) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        // The sentence below says the same in words and is announced when it changes, so the
        // pill is hidden from TalkBack to avoid hearing the status twice.
        ConnectionPill(status = connection, modifier = Modifier.clearAndSetSemantics {})
        Text(
            text = connectionSentence(connection),
            style = MaterialTheme.typography.bodyLarge,
            color = AppTheme.colors.ink,
            modifier = Modifier.semantics {
                liveRegion = if (connection == ConnectionStatus.OFFLINE) {
                    LiveRegionMode.Assertive
                } else {
                    LiveRegionMode.Polite
                }
            },
        )
    }
}

private fun connectionSentence(connection: ConnectionStatus): String = when (connection) {
    ConnectionStatus.UNKNOWN -> "The connection hasn't been checked yet."
    ConnectionStatus.CHECKING -> "Checking the server…"
    ConnectionStatus.ONLINE -> "Connected to the server."
    ConnectionStatus.OFFLINE ->
        "Can't reach the server. Check the address and that the backend is running."
}

@Composable
private fun CheckConnectionButton(checking: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !checking,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget),
        colors = ButtonDefaults.buttonColors(
            containerColor = AppTheme.colors.accent,
            contentColor = AppTheme.colors.onAccent,
            // Kept legible while checking, because the label is the progress message.
            disabledContainerColor = AppTheme.colors.accentSoft,
            disabledContentColor = AppTheme.colors.ink,
        ),
    ) {
        if (checking) {
            CircularProgressIndicator(
                // The label and the status sentence already say it is checking.
                modifier = Modifier
                    .size(SmallIconSize)
                    .clearAndSetSemantics {},
                color = LocalContentColor.current,
                strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(Spacing.xs))
            Text(text = "Checking…", style = MaterialTheme.typography.labelLarge)
        } else {
            Icon(imageVector = Icons.Rounded.NetworkCheck, contentDescription = null)
            Spacer(modifier = Modifier.width(Spacing.xs))
            Text(text = "Check connection", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun HealthDetails(health: HealthInfo) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        HorizontalDivider(color = AppTheme.colors.outline)
        HealthRow(
            label = "Backend",
            value = health.message.ifBlank { if (health.ok) "Running" else "Not responding" },
            signal = if (health.ok) Signal.GOOD else Signal.BAD,
        )
        HealthRow(
            label = "Gemini vision",
            value = configuredLabel(health.geminiConfigured),
            signal = configuredSignal(health.geminiConfigured),
        )
        HealthRow(
            label = "ElevenLabs voice",
            value = configuredLabel(health.elevenlabsConfigured),
            signal = configuredSignal(health.elevenlabsConfigured),
        )
        health.latencyMs?.let { latency ->
            HealthRow(label = "Response time", value = "$latency ms", signal = null)
        }
    }
}

@Composable
private fun HealthRow(label: String, value: String, signal: Signal?) {
    Row(
        // Read as one "label, value" pair.
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.inkMuted,
            modifier = Modifier.weight(1f),
        )
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(start = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            if (signal != null) {
                Icon(
                    imageVector = signal.icon,
                    contentDescription = null,
                    tint = signal.tint(),
                    modifier = Modifier.size(SmallIconSize),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = AppTheme.colors.ink,
                textAlign = TextAlign.End,
            )
        }
    }
}

/** A health check result; the icon and the value text carry it, never the colour alone. */
private enum class Signal(val icon: ImageVector) {
    GOOD(Icons.Rounded.CheckCircle),
    BAD(Icons.Rounded.Cancel),
    UNKNOWN(Icons.Rounded.RemoveCircleOutline),
}

@Composable
private fun Signal.tint(): Color = when (this) {
    Signal.GOOD -> AppTheme.colors.success
    Signal.BAD -> AppTheme.colors.danger
    Signal.UNKNOWN -> AppTheme.colors.inkMuted
}

private fun configuredLabel(configured: Boolean?): String = when (configured) {
    true -> "Configured"
    false -> "Not configured"
    null -> "Not reported"
}

private fun configuredSignal(configured: Boolean?): Signal = when (configured) {
    true -> Signal.GOOD
    false -> Signal.BAD
    null -> Signal.UNKNOWN
}

@Composable
private fun VoiceCard(
    speechRate: Float,
    useServerVoice: Boolean,
    onSpeechRateChange: (Float) -> Unit,
    onUseServerVoiceChange: (Boolean) -> Unit,
) {
    SettingsCard(title = "Voice", icon = Icons.Rounded.RecordVoiceOver) {
        SpeechRateSetting(storedRate = speechRate, onRateChange = onSpeechRateChange)
        HorizontalDivider(color = AppTheme.colors.outline)
        SwitchRow(
            title = "Use natural server voice",
            description = "Plays the natural ElevenLabs voice when the server sends one. When off, " +
                "this phone's built-in voice reads every answer.",
            checked = useServerVoice,
            onCheckedChange = onUseServerVoiceChange,
        )
    }
}

@Composable
private fun SpeechRateSetting(storedRate: Float, onRateChange: (Float) -> Unit) {
    // Local while dragging so storage is written once per gesture, not on every frame.
    var rate by remember(storedRate) { mutableFloatStateOf(storedRate) }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Row(
            // The slider announces the same label and value itself.
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Speech rate",
                    style = MaterialTheme.typography.titleMedium,
                    color = AppTheme.colors.ink,
                )
                Text(
                    text = "For this phone's built-in voice",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.inkMuted,
                )
            }
            Text(
                text = formatRate(rate),
                style = MaterialTheme.typography.titleLarge,
                color = AppTheme.colors.ink,
            )
        }
        Slider(
            value = rate,
            onValueChange = { rate = it },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget)
                .semantics {
                    contentDescription = "Speech rate for this phone's built-in voice"
                    // Without this TalkBack reads the position as a percentage.
                    stateDescription = spokenRate(rate)
                },
            valueRange = MIN_SPEECH_RATE..MAX_SPEECH_RATE,
            steps = SPEECH_RATE_STEPS,
            onValueChangeFinished = { onRateChange(roundToTenth(rate)) },
            colors = SliderDefaults.colors(
                thumbColor = AppTheme.colors.accent,
                activeTrackColor = AppTheme.colors.accent,
                inactiveTrackColor = AppTheme.colors.accentSoft,
            ),
        )
    }
}

// Snapping to steps leaves float error such as 1.3000001.
private fun roundToTenth(value: Float): Float = (value * 10f).roundToInt() / 10f

private fun formatRate(rate: Float): String = "%.1fx".format(rate)

private fun spokenRate(rate: Float): String = "%.1f times normal speed".format(rate)

@Composable
private fun FeedbackCard(hapticsEnabled: Boolean, onHapticsChange: (Boolean) -> Unit) {
    SettingsCard(title = "Feedback", icon = Icons.Rounded.Vibration) {
        SwitchRow(
            title = "Vibration",
            description = "Short vibrations that confirm what the app is doing.",
            checked = hapticsEnabled,
            onCheckedChange = onHapticsChange,
        )
    }
}

/** The whole row is the switch: one TalkBack stop and one large touch target. */
@Composable
private fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clip(RoundedCornerShape(Radii.sm))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = AppTheme.colors.ink,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.colors.inkMuted,
            )
        }
        Switch(
            checked = checked,
            // Display only: the row handles input.
            onCheckedChange = null,
            // The check mark tells on from off without relying on colour.
            thumbContent = if (checked) {
                {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                }
            } else {
                null
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = AppTheme.colors.onAccent,
                checkedTrackColor = AppTheme.colors.accent,
                checkedIconColor = AppTheme.colors.accent,
                uncheckedThumbColor = AppTheme.colors.inkMuted,
                uncheckedTrackColor = AppTheme.colors.surfaceRaised,
                uncheckedBorderColor = AppTheme.colors.inkMuted,
            ),
        )
    }
}

@Composable
private fun AboutCard() {
    SettingsCard(title = "About", icon = Icons.Rounded.Info) {
        SceneArt(
            scene = Scene.COASTAL_DUSK,
            modifier = Modifier
                .fillMaxWidth()
                .height(AboutArtHeight)
                .clip(RoundedCornerShape(Radii.md)),
        )
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            color = AppTheme.colors.ink,
        )
        Text(
            text = "A voice-first guide for blind and low-vision people. Hold to ask about what " +
                "your camera sees, or tap Describe to hear what's around you.",
            style = MaterialTheme.typography.bodyLarge,
            color = AppTheme.colors.inkMuted,
        )
    }
}

@Preview(name = "Settings - online", showBackground = true, heightDp = 2000)
@Composable
private fun SettingsScreenOnlinePreview() {
    AssistiveTheme(darkTheme = false) {
        SettingsScreen(
            state = SettingsUiState(
                settings = AppSettings(userName = "Asha", speechRate = 1.2f),
                connection = ConnectionStatus.ONLINE,
                health = HealthInfo(
                    ok = true,
                    message = "Backend is running",
                    geminiConfigured = true,
                    elevenlabsConfigured = false,
                    latencyMs = 84,
                ),
            ),
            onBackendUrlChange = {},
            onUserNameChange = {},
            onSpeechRateChange = {},
            onUseServerVoiceChange = {},
            onHapticsChange = {},
            onCheckConnection = {},
        )
    }
}

@Preview(name = "Settings - checking, dark", showBackground = true, heightDp = 2000)
@Composable
private fun SettingsScreenCheckingDarkPreview() {
    AssistiveTheme(darkTheme = true) {
        SettingsScreen(
            state = SettingsUiState(
                settings = AppSettings(useServerVoice = false, hapticsEnabled = false),
                connection = ConnectionStatus.CHECKING,
            ),
            onBackendUrlChange = {},
            onUserNameChange = {},
            onSpeechRateChange = {},
            onUseServerVoiceChange = {},
            onHapticsChange = {},
            onCheckConnection = {},
        )
    }
}

@Preview(name = "Settings - offline", showBackground = true, heightDp = 2000)
@Composable
private fun SettingsScreenOfflinePreview() {
    AssistiveTheme(darkTheme = false) {
        SettingsScreen(
            state = SettingsUiState(
                settings = AppSettings(backendUrl = "http://192.168.1.20:3000"),
                connection = ConnectionStatus.OFFLINE,
                health = HealthInfo(
                    ok = false,
                    message = "Failed to connect to /192.168.1.20:3000",
                    geminiConfigured = null,
                    elevenlabsConfigured = null,
                    latencyMs = null,
                ),
            ),
            onBackendUrlChange = {},
            onUserNameChange = {},
            onSpeechRateChange = {},
            onUseServerVoiceChange = {},
            onHapticsChange = {},
            onCheckConnection = {},
        )
    }
}
