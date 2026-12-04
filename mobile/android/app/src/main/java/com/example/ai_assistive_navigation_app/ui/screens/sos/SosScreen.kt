package com.example.ai_assistive_navigation_app.ui.screens.sos

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai_assistive_navigation_app.data.ContactNotified
import com.example.ai_assistive_navigation_app.data.GeoPoint
import com.example.ai_assistive_navigation_app.data.SosPhase
import com.example.ai_assistive_navigation_app.data.SosUiState
import com.example.ai_assistive_navigation_app.ui.components.GlassSurface
import com.example.ai_assistive_navigation_app.ui.components.InfoCard
import com.example.ai_assistive_navigation_app.ui.components.Scene
import com.example.ai_assistive_navigation_app.ui.components.SceneArt
import com.example.ai_assistive_navigation_app.ui.components.SectionHeader
import com.example.ai_assistive_navigation_app.ui.components.StatusChip
import com.example.ai_assistive_navigation_app.ui.theme.AppTheme
import com.example.ai_assistive_navigation_app.ui.theme.AssistiveTheme
import com.example.ai_assistive_navigation_app.ui.theme.BottomBarClearance
import com.example.ai_assistive_navigation_app.ui.theme.MinTouchTarget
import com.example.ai_assistive_navigation_app.ui.theme.Radii
import com.example.ai_assistive_navigation_app.ui.theme.Spacing
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val HOLD_TO_SEND_MILLIS = 2_000L
private const val HOLD_RESET_MILLIS = 220
private const val PRESSED_SCALE = 0.97f
private const val HOLD_TRACK_ALPHA = 0.3f
private const val PULSE_MILLIS = 2_600
private const val PULSE_RING_COUNT = 3
private const val PULSE_RING_ALPHA = 0.22f
private const val MAP_GRID_ALPHA = 0.14f
private const val MAP_ROAD_ALPHA = 0.28f

private val SosButtonSize = 232.dp
private val SosGlyphSize = 64.dp
private val PulseSpread = 28.dp
private val HoldRingWidth = 8.dp
private val HoldRingInset = 12.dp
private val EmblemSize = 136.dp
private val BadgeSize = 44.dp
private val LocationCardHeight = 232.dp
private val PinSize = 48.dp
private val MapGridStep = 36.dp

// java.time needs API 26 and minSdk is 24; SimpleDateFormat's ISO-8601 zone letter (X) works from 24.
private val IsoInstantPatterns = listOf("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", "yyyy-MM-dd'T'HH:mm:ssXXX")

/**
 * Emergency screen. The SOS button sends an alert only after a two-second hold, so a pocket press
 * or a brush of the screen cannot raise one. Once sent, the screen shows who was notified, where
 * the user is, and a confirmed way to cancel.
 *
 * TalkBack users cannot see the hold ring fill, so the button also exposes a direct
 * "Send emergency alert" click action.
 */
@Composable
fun SosScreen(
    state: SosUiState,
    onActivate: () -> Unit,
    onCancel: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // An ERROR that still carries an sosId happened after the alert went out, so the alert may
    // still be live and must stay cancellable.
    val canCancel = state.phase == SosPhase.ACTIVE ||
        (state.phase == SosPhase.ERROR && state.sosId != null)
    var confirmingCancel by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(canCancel) {
        if (!canCancel) confirmingCancel = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.colors.background)
            // Before the scroll, so content scrolls below the status bar rather than under its icons.
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .verticalScroll(rememberScrollState())
            .padding(start = Spacing.lg, top = Spacing.md, end = Spacing.lg, bottom = BottomBarClearance)
            // The shell floats its bar above the navigation bar, so that inset needs clearing too.
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        SosHeader()
        SosStage(state = state, onActivate = onActivate)
        SosError(state = state, onActivate = onActivate, onRefresh = onRefresh)

        if (!state.locationPermissionGranted) {
            LocationPermissionCard(onAllow = onRequestLocationPermission)
        }

        if (state.phase == SosPhase.ACTIVE) {
            ContactsSection(contacts = state.contacts)
            LocationSection(
                location = state.location,
                permissionGranted = state.locationPermissionGranted,
            )
            RefreshButton(onRefresh = onRefresh)
        }

        if (canCancel) {
            CancelAlertSection(onCancelClick = { confirmingCancel = true })
        }
    }

    if (confirmingCancel) {
        CancelAlertDialog(
            onConfirm = {
                confirmingCancel = false
                onCancel()
            },
            onDismiss = { confirmingCancel = false },
        )
    }
}

@Composable
private fun SosHeader() {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = "Emergency",
            style = MaterialTheme.typography.displaySmall,
            color = AppTheme.colors.ink,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Alert the people you trust and share where you are.",
            style = MaterialTheme.typography.bodyLarge,
            color = AppTheme.colors.inkMuted,
        )
    }
}

/** The SOS button (or, once sent, the live-alert emblem) above the announced phase status. */
@Composable
private fun SosStage(state: SosUiState, onActivate: () -> Unit) {
    val phase = state.phase
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Crossfade(
            // An ERROR with an sosId (a failed cancel) leaves the alert live: the SOS button must
            // not come back then, or one tap or double tap would text every contact again.
            targetState = phase == SosPhase.ACTIVE || phase == SosPhase.CANCELLING ||
                (phase == SosPhase.ERROR && state.sosId != null),
            modifier = Modifier.animateContentSize(),
            label = "sosStage",
        ) { alertLive ->
            // Each side looks busy whenever the phase is not its own resting one, so the side
            // fading out never flashes back to its idle look.
            if (alertLive) {
                AlertEmblem(busy = phase != SosPhase.ACTIVE && phase != SosPhase.ERROR)
            } else {
                SosHoldButton(
                    busy = phase != SosPhase.IDLE && phase != SosPhase.ERROR,
                    onActivate = onActivate,
                )
            }
        }
        // Kept as the same node in every phase: TalkBack reliably announces a live region whose
        // text changes, but not always one that has only just appeared. The error card below
        // appears with its message, so a problem the ViewModel doesn't speak is announced here.
        val status = statusText(state)
        val unspokenError = unspokenErrorOf(state)
        Text(
            text = status,
            style = if (phase == SosPhase.ACTIVE) {
                MaterialTheme.typography.headlineSmall
            } else {
                MaterialTheme.typography.titleLarge
            },
            color = AppTheme.colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    // The ViewModel speaks the result of sending and of cancelling, and an alert
                    // ending, so those changes are not announced here too: the two voices would
                    // talk over each other. The steps in progress, and problems it doesn't
                    // speak, are announced.
                    if (isBusy(phase) || unspokenError != null) liveRegion = LiveRegionMode.Assertive
                    if (unspokenError != null) contentDescription = "$status. $unspokenError"
                    if (phase == SosPhase.ACTIVE) heading()
                },
        )
        if (phase == SosPhase.ACTIVE) {
            AlertSummary(activatedAtIso = state.activatedAtIso, message = state.message)
        }
    }
}

private fun statusText(state: SosUiState): String = when (state.phase) {
    SosPhase.IDLE -> "Hold for 2 seconds to alert your emergency contacts"
    SosPhase.LOCATING -> "Getting your location…"
    SosPhase.SENDING -> "Sending alert…"
    SosPhase.ACTIVE -> when (val sent = state.alertsSent) {
        0 -> "Alert sent"
        1 -> "Alert sent to 1 contact"
        else -> "Alert sent to $sent contacts"
    }
    SosPhase.CANCELLING -> "Cancelling alert…"
    // With an sosId the alert did go out, so it is a later step that failed.
    SosPhase.ERROR -> if (state.sosId == null) "Alert not sent" else "Something went wrong"
}

private fun isBusy(phase: SosPhase): Boolean =
    phase == SosPhase.LOCATING || phase == SosPhase.SENDING || phase == SosPhase.CANCELLING

/**
 * The error shown while idle or while the alert is live, such as a failed status check, which
 * the ViewModel doesn't speak. Entering ERROR is spoken ("Emergency alert not sent"), so null then.
 */
private fun unspokenErrorOf(state: SosUiState): String? =
    state.errorMessage?.takeIf { state.phase == SosPhase.IDLE || state.phase == SosPhase.ACTIVE }

@Composable
private fun AlertSummary(activatedAtIso: String?, message: String?) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        StatusChip(
            text = "Alert active",
            color = AppTheme.colors.danger,
            icon = Icons.Rounded.NotificationsActive,
        )
        if (activatedAtIso != null) {
            Text(
                text = "Sent at ${rememberSentTime(activatedAtIso)}",
                style = MaterialTheme.typography.bodyLarge,
                color = AppTheme.colors.inkMuted,
                textAlign = TextAlign.Center,
            )
        }
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = AppTheme.colors.ink,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun rememberSentTime(iso: String): String {
    val context = LocalContext.current
    return remember(iso, context) { formatSentTime(context, iso) }
}

/** The instant in the device's own time format, or the raw value if it is not ISO-8601. */
private fun formatSentTime(context: Context, iso: String): String {
    val sent = parseIsoInstant(iso) ?: return iso
    val flags = if (DateUtils.isToday(sent.time)) {
        DateUtils.FORMAT_SHOW_TIME
    } else {
        DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH
    }
    return DateUtils.formatDateTime(context, sent.time, flags)
}

private fun parseIsoInstant(iso: String): Date? = IsoInstantPatterns.firstNotNullOfOrNull { pattern ->
    val position = ParsePosition(0)
    SimpleDateFormat(pattern, Locale.US).parse(iso, position)?.takeIf { position.index == iso.length }
}

@Composable
private fun SosHoldButton(busy: Boolean, onActivate: () -> Unit) {
    val colors = AppTheme.colors
    val scope = rememberCoroutineScope()
    val holdProgress = remember { Animatable(0f) }
    var pressed by remember { mutableStateOf(false) }
    val currentOnActivate by rememberUpdatedState(onActivate)
    val scale by animateFloatAsState(
        targetValue = if (pressed) PRESSED_SCALE else 1f,
        label = "sosPressScale",
    )

    Box(
        modifier = Modifier.size(SosButtonSize + PulseSpread * 2),
        contentAlignment = Alignment.Center,
    ) {
        PulseRings(
            color = colors.danger,
            innerRadius = SosButtonSize / 2,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            modifier = Modifier
                .size(SosButtonSize)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = 16.dp,
                    shape = CircleShape,
                    ambientColor = colors.danger,
                    spotColor = colors.danger,
                )
                .background(
                    brush = Brush.linearGradient(
                        listOf(
                            lerp(colors.danger, Color.White, 0.12f),
                            lerp(colors.danger, Color.Black, 0.12f),
                        ),
                    ),
                    shape = CircleShape,
                )
                .drawWithContent {
                    drawContent()
                    if (!busy) drawHoldRing(holdProgress.value, colors.onDanger)
                }
                .clearAndSetSemantics {
                    role = Role.Button
                    contentDescription = "Emergency SOS. Sends an alert to your emergency contacts."
                    if (busy) {
                        stateDescription = "Alert in progress"
                        disabled()
                    } else {
                        onClick(label = "Send emergency alert") {
                            currentOnActivate()
                            true
                        }
                    }
                }
                .pointerInput(busy) {
                    if (busy) return@pointerInput
                    awaitEachGesture {
                        awaitFirstDown()
                        pressed = true
                        // Timed on the frame clock instead of by an animation: with system
                        // animations turned off, an animation would finish at once and make the
                        // hold a tap.
                        val hold = scope.launch {
                            val start = withFrameMillis { it }
                            var fraction = 0f
                            while (fraction < 1f) {
                                val elapsed = withFrameMillis { it } - start
                                fraction = (elapsed.toFloat() / HOLD_TO_SEND_MILLIS.toFloat()).coerceAtMost(1f)
                                holdProgress.snapTo(fraction)
                            }
                            currentOnActivate()
                        }
                        try {
                            waitForUpOrCancellation()
                        } finally {
                            // Also runs when a phase change restarts this input mid-press, so a
                            // hold can never complete after the finger has gone.
                            pressed = false
                            hold.cancel()
                            scope.launch { holdProgress.animateTo(0f, tween(HOLD_RESET_MILLIS)) }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(64.dp),
                    color = colors.onDanger,
                    strokeWidth = 5.dp,
                )
            } else {
                SosLabel(holding = pressed)
            }
        }
    }
}

@Composable
private fun SosLabel(holding: Boolean) {
    // Sized in dp: already several times body size, the glyphs would overflow the fixed circle if
    // they also grew with the system font scale. The hint below still scales, and wraps instead.
    val glyphSize = with(LocalDensity.current) { SosGlyphSize.toSp() }
    Column(
        modifier = Modifier.padding(horizontal = HoldRingInset + HoldRingWidth + Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "SOS",
            style = MaterialTheme.typography.displayLarge.copy(fontSize = glyphSize, lineHeight = glyphSize),
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 4.sp,
            color = AppTheme.colors.onDanger,
        )
        Text(
            text = if (holding) "Keep holding…" else "Press and hold",
            style = MaterialTheme.typography.labelLarge,
            color = AppTheme.colors.onDanger,
            textAlign = TextAlign.Center,
        )
    }
}

/** A faint full track, with the hold progress filling it clockwise from the top. */
private fun DrawScope.drawHoldRing(progress: Float, color: Color) {
    val strokeWidth = HoldRingWidth.toPx()
    val inset = HoldRingInset.toPx() + strokeWidth / 2
    val topLeft = Offset(inset, inset)
    val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
    drawArc(
        color = color,
        startAngle = 0f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        alpha = HOLD_TRACK_ALPHA,
        style = Stroke(width = strokeWidth),
    )
    if (progress > 0f) {
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * progress,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun AlertEmblem(busy: Boolean) {
    val colors = AppTheme.colors
    // Decorative: the status line under it says what happened.
    Box(
        modifier = Modifier
            .size(EmblemSize + PulseSpread * 2)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        PulseRings(
            color = colors.success,
            innerRadius = EmblemSize / 2,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            modifier = Modifier
                .size(EmblemSize)
                .background(colors.surfaceRaised, CircleShape)
                .border(width = 4.dp, color = colors.success, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(56.dp),
                    color = colors.ink,
                    strokeWidth = 5.dp,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.success,
                    modifier = Modifier.size(72.dp),
                )
            }
        }
    }
}

/** Soft rings that grow from [innerRadius] to the edge of the canvas and fade out. Decorative. */
@Composable
private fun PulseRings(color: Color, innerRadius: Dp, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(PULSE_MILLIS, easing = LinearEasing)),
        label = "pulseProgress",
    )
    Canvas(modifier) {
        val inner = innerRadius.toPx()
        val outer = size.minDimension / 2f
        repeat(PULSE_RING_COUNT) { ring ->
            val t = (pulse + ring.toFloat() / PULSE_RING_COUNT) % 1f
            drawCircle(
                color = color,
                radius = inner + (outer - inner) * t,
                alpha = PULSE_RING_ALPHA * (1f - t),
            )
        }
    }
}

/**
 * The latest failure, with the retry that is safe for it. Busy phases hide it: the step in
 * progress supersedes whatever failed before it.
 */
@Composable
private fun SosError(state: SosUiState, onActivate: () -> Unit, onRefresh: () -> Unit) {
    val message = state.errorMessage
    when (state.phase) {
        SosPhase.ERROR -> ErrorCard(
            message = message ?: "Something went wrong.",
            retry = if (state.sosId == null) {
                RetryAction(label = "Retry", onClick = onActivate)
            } else {
                // The alert already went out: activating again would text every contact a second
                // time once the server's 15-second duplicate window has passed.
                RetryAction(label = "Refresh status", onClick = onRefresh)
            },
        )
        // In IDLE the SOS button is the retry; while an alert is live, Refresh and Cancel are.
        SosPhase.IDLE, SosPhase.ACTIVE -> if (message != null) ErrorCard(message = message, retry = null)
        SosPhase.LOCATING, SosPhase.SENDING, SosPhase.CANCELLING -> Unit
    }
}

private class RetryAction(val label: String, val onClick: () -> Unit)

@Composable
private fun ErrorCard(message: String, retry: RetryAction?) {
    val colors = AppTheme.colors
    InfoCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBadge(icon = Icons.Rounded.ErrorOutline, container = colors.danger, tint = colors.onDanger)
            // Not a live region: this card appears together with its message, which TalkBack
            // doesn't reliably announce. The status line above announces the errors the
            // ViewModel doesn't speak; this text stays here to be read.
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
        }
        if (retry != null) {
            Spacer(Modifier.height(Spacing.sm))
            Button(
                onClick = retry.onClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.danger,
                    contentColor = colors.onDanger,
                ),
            ) {
                Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null)
                Spacer(Modifier.width(Spacing.xs))
                Text(retry.label)
            }
        }
    }
}

@Composable
private fun IconBadge(icon: ImageVector, container: Color, tint: Color) {
    Box(
        modifier = Modifier
            .size(BadgeSize)
            .background(container, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint)
    }
}

@Composable
private fun LocationPermissionCard(onAllow: () -> Unit) {
    val colors = AppTheme.colors
    InfoCard(modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            IconBadge(icon = Icons.Rounded.LocationOff, container = colors.accentSoft, tint = colors.ink)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                Text(
                    text = "Location is off",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "Sending your location with an alert helps responders find you quickly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                )
            }
        }
        Spacer(Modifier.height(Spacing.sm))
        Button(
            onClick = onAllow,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.onAccent,
            ),
        ) {
            Icon(imageVector = Icons.Rounded.MyLocation, contentDescription = null)
            Spacer(Modifier.width(Spacing.xs))
            Text("Allow location")
        }
    }
}

@Composable
private fun ContactsSection(contacts: List<ContactNotified>) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeader(title = "Contacts notified")
        InfoCard(modifier = Modifier.fillMaxWidth()) {
            if (contacts.isEmpty()) {
                Text(
                    text = "Delivery details are not in yet. Refresh status to check.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.inkMuted,
                )
            } else {
                contacts.forEachIndexed { index, contact ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = Spacing.xs),
                            color = AppTheme.colors.outline,
                        )
                    }
                    ContactRow(contact)
                }
            }
        }
    }
}

@Composable
private fun ContactRow(contact: ContactNotified) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon = Icons.Rounded.Person, container = colors.accentSoft, tint = colors.ink)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.ink,
            )
            Text(
                text = methodLabel(contact.method),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
            )
        }
        DeliveryChip(status = contact.status)
    }
}

/** "sms" is read out as an acronym; other methods ("call", "email") read fine capitalised. */
private fun methodLabel(method: String): String =
    if (method.equals("sms", ignoreCase = true)) "SMS" else method.replaceFirstChar { it.titlecase() }

@Composable
private fun DeliveryChip(status: String) {
    val colors = AppTheme.colors
    val (color, icon) = when (status.lowercase(Locale.ROOT)) {
        "delivered" -> colors.success to Icons.Rounded.Check
        "failed" -> colors.danger to Icons.Rounded.ErrorOutline
        else -> colors.warning to Icons.Rounded.Schedule
    }
    StatusChip(text = status.replaceFirstChar { it.titlecase() }, color = color, icon = icon)
}

@Composable
private fun LocationSection(location: GeoPoint?, permissionGranted: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeader(title = "Your location")
        LocationCard(location = location, permissionGranted = permissionGranted)
    }
}

/** A stylised map: scene art with a street grid, a pin, and the coordinates on a glass panel. */
@Composable
private fun LocationCard(location: GeoPoint?, permissionGranted: Boolean) {
    val colors = AppTheme.colors
    val unavailableReason =
        if (permissionGranted) "Your position is not available." else "Location access is off."
    val description = if (location == null) {
        "Location not shared. $unavailableReason"
    } else {
        buildString {
            append("Your location: latitude ${formatCoordinate(location.latitude)}, ")
            append("longitude ${formatCoordinate(location.longitude)}")
            location.accuracy?.let { append(", accurate to about ${it.roundToInt()} metres") }
            append('.')
        }
    }

    // A minimum rather than a fixed height, so large system fonts grow the card instead of clipping.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = LocationCardHeight)
            .clip(RoundedCornerShape(Radii.lg))
            .clearAndSetSemantics { contentDescription = description },
    ) {
        SceneArt(scene = Scene.NIGHT_CITY, modifier = Modifier.matchParentSize())
        MapGrid(color = colors.inkOnImage, modifier = Modifier.matchParentSize())
        if (location != null) {
            MapPin(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = Spacing.md),
            )
        }
        GlassSurface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(Spacing.sm),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                if (location == null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOff,
                            contentDescription = null,
                            tint = colors.inkOnImage,
                        )
                        Text(
                            text = "Location not shared",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.inkOnImage,
                        )
                    }
                    Text(
                        text = unavailableReason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkOnImage,
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        CoordinateValue(
                            label = "Latitude",
                            value = formatCoordinate(location.latitude),
                            modifier = Modifier.weight(1f),
                        )
                        CoordinateValue(
                            label = "Longitude",
                            value = formatCoordinate(location.longitude),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    location.accuracy?.let { accuracy ->
                        Text(
                            text = "Accurate to about ${accuracy.roundToInt()} m",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkOnImage,
                        )
                    }
                }
            }
        }
    }
}

private fun formatCoordinate(degrees: Double): String = "%.5f".format(Locale.ROOT, degrees)

@Composable
private fun CoordinateValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            text = label.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelSmall,
            color = AppTheme.colors.inkOnImage,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = AppTheme.colors.inkOnImage,
        )
    }
}

@Composable
private fun MapPin(modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Box(
        modifier = modifier.size(PinSize + PulseSpread * 2),
        contentAlignment = Alignment.Center,
    ) {
        PulseRings(
            color = colors.danger,
            innerRadius = PinSize / 2,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            modifier = Modifier
                .size(PinSize)
                .background(colors.danger, CircleShape)
                .border(width = 3.dp, color = colors.inkOnImage, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.LocationOn,
                contentDescription = null,
                tint = colors.onDanger,
            )
        }
    }
}

@Composable
private fun MapGrid(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val step = MapGridStep.toPx()
        val hairline = 1.dp.toPx()
        var x = step / 2
        while (x < size.width) {
            drawLine(color, Offset(x, 0f), Offset(x, size.height), hairline, alpha = MAP_GRID_ALPHA)
            x += step
        }
        var y = step / 2
        while (y < size.height) {
            drawLine(color, Offset(0f, y), Offset(size.width, y), hairline, alpha = MAP_GRID_ALPHA)
            y += step
        }
        // One main road across the grid makes it read as a street map rather than graph paper.
        drawLine(
            color = color,
            start = Offset(0f, size.height * 0.72f),
            end = Offset(size.width, size.height * 0.22f),
            strokeWidth = 6.dp.toPx(),
            cap = StrokeCap.Round,
            alpha = MAP_ROAD_ALPHA,
        )
    }
}

@Composable
private fun RefreshButton(onRefresh: () -> Unit) {
    OutlinedButton(
        onClick = onRefresh,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget),
        border = BorderStroke(1.dp, AppTheme.colors.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppTheme.colors.ink),
    ) {
        Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null)
        Spacer(Modifier.width(Spacing.xs))
        Text("Refresh status")
    }
}

/** Set well apart from Refresh, behind a divider and its own heading, so the two are never confused. */
@Composable
private fun CancelAlertSection(onCancelClick: () -> Unit) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier.padding(top = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        HorizontalDivider(color = colors.outline)
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = "Safe now?",
            style = MaterialTheme.typography.titleMedium,
            color = colors.ink,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Cancel the alert once you no longer need help.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkMuted,
        )
        OutlinedButton(
            onClick = onCancelClick,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
            border = BorderStroke(2.dp, colors.danger),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.ink),
        ) {
            Icon(imageVector = Icons.Rounded.Close, contentDescription = null, tint = colors.danger)
            Spacer(Modifier.width(Spacing.xs))
            Text("Cancel alert")
        }
    }
}

@Composable
private fun CancelAlertDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = AppTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.heightIn(min = MinTouchTarget),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.danger,
                    contentColor = colors.onDanger,
                ),
            ) {
                Text("Cancel alert")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = MinTouchTarget),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.ink),
            ) {
                Text("Keep alert")
            }
        },
        icon = { Icon(imageVector = Icons.Rounded.NotificationsActive, contentDescription = null) },
        title = { Text("Cancel emergency alert?") },
        text = { Text("Only cancel if you are safe and no longer need help.") },
        containerColor = colors.surfaceRaised,
        iconContentColor = colors.danger,
        titleContentColor = colors.ink,
        textContentColor = colors.ink,
    )
}

@Preview(name = "SOS - idle", showBackground = true, heightDp = 960)
@Composable
private fun SosScreenIdlePreview() {
    AssistiveTheme {
        SosScreen(
            state = SosUiState(locationPermissionGranted = false),
            onActivate = {},
            onCancel = {},
            onRequestLocationPermission = {},
            onRefresh = {},
        )
    }
}

@Preview(name = "SOS - active", showBackground = true, heightDp = 1600)
@Composable
private fun SosScreenActivePreview() {
    AssistiveTheme {
        SosScreen(
            state = SosUiState(
                phase = SosPhase.ACTIVE,
                sosId = "c8a49c95-3b95-46f9-bd60-ea795dbebb32",
                location = GeoPoint(latitude = 28.6139, longitude = 77.2090, accuracy = 5f),
                alertsSent = 2,
                contacts = listOf(
                    ContactNotified(name = "Primary Emergency Contact", method = "sms", status = "delivered"),
                    ContactNotified(name = "Secondary Emergency Contact", method = "sms", status = "delivered"),
                ),
                activatedAtIso = "2026-11-19T00:05:00.000Z",
                message = "Emergency contacts notified successfully",
                locationPermissionGranted = true,
            ),
            onActivate = {},
            onCancel = {},
            onRequestLocationPermission = {},
            onRefresh = {},
        )
    }
}

@Preview(name = "SOS - error", showBackground = true, heightDp = 1100)
@Composable
private fun SosScreenErrorPreview() {
    AssistiveTheme {
        SosScreen(
            state = SosUiState(
                phase = SosPhase.ERROR,
                errorMessage = "Could not reach the server. Check your connection, then try again.",
                locationPermissionGranted = false,
            ),
            onActivate = {},
            onCancel = {},
            onRequestLocationPermission = {},
            onRefresh = {},
        )
    }
}
