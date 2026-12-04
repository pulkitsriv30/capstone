package com.example.ai_assistive_navigation_app.ui.screens.history

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ai_assistive_navigation_app.data.AssistMode
import com.example.ai_assistive_navigation_app.data.HistoryEntry
import com.example.ai_assistive_navigation_app.data.HistoryUiState
import com.example.ai_assistive_navigation_app.ui.components.GlassSurface
import com.example.ai_assistive_navigation_app.ui.components.HeroCard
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
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import android.text.format.DateFormat as AndroidDateFormat

private const val HEADER_KEY = "history-header"
private const val EMPTY_KEY = "history-empty"
private const val DAY_HEADER_TYPE = "day-header"
private const val ENTRY_TYPE = "entry"
private const val ENVIRONMENT_DESCRIBED = "environment_described"
private const val SUMMARY_MAX_CHARS = 60

private val ThumbnailSize = 64.dp
private val EmptyHeroMinHeight = 340.dp

/**
 * Every answered request saved on this phone, newest first and grouped by day.
 *
 * Clearing everything asks for confirmation first because it cannot be undone.
 */
@OptIn(ExperimentalFoundationApi::class) // For stickyHeader.
@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onReplay: (HistoryEntry) -> Unit,
    onDelete: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val groups = remember(state.entries, context) {
        groupByDay(
            entries = state.entries,
            nowMillis = System.currentTimeMillis(),
            // Follows the phone's 12/24-hour setting.
            timeFormat = AndroidDateFormat.getTimeFormat(context),
            locale = Locale.getDefault(),
        )
    }
    var confirmingClearAll by rememberSaveable { mutableStateOf(false) }
    val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.colors.background)
            // Insetting the viewport rather than the content keeps pinned day headers below the
            // status bar instead of underneath it.
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
        contentPadding = PaddingValues(
            top = Spacing.lg,
            // The shell floats the bottom bar above the navigation bar.
            bottom = BottomBarClearance + navigationBarBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(key = HEADER_KEY, contentType = HEADER_KEY) {
            HistoryHeader(
                count = state.entries.size,
                onClearAll = { confirmingClearAll = true },
                modifier = Modifier.padding(start = Spacing.xl, end = Spacing.xl, bottom = Spacing.sm),
            )
        }
        if (groups.isEmpty()) {
            item(key = EMPTY_KEY, contentType = EMPTY_KEY) {
                EmptyHistory(modifier = Modifier.padding(horizontal = Spacing.xl))
            }
        }
        groups.forEach { group ->
            stickyHeader(key = "day-${group.dayStartMillis}", contentType = DAY_HEADER_TYPE) {
                DayHeader(label = group.label)
            }
            items(
                items = group.entries,
                key = { dated -> "entry-${dated.entry.id}" },
                contentType = { ENTRY_TYPE },
            ) { dated ->
                HistoryEntryCard(
                    dated = dated,
                    onReplay = { onReplay(dated.entry) },
                    onDelete = { onDelete(dated.entry.id) },
                    modifier = Modifier
                        .animateItem()
                        .padding(horizontal = Spacing.xl),
                )
            }
        }
    }

    if (confirmingClearAll) {
        ClearAllDialog(
            count = state.entries.size,
            onConfirm = {
                confirmingClearAll = false
                onClearAll()
            },
            onDismiss = { confirmingClearAll = false },
        )
    }
}

@Composable
private fun HistoryHeader(count: Int, onClearAll: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            Text(
                text = "History",
                style = MaterialTheme.typography.displaySmall,
                color = AppTheme.colors.ink,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = countLabel(count),
                style = MaterialTheme.typography.bodyLarge,
                color = AppTheme.colors.inkMuted,
            )
        }
        if (count > 0) {
            TextButton(
                onClick = onClearAll,
                modifier = Modifier.heightIn(min = MinTouchTarget),
                colors = ButtonDefaults.textButtonColors(contentColor = AppTheme.colors.danger),
            ) {
                Icon(imageVector = Icons.Rounded.DeleteSweep, contentDescription = null)
                Spacer(modifier = Modifier.width(Spacing.xs))
                Text(text = "Clear all", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun DayHeader(label: String) {
    SectionHeader(
        title = label,
        modifier = Modifier
            .fillMaxWidth()
            // Opaque, so cards scrolling under the pinned header don't show through it.
            .background(AppTheme.colors.background)
            .padding(horizontal = Spacing.xl, vertical = Spacing.xs)
            .semantics(mergeDescendants = true) { heading() },
    )
}

@Composable
private fun HistoryEntryCard(
    dated: DatedEntry,
    onReplay: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val entry = dated.entry
    val badge = statusBadgeFor(entry.navigationStatus)
    val spoken = spokenEntry(dated, badge)

    InfoCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Column(
                // TalkBack reads the entry as one sentence instead of stopping on every chip and
                // line. The same actions as the buttons below are offered on it.
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = spoken
                    customActions = listOf(
                        CustomAccessibilityAction(label = "Replay answer") {
                            onReplay()
                            true
                        },
                        CustomAccessibilityAction(label = "Delete from history") {
                            onDelete()
                            true
                        },
                    )
                },
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SceneArt(
                        scene = sceneFor(entry.mode),
                        modifier = Modifier
                            .size(ThumbnailSize)
                            .clip(RoundedCornerShape(Radii.md)),
                    )
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                        ModeChip(mode = entry.mode)
                        Text(
                            text = dated.time,
                            style = MaterialTheme.typography.labelLarge,
                            color = AppTheme.colors.inkMuted,
                        )
                    }
                }
                Text(
                    text = entryTitle(entry),
                    style = MaterialTheme.typography.titleMedium,
                    color = AppTheme.colors.ink,
                )
                Text(
                    text = entry.response,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppTheme.colors.ink,
                )
                if (badge != null) {
                    StatusChip(text = badge.label, color = badge.tone.color(), icon = badge.icon)
                }
            }
            EntryActions(
                replayLabel = replayLabel(entry),
                deleteLabel = deleteLabel(entry),
                onReplay = onReplay,
                onDelete = onDelete,
            )
        }
    }
}

@Composable
private fun EntryActions(
    replayLabel: String,
    deleteLabel: String,
    onReplay: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End),
    ) {
        IconButton(
            onClick = onReplay,
            modifier = Modifier.size(MinTouchTarget),
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = AppTheme.colors.accent,
                contentColor = AppTheme.colors.onAccent,
            ),
        ) {
            Icon(imageVector = Icons.Rounded.Replay, contentDescription = replayLabel)
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .size(MinTouchTarget)
                .border(width = 1.dp, color = AppTheme.colors.outline, shape = CircleShape),
            colors = IconButtonDefaults.iconButtonColors(contentColor = AppTheme.colors.ink),
        ) {
            Icon(imageVector = Icons.Rounded.DeleteOutline, contentDescription = deleteLabel)
        }
    }
}

@Composable
private fun ModeChip(mode: AssistMode) {
    when (mode) {
        AssistMode.ASK -> StatusChip(
            text = "Ask",
            color = AppTheme.colors.accent,
            icon = Icons.Rounded.Mic,
        )
        AssistMode.DESCRIBE -> StatusChip(
            text = "Describe",
            color = AppTheme.colors.ink,
            icon = Icons.Rounded.Visibility,
        )
    }
}

@Composable
private fun EmptyHistory(modifier: Modifier = Modifier) {
    HeroCard(
        scene = Scene.MINT_MEADOW,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = EmptyHeroMinHeight),
    ) {
        // Text over artwork always sits on a glass panel so it keeps its contrast.
        GlassSurface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(Spacing.md)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    text = "No answers yet",
                    style = MaterialTheme.typography.headlineSmall,
                    color = AppTheme.colors.inkOnImage,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "Hold the talk button on Home and ask a question, or tap Describe to " +
                        "hear what's around you. Every answer is saved here so you can play it again.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppTheme.colors.inkOnImage,
                )
            }
        }
    }
}

@Composable
private fun ClearAllDialog(count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(imageVector = Icons.Rounded.DeleteSweep, contentDescription = null) },
        title = { Text(text = "Clear all history?") },
        text = {
            Text(
                text = if (count == 1) {
                    "This permanently deletes the saved answer from this phone. It can't be undone."
                } else {
                    "This permanently deletes all $count saved answers from this phone. " +
                        "It can't be undone."
                },
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.heightIn(min = MinTouchTarget),
                colors = ButtonDefaults.textButtonColors(contentColor = AppTheme.colors.danger),
            ) {
                Text(text = "Delete all")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = MinTouchTarget),
                colors = ButtonDefaults.textButtonColors(contentColor = AppTheme.colors.ink),
            ) {
                Text(text = "Cancel")
            }
        },
        containerColor = AppTheme.colors.surfaceRaised,
        iconContentColor = AppTheme.colors.danger,
        titleContentColor = AppTheme.colors.ink,
        textContentColor = AppTheme.colors.ink,
    )
}

/** An entry with its day and time already formatted for display and speech. */
private data class DatedEntry(val entry: HistoryEntry, val dayLabel: String, val time: String)

private data class DayGroup(val dayStartMillis: Long, val label: String, val entries: List<DatedEntry>)

private fun groupByDay(
    entries: List<HistoryEntry>,
    nowMillis: Long,
    timeFormat: DateFormat,
    locale: Locale,
): List<DayGroup> {
    val today = startOfDay(nowMillis)
    val yesterday = Calendar.getInstance().apply {
        timeInMillis = today
        add(Calendar.DAY_OF_YEAR, -1)
    }.timeInMillis
    val currentYear = yearOf(nowMillis)

    return entries
        .sortedByDescending { it.timestampMillis }
        .groupBy { startOfDay(it.timestampMillis) }
        .map { (dayStart, dayEntries) ->
            val label = when (dayStart) {
                today -> "Today"
                yesterday -> "Yesterday"
                else -> formatDay(dayStart, includeYear = yearOf(dayStart) != currentYear, locale)
            }
            DayGroup(
                dayStartMillis = dayStart,
                label = label,
                entries = dayEntries.map { entry ->
                    DatedEntry(entry, label, timeFormat.format(Date(entry.timestampMillis)))
                },
            )
        }
}

private fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun yearOf(millis: Long): Int =
    Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.YEAR)

private fun formatDay(dayStartMillis: Long, includeYear: Boolean, locale: Locale): String {
    val skeleton = if (includeYear) "EEEEdMMMMyyyy" else "EEEEdMMMM"
    val pattern = AndroidDateFormat.getBestDateTimePattern(locale, skeleton)
    return SimpleDateFormat(pattern, locale).format(Date(dayStartMillis))
}

private fun countLabel(count: Int): String = when (count) {
    0 -> "Nothing saved yet"
    1 -> "1 saved answer"
    else -> "$count saved answers"
}

private fun sceneFor(mode: AssistMode): Scene = when (mode) {
    AssistMode.ASK -> Scene.DAWN_DUNES
    AssistMode.DESCRIBE -> Scene.ALPINE_LAKE
}

private fun nonBlankQuery(entry: HistoryEntry): String? =
    entry.userQuery?.trim()?.takeIf { it.isNotEmpty() }

private fun entryTitle(entry: HistoryEntry): String {
    val query = nonBlankQuery(entry)
    return when {
        query != null -> query.replaceFirstChar { it.uppercase() }
        entry.mode == AssistMode.DESCRIBE -> "Described surroundings"
        else -> "Voice question"
    }
}

private fun spokenEntry(dated: DatedEntry, badge: StatusBadge?): String = buildString {
    append(dated.dayLabel).append(" at ").append(dated.time).append(". ")
    val query = nonBlankQuery(dated.entry)
    when {
        dated.entry.mode == AssistMode.DESCRIBE -> append("Described surroundings: ")
        query != null -> append("You asked: ").append(asSentence(query)).append(" Answer: ")
        else -> append("Answer: ")
    }
    append(asSentence(dated.entry.response))
    if (badge != null) append(" Status: ").append(badge.label).append('.')
}

/** Ends [text] with a full stop unless it already ends a sentence, so TalkBack pauses after it. */
private fun asSentence(text: String): String {
    val trimmed = text.trim()
    return if (trimmed.isEmpty() || trimmed.last() in ".?!") trimmed else "$trimmed."
}

/** The words that identify an entry for its buttons: the question when there is one, else the answer. */
private fun summaryOf(entry: HistoryEntry): String = ellipsize(nonBlankQuery(entry) ?: entry.response)

private fun replayLabel(entry: HistoryEntry): String =
    if (nonBlankQuery(entry) != null) {
        "Replay answer to “${summaryOf(entry)}”"
    } else {
        "Replay “${summaryOf(entry)}”"
    }

private fun deleteLabel(entry: HistoryEntry): String = "Delete “${summaryOf(entry)}” from history"

private fun ellipsize(text: String): String {
    val trimmed = text.trim()
    if (trimmed.length <= SUMMARY_MAX_CHARS) return trimmed
    val cut = trimmed.take(SUMMARY_MAX_CHARS)
    val lastSpace = cut.lastIndexOf(' ')
    val wordBoundary = if (lastSpace > SUMMARY_MAX_CHARS / 2) cut.take(lastSpace) else cut
    return wordBoundary.trimEnd() + "…"
}

private enum class StatusTone { POSITIVE, IN_PROGRESS, STOPPED, NEUTRAL }

/** A backend navigation status as shown on a card: its colour is always paired with words and an icon. */
private data class StatusBadge(val label: String, val tone: StatusTone, val icon: ImageVector)

private fun statusBadgeFor(status: String?): StatusBadge? {
    // A Describe entry's mode chip already says what environment_described would.
    val value = status?.takeUnless { it.isBlank() || it == ENVIRONMENT_DESCRIBED } ?: return null
    return when (value) {
        "found" -> StatusBadge("Found", StatusTone.POSITIVE, Icons.Rounded.CheckCircle)
        "searching" -> StatusBadge("Still searching", StatusTone.IN_PROGRESS, Icons.Rounded.Search)
        "limit_reached" -> StatusBadge("Search limit reached", StatusTone.STOPPED, Icons.Rounded.ErrorOutline)
        else -> StatusBadge(
            label = value.replace('_', ' ').replaceFirstChar { it.uppercase() },
            tone = StatusTone.NEUTRAL,
            icon = Icons.Rounded.Info,
        )
    }
}

@Composable
private fun StatusTone.color(): Color = when (this) {
    StatusTone.POSITIVE -> AppTheme.colors.success
    StatusTone.IN_PROGRESS -> AppTheme.colors.warning
    StatusTone.STOPPED -> AppTheme.colors.danger
    StatusTone.NEUTRAL -> AppTheme.colors.inkMuted
}

private fun previewEntries(): List<HistoryEntry> {
    val now = System.currentTimeMillis()
    val hour = 60 * 60 * 1000L
    return listOf(
        HistoryEntry(
            id = "1",
            timestampMillis = now - hour / 4,
            mode = AssistMode.ASK,
            userQuery = "where are my keys",
            response = "Your keys are on the dining table, about two steps ahead and slightly to your right.",
            navigationStatus = "found",
        ),
        HistoryEntry(
            id = "2",
            timestampMillis = now - hour / 2,
            mode = AssistMode.DESCRIBE,
            userQuery = null,
            response = "A wooden chair is two meters directly in front of you. A doorway is open to your left.",
            navigationStatus = ENVIRONMENT_DESCRIBED,
        ),
        HistoryEntry(
            id = "3",
            timestampMillis = now - 26 * hour,
            mode = AssistMode.ASK,
            userQuery = "is there a bench nearby",
            response = "I can't see a bench yet. Turn slowly to your left and ask again.",
            navigationStatus = "searching",
        ),
        HistoryEntry(
            id = "4",
            timestampMillis = now - 5 * 24 * hour,
            mode = AssistMode.ASK,
            userQuery = "find the exit sign",
            response = "I couldn't find an exit sign after several tries. Try asking someone nearby.",
            navigationStatus = "limit_reached",
        ),
    )
}

@Preview(name = "History", showBackground = true, heightDp = 1700)
@Composable
private fun HistoryScreenPreview() {
    AssistiveTheme(darkTheme = false) {
        HistoryScreen(
            state = HistoryUiState(entries = previewEntries()),
            onReplay = {},
            onDelete = {},
            onClearAll = {},
        )
    }
}

@Preview(name = "History - dark", showBackground = true, heightDp = 1700)
@Composable
private fun HistoryScreenDarkPreview() {
    AssistiveTheme(darkTheme = true) {
        HistoryScreen(
            state = HistoryUiState(entries = previewEntries()),
            onReplay = {},
            onDelete = {},
            onClearAll = {},
        )
    }
}

@Preview(name = "History - empty", showBackground = true, heightDp = 800)
@Composable
private fun HistoryScreenEmptyPreview() {
    AssistiveTheme(darkTheme = false) {
        HistoryScreen(
            state = HistoryUiState(),
            onReplay = {},
            onDelete = {},
            onClearAll = {},
        )
    }
}
