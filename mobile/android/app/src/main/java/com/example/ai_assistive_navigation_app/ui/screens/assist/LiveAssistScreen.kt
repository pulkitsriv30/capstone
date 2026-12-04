package com.example.ai_assistive_navigation_app.ui.screens.assist

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LifecycleOwner
import com.example.ai_assistive_navigation_app.data.AssistMode
import com.example.ai_assistive_navigation_app.data.AssistPhase
import com.example.ai_assistive_navigation_app.data.AssistUiState
import com.example.ai_assistive_navigation_app.ui.components.GlassSurface
import com.example.ai_assistive_navigation_app.ui.components.MicOrb
import com.example.ai_assistive_navigation_app.ui.components.Scene
import com.example.ai_assistive_navigation_app.ui.components.SceneArt
import com.example.ai_assistive_navigation_app.ui.components.StatusChip
import com.example.ai_assistive_navigation_app.ui.components.holdToTalk
import com.example.ai_assistive_navigation_app.ui.theme.AppTheme
import com.example.ai_assistive_navigation_app.ui.theme.AssistiveTheme
import com.example.ai_assistive_navigation_app.ui.theme.MinTouchTarget
import com.example.ai_assistive_navigation_app.ui.theme.Radii
import com.example.ai_assistive_navigation_app.ui.theme.Spacing
import androidx.camera.core.Preview as CameraXPreview

private const val CAMERA_HOLD_LABEL = "Camera view. Press and hold to ask about what the camera sees"
private const val MIC_HOLD_LABEL = "Hold to ask a question about what the camera sees"
private const val PERMISSION_EXPLANATION =
    "The assistant needs your camera to see what is in front of you and your microphone to " +
        "hear your question. If no prompt appears, allow both for this app in your phone's Settings."

// Values of AssistUiState.navigationStatus, as sent by the backend.
private const val STATUS_SEARCHING = "searching"
private const val STATUS_FOUND = "found"
private const val STATUS_LIMIT_REACHED = "limit_reached"
private const val STATUS_ENVIRONMENT_DESCRIBED = "environment_described"

private const val DISABLED_ALPHA = 0.45f
private val MicButtonSize = 104.dp
private val AnswerMaxHeight = 200.dp
private val ControlLabelMinSize = 11.sp

/**
 * Full-screen camera assist: the live viewfinder with the question and answer on a glass panel.
 *
 * The camera area and the mic orb both take hold-to-talk. Without camera and microphone
 * permission a message replaces the viewfinder; its button calls [onHoldStart], which the shell
 * answers by asking for the permissions again.
 */
@Composable
fun LiveAssistScreen(
    assist: AssistUiState,
    onAttachPreview: (LifecycleOwner, CameraXPreview.SurfaceProvider) -> Unit,
    onHoldStart: () -> Unit,
    onHoldEnd: () -> Unit,
    onDescribe: () -> Unit,
    onReplayLast: () -> Unit,
    onStopSpeaking: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val holdEnabled = assist.permissionsGranted && assist.phase != AssistPhase.ANALYZING

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .semantics { paneTitle = "Live assist" },
    ) {
        CameraLayer(
            permissionsGranted = assist.permissionsGranted,
            onAttachPreview = onAttachPreview,
            modifier = Modifier.fillMaxSize(),
        )
        Column(Modifier.fillMaxSize()) {
            LiveTopBar(
                assist = assist,
                onBack = onBack,
                modifier = Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                ),
            )
            CameraAreaAbovePanel(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                cameraArea = {
                    if (assist.permissionsGranted) {
                        // The hold surface has no children, so its semantics stay its own whatever
                        // holdToTalk sets, and the caption drawn above it lets presses through.
                        Box(
                            Modifier
                                .fillMaxSize()
                                .holdToTalk(
                                    enabled = holdEnabled,
                                    listening = assist.phase == AssistPhase.LISTENING,
                                    onPressStart = onHoldStart,
                                    onPressEnd = onHoldEnd,
                                    accessibilityLabel = CAMERA_HOLD_LABEL,
                                ),
                        )
                    } else {
                        // Scrolls, so "Allow access" stays reachable when a large font size makes
                        // the message taller than the room above the bottom panel.
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            AssistPermissionPanel(onAllowAccess = onHoldStart)
                        }
                    }
                },
                caption = if (assist.permissionsGranted) {
                    {
                        GlassCaption(
                            text = assist.phase.caption(idleHint = "Press and hold anywhere on the camera view"),
                            modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
                        )
                    }
                } else {
                    null
                },
                panel = {
                    LiveBottomPanel(
                        assist = assist,
                        holdEnabled = holdEnabled,
                        onHoldStart = onHoldStart,
                        onHoldEnd = onHoldEnd,
                        onDescribe = onDescribe,
                        onReplayLast = onReplayLast,
                        onStopSpeaking = onStopSpeaking,
                        onDismissError = onDismissError,
                        modifier = Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                        ),
                    )
                },
            )
        }
    }
}

private enum class LiveSlot { CameraArea, Caption, Panel }

/**
 * [cameraArea] above [panel], with [caption] centred over the bottom of the camera area.
 *
 * The panel takes the height it needs, except the caption's: on a short screen at a large font
 * size the panel's answer scrolls instead, and the caption keeps all its lines inside the camera
 * area. The caption is drawn over the camera area and takes no touches, so presses on it still
 * reach the hold surface underneath.
 */
@Composable
private fun CameraAreaAbovePanel(
    cameraArea: @Composable () -> Unit,
    caption: (@Composable () -> Unit)?,
    panel: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        modifier = modifier,
        content = {
            Box(Modifier.layoutId(LiveSlot.CameraArea)) { cameraArea() }
            if (caption != null) {
                Box(Modifier.layoutId(LiveSlot.Caption)) { caption() }
            }
            Box(Modifier.layoutId(LiveSlot.Panel)) { panel() }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val loose = Constraints(maxWidth = width, maxHeight = height)
        val captionPlaceable = measurables.firstOrNull { it.layoutId == LiveSlot.Caption }?.measure(loose)
        val captionHeight = captionPlaceable?.height ?: 0
        val panelPlaceable = measurables.first { it.layoutId == LiveSlot.Panel }
            .measure(loose.copy(maxHeight = (height - captionHeight).coerceAtLeast(0)))
        val areaHeight = height - panelPlaceable.height
        val areaPlaceable = measurables.first { it.layoutId == LiveSlot.CameraArea }
            .measure(Constraints.fixed(width, areaHeight))
        layout(width, height) {
            areaPlaceable.place(0, 0)
            if (captionPlaceable != null) {
                captionPlaceable.place((width - captionPlaceable.width) / 2, areaHeight - captionPlaceable.height)
            }
            panelPlaceable.place(0, areaHeight)
        }
    }
}

@Composable
private fun CameraLayer(
    permissionsGranted: Boolean,
    onAttachPreview: (LifecycleOwner, CameraXPreview.SurfaceProvider) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Layout previews have no camera, and without permission there is no feed to show.
    if (permissionsGranted && !LocalInspectionMode.current) {
        CameraPreview(onSurfaceReady = onAttachPreview, modifier = modifier)
    } else {
        SceneArt(scene = Scene.NIGHT_CITY, modifier = modifier)
    }
}

@Composable
private fun LiveTopBar(
    assist: AssistUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassSurface(
            modifier = Modifier
                .size(MinTouchTarget)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onBack),
            shape = CircleShape,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = AppTheme.colors.inkOnImage,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        LiveStatusChip(assist = assist)
    }
}

/**
 * The request phase while one is running, otherwise what the last answer found.
 *
 * StatusChip is an opaque filled pill whose text is picked to read on its own fill, so it needs
 * no backing over the camera.
 */
@Composable
private fun LiveStatusChip(assist: AssistUiState, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val (label, icon, color) = when {
        !assist.permissionsGranted -> Triple("Camera off", Icons.Rounded.VideocamOff, colors.warning)
        assist.phase == AssistPhase.LISTENING -> Triple("Listening", Icons.Rounded.Mic, colors.accent)
        assist.phase == AssistPhase.ANALYZING -> Triple("Analyzing", Icons.Rounded.HourglassEmpty, colors.accent)
        assist.phase == AssistPhase.ERROR -> Triple("Error", Icons.Rounded.ErrorOutline, colors.danger)
        else -> when (assist.navigationStatus) {
            STATUS_FOUND -> Triple("Found", Icons.Rounded.CheckCircle, colors.success)
            STATUS_SEARCHING -> Triple("Searching", Icons.Rounded.Search, colors.accent)
            STATUS_LIMIT_REACHED -> Triple("Limit reached", Icons.Rounded.Warning, colors.warning)
            STATUS_ENVIRONMENT_DESCRIBED -> Triple("Scene described", Icons.Rounded.Landscape, colors.success)
            else -> if (assist.phase == AssistPhase.SPEAKING) {
                Triple("Speaking", Icons.Rounded.GraphicEq, colors.accent)
            } else {
                Triple("Ready", Icons.Rounded.Videocam, colors.success)
            }
        }
    }
    StatusChip(text = label, color = color, icon = icon, modifier = modifier)
}

@Composable
private fun LiveBottomPanel(
    assist: AssistUiState,
    holdEnabled: Boolean,
    onHoldStart: () -> Unit,
    onHoldEnd: () -> Unit,
    onDescribe: () -> Unit,
    onReplayLast: () -> Unit,
    onStopSpeaking: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(Spacing.md),
        shape = RoundedCornerShape(Radii.lg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            // Weighted, so the controls below are measured first and always keep their room: on a
            // short screen at a large font size the error and answer scroll here instead of
            // pushing the mic, Describe and Replay out of the panel.
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                assist.errorMessage?.let { message ->
                    AssistErrorPanel(message = message, onDismiss = onDismissError)
                }
                AnswerBlock(assist = assist)
            }
            LiveControls(
                assist = assist,
                holdEnabled = holdEnabled,
                onHoldStart = onHoldStart,
                onHoldEnd = onHoldEnd,
                onDescribe = onDescribe,
                onReplayLast = onReplayLast,
                onStopSpeaking = onStopSpeaking,
            )
        }
    }
}

@Composable
private fun AnswerBlock(assist: AssistUiState, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val response = assist.lastResponse
    // A new answer starts at its first line rather than where the previous one was scrolled to.
    val scrollState = remember(response) { ScrollState(initial = 0) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = AnswerMaxHeight)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        if (response == null) {
            Text(
                text = "Hold the mic and ask a question, or tap Describe to hear what is around you.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.inkOnImage,
            )
        } else {
            Text(
                text = assist.questionLabel(),
                style = MaterialTheme.typography.labelLarge,
                color = colors.inkOnImage,
            )
            // Not a live region: the app reads every answer aloud itself the moment it arrives, so
            // TalkBack announcing the same text would talk over it.
            Text(
                text = response,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.inkOnImage,
            )
        }
    }
}

@Composable
private fun LiveControls(
    assist: AssistUiState,
    holdEnabled: Boolean,
    onHoldStart: () -> Unit,
    onHoldEnd: () -> Unit,
    onDescribe: () -> Unit,
    onReplayLast: () -> Unit,
    onStopSpeaking: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val busy = assist.phase == AssistPhase.LISTENING || assist.phase == AssistPhase.ANALYZING
    // Describe and Replay split the room beside the mic equally, so a large font size never
    // squeezes one label more than the other. The mic keeps its full size.
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundControl(
            icon = Icons.Rounded.Visibility,
            label = "Describe",
            onClickLabel = "describe your surroundings",
            enabled = !busy,
            onClick = onDescribe,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(MicButtonSize)
                .holdToTalk(
                    enabled = holdEnabled,
                    listening = assist.phase == AssistPhase.LISTENING,
                    onPressStart = onHoldStart,
                    onPressEnd = onHoldEnd,
                    accessibilityLabel = MIC_HOLD_LABEL,
                ),
            contentAlignment = Alignment.Center,
        ) {
            MicOrb(phase = assist.phase, size = MicButtonSize)
        }
        // One call site for both, so Replay turning into Stop keeps the same node and TalkBack's
        // focus stays on it instead of being dropped.
        val speaking = assist.phase == AssistPhase.SPEAKING
        RoundControl(
            icon = if (speaking) Icons.Rounded.Stop else Icons.Rounded.Replay,
            label = if (speaking) "Stop" else "Replay",
            onClickLabel = if (speaking) "stop speaking" else "replay the last answer",
            enabled = speaking || (assist.lastResponse != null && !busy),
            onClick = if (speaking) onStopSpeaking else onReplayLast,
            modifier = Modifier.weight(1f),
        )
    }
}

/** An icon button with its label underneath; the whole column is the touch target. */
@Composable
private fun RoundControl(
    icon: ImageVector,
    label: String,
    onClickLabel: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    Column(
        modifier = modifier
            .widthIn(min = 72.dp)
            .clip(RoundedCornerShape(Radii.sm))
            .clickable(
                enabled = enabled,
                onClickLabel = onClickLabel,
                role = Role.Button,
                onClick = onClick,
            )
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .padding(vertical = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
    ) {
        Box(
            modifier = Modifier
                .size(MinTouchTarget)
                .background(colors.inkOnImage.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = colors.inkOnImage)
        }
        // One line at the label size, stepping down towards ControlLabelMinSize when the column is
        // too narrow, so a word is never broken across lines.
        val labelStyle = MaterialTheme.typography.labelLarge
        val labelColor = colors.inkOnImage
        BasicText(
            text = label,
            style = labelStyle,
            maxLines = 1,
            color = { labelColor },
            autoSize = TextAutoSize.StepBased(
                minFontSize = ControlLabelMinSize,
                maxFontSize = labelStyle.fontSize,
            ),
        )
    }
}

// Building blocks shared with the Home hero card, which shows the same assistant state.

/** Caption under the mic for the current phase; [idleHint] says where to press. */
internal fun AssistPhase.caption(idleHint: String): String = when (this) {
    AssistPhase.IDLE -> idleHint
    AssistPhase.LISTENING -> "Listening… release to ask"
    AssistPhase.ANALYZING -> "Analyzing…"
    AssistPhase.SPEAKING -> "Speaking…"
    AssistPhase.ERROR -> "Press and hold to try again"
}

/** What the last answer responds to. */
internal fun AssistUiState.questionLabel(): String = when {
    lastMode == AssistMode.DESCRIBE -> "Scene description"
    !lastQuery.isNullOrBlank() -> "You asked “$lastQuery”"
    else -> "Latest answer"
}

/**
 * A glass pill of text over imagery. Drawn here rather than with GlassSurface so it never takes
 * pointer input: presses on it reach the hold-to-talk surface underneath.
 */
@Composable
internal fun GlassCaption(text: String, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = colors.inkOnImage,
        textAlign = TextAlign.Center,
        modifier = modifier
            .background(colors.glass, CircleShape)
            .border(1.dp, colors.glassBorder, CircleShape)
            .padding(horizontal = Spacing.md, vertical = Spacing.xs),
    )
}

/**
 * The error on a danger panel: the icon and title, the message at full width, and a Dismiss
 * button under them, so a large font size wraps the message by word instead of squeezing it
 * beside the button.
 *
 * Not a live region: the app reads the error aloud itself the moment it arrives, so TalkBack
 * announcing the same text would talk over it. TalkBack can still focus and read the title and
 * message together.
 */
@Composable
internal fun AssistErrorPanel(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(Radii.md)
    GlassSurface(modifier = modifier.fillMaxWidth(), shape = shape) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.danger)
                .padding(start = Spacing.md, top = Spacing.sm, end = Spacing.xxs, bottom = Spacing.xxs),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = Spacing.sm)
                    .semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = colors.onDanger,
                    )
                    Spacer(Modifier.width(Spacing.sm))
                    Text(
                        text = "Something went wrong",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onDanger,
                    )
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onDanger,
                )
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.End)
                    .heightIn(min = MinTouchTarget),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.onDanger),
            ) {
                Text(text = "Dismiss", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Explains why camera and microphone are needed, with a button that asks for them again. */
@Composable
internal fun AssistPermissionPanel(
    onAllowAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    GlassSurface(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.VideocamOff,
                    contentDescription = null,
                    tint = colors.inkOnImage,
                )
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    text = "Camera and microphone needed",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkOnImage,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Text(
                text = PERMISSION_EXPLANATION,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkOnImage,
            )
            AccentButton(text = "Allow access", onClick = onAllowAccess)
        }
    }
}

@Composable
internal fun AccentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colors = AppTheme.colors
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = MinTouchTarget),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.accent,
            contentColor = colors.onAccent,
        ),
        contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs),
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(Spacing.xs))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun LiveAssistPreview(assist: AssistUiState) {
    AssistiveTheme {
        LiveAssistScreen(
            assist = assist,
            onAttachPreview = { _, _ -> },
            onHoldStart = {},
            onHoldEnd = {},
            onDescribe = {},
            onReplayLast = {},
            onStopSpeaking = {},
            onDismissError = {},
            onBack = {},
        )
    }
}

@Preview(name = "Live assist - idle", widthDp = 360, heightDp = 780)
@Composable
private fun LiveAssistIdlePreview() {
    LiveAssistPreview(AssistUiState(permissionsGranted = true, cameraReady = true))
}

@Preview(name = "Live assist - listening", widthDp = 360, heightDp = 780)
@Composable
private fun LiveAssistListeningPreview() {
    LiveAssistPreview(
        AssistUiState(phase = AssistPhase.LISTENING, permissionsGranted = true, cameraReady = true),
    )
}

@Preview(name = "Live assist - answered", widthDp = 360, heightDp = 780)
@Composable
private fun LiveAssistAnsweredPreview() {
    LiveAssistPreview(
        AssistUiState(
            phase = AssistPhase.SPEAKING,
            lastMode = AssistMode.ASK,
            lastQuery = "Where is the door?",
            lastResponse = "The door is about three steps ahead of you, slightly to the right. " +
                "The handle is on its left side, at waist height.",
            navigationStatus = STATUS_FOUND,
            permissionsGranted = true,
            cameraReady = true,
        ),
    )
}

@Preview(name = "Live assist - error", widthDp = 360, heightDp = 780)
@Composable
private fun LiveAssistErrorPreview() {
    LiveAssistPreview(
        AssistUiState(
            phase = AssistPhase.ERROR,
            errorMessage = "Could not reach the assistant. Check your connection and try again.",
            permissionsGranted = true,
            cameraReady = true,
        ),
    )
}

@Preview(name = "Live assist - no permission", widthDp = 360, heightDp = 780)
@Composable
private fun LiveAssistNoPermissionPreview() {
    LiveAssistPreview(AssistUiState(permissionsGranted = false))
}
