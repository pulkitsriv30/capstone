package com.example.ai_assistive_navigation_app.ui.screens.home

import android.content.res.Configuration
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ai_assistive_navigation_app.data.AppSettings
import com.example.ai_assistive_navigation_app.data.AssistMode
import com.example.ai_assistive_navigation_app.data.AssistPhase
import com.example.ai_assistive_navigation_app.data.AssistUiState
import com.example.ai_assistive_navigation_app.data.ConnectionStatus
import com.example.ai_assistive_navigation_app.data.HistoryEntry
import com.example.ai_assistive_navigation_app.ui.components.ActionCard
import com.example.ai_assistive_navigation_app.ui.components.ConnectionPill
import com.example.ai_assistive_navigation_app.ui.components.GlassSurface
import com.example.ai_assistive_navigation_app.ui.components.HeroCard
import com.example.ai_assistive_navigation_app.ui.components.InfoCard
import com.example.ai_assistive_navigation_app.ui.components.MicOrb
import com.example.ai_assistive_navigation_app.ui.components.Scene
import com.example.ai_assistive_navigation_app.ui.components.SectionHeader
import com.example.ai_assistive_navigation_app.ui.components.holdToTalk
import com.example.ai_assistive_navigation_app.ui.screens.assist.AccentButton
import com.example.ai_assistive_navigation_app.ui.screens.assist.AssistErrorPanel
import com.example.ai_assistive_navigation_app.ui.screens.assist.AssistPermissionPanel
import com.example.ai_assistive_navigation_app.ui.screens.assist.GlassCaption
import com.example.ai_assistive_navigation_app.ui.screens.assist.caption
import com.example.ai_assistive_navigation_app.ui.screens.assist.questionLabel
import com.example.ai_assistive_navigation_app.ui.theme.AppTheme
import com.example.ai_assistive_navigation_app.ui.theme.AssistiveTheme
import com.example.ai_assistive_navigation_app.ui.theme.BottomBarClearance
import com.example.ai_assistive_navigation_app.ui.theme.MinTouchTarget
import com.example.ai_assistive_navigation_app.ui.theme.Spacing
import kotlinx.coroutines.delay

private const val HOLD_TO_ASK_LABEL = "Hold to ask a question about what is in front of you"
private const val RELATIVE_TIME_REFRESH_MILLIS = 60_000L
private const val HERO_RESPONSE_MAX_LINES = 3
private const val RECENT_RESPONSE_MAX_LINES = 2

private val HeroMinHeight = 380.dp
private val QuickActionWidth = 200.dp
private val AvatarSize = 48.dp
private val ModeChipSize = 40.dp

/**
 * Home: a greeting, the hold-to-talk hero card with the latest answer, quick actions and the
 * most recent answers.
 *
 * Without camera and microphone permission the hero card's hold gesture is off and its
 * "Allow access" button calls [onHoldStart], which the shell answers by asking for the
 * permissions again.
 */
@Composable
fun HomeScreen(
    assist: AssistUiState,
    settings: AppSettings,
    connection: ConnectionStatus,
    recent: List<HistoryEntry>,
    onHoldStart: () -> Unit,
    onHoldEnd: () -> Unit,
    onDescribe: () -> Unit,
    onOpenLiveAssist: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSos: () -> Unit,
    onOpenSettings: () -> Unit,
    onReplayLast: () -> Unit,
    onReplayEntry: (HistoryEntry) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val layoutDirection = LocalLayoutDirection.current
    val safeArea = WindowInsets.safeDrawing.asPaddingValues()
    // Keeps "5 minutes ago" true while Home stays open.
    val now by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(RELATIVE_TIME_REFRESH_MILLIS)
            value = System.currentTimeMillis()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .semantics { paneTitle = "Home" },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = safeArea.calculateStartPadding(layoutDirection),
                top = safeArea.calculateTopPadding() + Spacing.md,
                end = safeArea.calculateEndPadding(layoutDirection),
                bottom = safeArea.calculateBottomPadding() + BottomBarClearance,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
            // A finger drifting while it holds the hero card would otherwise start a scroll,
            // which takes over the gesture and ends the question early.
            userScrollEnabled = assist.phase != AssistPhase.LISTENING,
        ) {
            item(key = "header") {
                HomeHeader(
                    userName = settings.userName,
                    connection = connection,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.padding(horizontal = Spacing.lg),
                )
            }
            item(key = "hero") {
                AskHeroCard(
                    assist = assist,
                    onHoldStart = onHoldStart,
                    onHoldEnd = onHoldEnd,
                    onReplayLast = onReplayLast,
                    onDismissError = onDismissError,
                    modifier = Modifier.padding(horizontal = Spacing.lg),
                )
            }
            item(key = "quick-actions-header") {
                SectionHeader(
                    title = "Quick actions",
                    modifier = Modifier.padding(start = Spacing.lg, top = Spacing.sm, end = Spacing.lg),
                )
            }
            item(key = "quick-actions") {
                QuickActionsRow(
                    onDescribe = onDescribe,
                    onOpenLiveAssist = onOpenLiveAssist,
                    onOpenSos = onOpenSos,
                    onOpenHistory = onOpenHistory,
                )
            }
            item(key = "recent-header") {
                SectionHeader(
                    title = "Recent",
                    modifier = Modifier.padding(start = Spacing.lg, top = Spacing.sm, end = Spacing.lg),
                    actionLabel = if (recent.isEmpty()) null else "See all",
                    onAction = if (recent.isEmpty()) null else onOpenHistory,
                )
            }
            if (recent.isEmpty()) {
                item(key = "recent-empty") {
                    EmptyRecentCard(modifier = Modifier.padding(horizontal = Spacing.lg))
                }
            } else {
                items(recent, key = { it.id }) { entry ->
                    RecentRow(
                        entry = entry,
                        nowMillis = now,
                        onReplay = { onReplayEntry(entry) },
                        modifier = Modifier.padding(horizontal = Spacing.lg),
                    )
                }
            }
        }
        // Keeps the status bar legible over content scrolled beneath it.
        Spacer(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(colors.background.copy(alpha = 0.92f)),
        )
    }
}

@Composable
private fun HomeHeader(
    userName: String,
    connection: ConnectionStatus,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val name = userName.trim()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // The greeting is never cut short: when it and the connection pill do not fit on one line,
        // the pill moves to the line below, and a long greeting wraps.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                // Keeps the pill clear of the greeting when both share a line.
                modifier = Modifier.padding(end = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InitialsAvatar(name = name)
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    text = if (name.isEmpty()) "Hello there" else "Hello, $name",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkMuted,
                )
            }
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = MinTouchTarget, minHeight = MinTouchTarget)
                    .clip(CircleShape)
                    .clickable(onClickLabel = "open settings", role = Role.Button, onClick = onOpenSettings),
                contentAlignment = Alignment.Center,
            ) {
                ConnectionPill(status = connection)
            }
        }
        Text(
            text = "What would you like to know?",
            style = MaterialTheme.typography.displaySmall,
            color = colors.ink,
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun InitialsAvatar(name: String, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val initials = initialsOf(name)
    Box(
        modifier = modifier
            .size(AvatarSize)
            .background(colors.accentSoft, CircleShape)
            // The greeting beside it already says the name.
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        if (initials.isEmpty()) {
            Icon(imageVector = Icons.Rounded.Person, contentDescription = null, tint = colors.ink)
        } else {
            Text(text = initials, style = MaterialTheme.typography.titleMedium, color = colors.ink)
        }
    }
}

private fun initialsOf(name: String): String =
    name.split(' ')
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString(separator = "") { it.first().uppercase() }

@Composable
private fun AskHeroCard(
    assist: AssistUiState,
    onHoldStart: () -> Unit,
    onHoldEnd: () -> Unit,
    onReplayLast: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val caption = if (assist.permissionsGranted) {
        assist.phase.caption(idleHint = "Press and hold anywhere on this card")
    } else {
        "Allow camera and microphone to start"
    }
    HeroCard(
        scene = Scene.ALPINE_LAKE,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = HeroMinHeight),
    ) {
        // The hold surface is the bottom layer and has no children, so whatever semantics
        // holdToTalk sets cannot hide the panels drawn above it, and presses anywhere off their
        // buttons fall through to it.
        Box(
            Modifier
                .matchParentSize()
                .holdToTalk(
                    enabled = assist.permissionsGranted && assist.phase != AssistPhase.ANALYZING,
                    listening = assist.phase == AssistPhase.LISTENING,
                    onPressStart = onHoldStart,
                    onPressEnd = onHoldEnd,
                    accessibilityLabel = HOLD_TO_ASK_LABEL,
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = HeroMinHeight)
                .padding(Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // An empty first child centres the orb in the space above the panels.
            Spacer(Modifier)
            Column(
                modifier = Modifier.padding(vertical = Spacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                MicOrb(phase = assist.phase)
                GlassCaption(text = caption)
            }
            HeroPanels(
                assist = assist,
                onAllowAccess = onHoldStart,
                onReplayLast = onReplayLast,
                onDismissError = onDismissError,
            )
        }
    }
}

@Composable
private fun HeroPanels(
    assist: AssistUiState,
    onAllowAccess: () -> Unit,
    onReplayLast: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val response = assist.lastResponse
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        assist.errorMessage?.let { message ->
            AssistErrorPanel(message = message, onDismiss = onDismissError)
        }
        when {
            !assist.permissionsGranted -> AssistPermissionPanel(onAllowAccess = onAllowAccess)
            response != null -> AnswerPanel(assist = assist, response = response, onReplayLast = onReplayLast)
            assist.errorMessage == null -> IntroPanel()
        }
    }
}

@Composable
private fun AnswerPanel(
    assist: AssistUiState,
    response: String,
    onReplayLast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    GlassSurface(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = assist.questionLabel(),
                style = MaterialTheme.typography.labelLarge,
                color = colors.inkOnImage,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // Screen readers get the whole answer; the full text is also on Live Assist and History.
            // Not a live region: the app reads every answer aloud itself the moment it arrives, so
            // TalkBack announcing the same text would talk over it.
            Text(
                text = response,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.inkOnImage,
                maxLines = HERO_RESPONSE_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            AccentButton(
                text = "Replay",
                onClick = onReplayLast,
                icon = Icons.Rounded.Replay,
                enabled = assist.phase == AssistPhase.IDLE || assist.phase == AssistPhase.ERROR,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

@Composable
private fun IntroPanel(modifier: Modifier = Modifier) {
    GlassSurface(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Try “What is in front of me?” or “Where is the door?”",
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.inkOnImage,
            modifier = Modifier.padding(Spacing.md),
        )
    }
}

@Composable
private fun QuickActionsRow(
    onDescribe: () -> Unit,
    onOpenLiveAssist: () -> Unit,
    onOpenSos: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardModifier = Modifier.width(QuickActionWidth)
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = Spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item(key = "describe") {
            ActionCard(
                title = "Describe surroundings",
                subtitle = "Hear what is around you",
                icon = Icons.Rounded.Visibility,
                scene = Scene.DAWN_DUNES,
                onClick = onDescribe,
                modifier = cardModifier,
            )
        }
        item(key = "live-assist") {
            ActionCard(
                title = "Live camera assist",
                subtitle = "Ask with the camera open",
                icon = Icons.Rounded.CameraAlt,
                scene = Scene.NIGHT_CITY,
                onClick = onOpenLiveAssist,
                modifier = cardModifier,
            )
        }
        item(key = "sos") {
            ActionCard(
                title = "Emergency SOS",
                subtitle = "Alert your emergency contacts",
                icon = Icons.Rounded.Warning,
                scene = Scene.EMBER_ALERT,
                onClick = onOpenSos,
                modifier = cardModifier,
            )
        }
        item(key = "history") {
            ActionCard(
                title = "History",
                subtitle = "Replay past answers",
                icon = Icons.Rounded.History,
                scene = Scene.COASTAL_DUSK,
                onClick = onOpenHistory,
                modifier = cardModifier,
            )
        }
    }
}

@Composable
private fun RecentRow(
    entry: HistoryEntry,
    nowMillis: Long,
    onReplay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    InfoCard(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ModeChip(icon = if (entry.mode == AssistMode.DESCRIBE) Icons.Rounded.Landscape else Icons.Rounded.Mic)
            Spacer(Modifier.width(Spacing.sm))
            // One stop for screen readers: question, answer and time are read together.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                Text(
                    text = entry.title(),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = entry.response,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                    maxLines = RECENT_RESPONSE_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = relativeTime(entry.timestampMillis, nowMillis),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted,
                )
            }
            Spacer(Modifier.width(Spacing.xs))
            ReplayIconButton(contentDescription = entry.replayLabel(), onClick = onReplay)
        }
    }
}

@Composable
private fun EmptyRecentCard(modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    InfoCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModeChip(icon = Icons.Rounded.History)
            Spacer(Modifier.width(Spacing.sm))
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    text = "No answers yet",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                )
                Text(
                    text = "Ask a question or describe your surroundings, and the answers will wait here for a replay.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                )
            }
        }
    }
}

/** Decorative: the row's title already says whether it was a question or a description. */
@Composable
private fun ModeChip(icon: ImageVector, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Box(
        modifier = modifier
            .size(ModeChipSize)
            .background(colors.accentSoft, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.ink,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ReplayIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    Box(
        modifier = modifier
            .size(MinTouchTarget)
            .clip(CircleShape)
            .background(colors.accent)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Replay,
            contentDescription = contentDescription,
            tint = colors.onAccent,
        )
    }
}

/** The transcribed question as a title; the backend sends it lower-case and unpunctuated. */
private fun HistoryEntry.questionTitle(): String? =
    userQuery?.trim()?.takeIf { it.isNotEmpty() }?.replaceFirstChar { it.uppercase() }

private fun HistoryEntry.title(): String {
    val question = questionTitle()
    return when {
        mode == AssistMode.DESCRIBE -> "Surroundings"
        question != null -> question
        else -> "Question"
    }
}

private fun HistoryEntry.replayLabel(): String {
    val question = questionTitle()
    return when {
        mode == AssistMode.DESCRIBE -> "Replay surroundings description"
        question != null -> "Replay answer to “$question”"
        else -> "Replay answer"
    }
}

private fun relativeTime(timestampMillis: Long, nowMillis: Long): String =
    if (nowMillis - timestampMillis in 0L until DateUtils.MINUTE_IN_MILLIS) {
        "Just now"
    } else {
        DateUtils.getRelativeTimeSpanString(timestampMillis, nowMillis, DateUtils.MINUTE_IN_MILLIS)
            .toString()
    }

private fun sampleRecent(): List<HistoryEntry> {
    val now = System.currentTimeMillis()
    return listOf(
        HistoryEntry(
            id = "keys",
            timestampMillis = now - 4 * DateUtils.MINUTE_IN_MILLIS,
            mode = AssistMode.ASK,
            userQuery = "Where are my keys?",
            response = "Your keys are on the dining table, next to a blue mug, about two steps to your left.",
            navigationStatus = "found",
        ),
        HistoryEntry(
            id = "hallway",
            timestampMillis = now - 2 * DateUtils.HOUR_IN_MILLIS,
            mode = AssistMode.DESCRIBE,
            userQuery = null,
            response = "A hallway with a closed door at the far end. A chair sits on your left, about two metres ahead.",
            navigationStatus = "environment_described",
        ),
        HistoryEntry(
            id = "crossing",
            timestampMillis = now - 26 * DateUtils.HOUR_IN_MILLIS,
            mode = AssistMode.ASK,
            userQuery = "Is the crossing light green?",
            response = "The pedestrian light is red. Wait before crossing.",
            navigationStatus = "found",
        ),
    )
}

@Composable
private fun HomePreview(
    assist: AssistUiState,
    recent: List<HistoryEntry> = emptyList(),
    userName: String = "Priya Sharma",
) {
    AssistiveTheme {
        HomeScreen(
            assist = assist,
            settings = AppSettings(userName = userName),
            connection = ConnectionStatus.ONLINE,
            recent = recent,
            onHoldStart = {},
            onHoldEnd = {},
            onDescribe = {},
            onOpenLiveAssist = {},
            onOpenHistory = {},
            onOpenSos = {},
            onOpenSettings = {},
            onReplayLast = {},
            onReplayEntry = {},
            onDismissError = {},
        )
    }
}

@Preview(name = "Home - idle", widthDp = 360, heightDp = 1100)
@Composable
private fun HomeIdlePreview() {
    HomePreview(assist = AssistUiState(permissionsGranted = true, cameraReady = true))
}

@Preview(name = "Home - listening", widthDp = 360, heightDp = 1100)
@Composable
private fun HomeListeningPreview() {
    HomePreview(
        assist = AssistUiState(phase = AssistPhase.LISTENING, permissionsGranted = true, cameraReady = true),
        recent = sampleRecent(),
    )
}

@Preview(name = "Home - answered", widthDp = 360, heightDp = 1100)
@Preview(
    name = "Home - answered, dark",
    widthDp = 360,
    heightDp = 1100,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun HomeAnsweredPreview() {
    HomePreview(
        assist = AssistUiState(
            lastMode = AssistMode.ASK,
            lastQuery = "Where are my keys?",
            lastResponse = "Your keys are on the dining table, next to a blue mug, about two steps to your left.",
            navigationStatus = "found",
            permissionsGranted = true,
            cameraReady = true,
        ),
        recent = sampleRecent(),
    )
}

@Preview(name = "Home - error", widthDp = 360, heightDp = 1100)
@Composable
private fun HomeErrorPreview() {
    HomePreview(
        assist = AssistUiState(
            phase = AssistPhase.ERROR,
            errorMessage = "Could not reach the assistant. Check your connection and try again.",
            permissionsGranted = true,
            cameraReady = true,
        ),
        recent = sampleRecent(),
    )
}

@Preview(name = "Home - no permission", widthDp = 360, heightDp = 1100)
@Composable
private fun HomeNoPermissionPreview() {
    HomePreview(assist = AssistUiState(permissionsGranted = false), userName = "")
}
