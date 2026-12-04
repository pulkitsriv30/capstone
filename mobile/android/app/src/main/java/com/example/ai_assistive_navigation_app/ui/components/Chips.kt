package com.example.ai_assistive_navigation_app.ui.components

import android.content.res.Configuration
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ai_assistive_navigation_app.data.ConnectionStatus
import com.example.ai_assistive_navigation_app.ui.theme.AppTheme
import com.example.ai_assistive_navigation_app.ui.theme.AssistiveTheme
import com.example.ai_assistive_navigation_app.ui.theme.Spacing
import com.example.ai_assistive_navigation_app.ui.theme.readableOn

private val ChipMinHeight = 32.dp
private val ChipIconSize = 18.dp
private val ChipIconGap = 6.dp
private val DotSize = 10.dp
private const val DOT_PULSE_MILLIS = 700
private const val DOT_DIM_ALPHA = 0.3f

/**
 * A filled status pill. Its text and icon take whichever of near-black or white reads on [color]
 * (at least 4.5:1 for every theme colour), so any status, accent or ink colour works as the fill.
 * The words must carry the meaning on their own; the colour only reinforces them. Not interactive.
 */
@Composable
fun StatusChip(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = AppTheme.colors.accent,
    icon: ImageVector? = null,
) {
    val contentColor = readableOn(color)
    Row(
        modifier = modifier
            .heightIn(min = ChipMinHeight)
            .background(color, CircleShape)
            .padding(horizontal = Spacing.sm, vertical = Spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(ChipIconGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(ChipIconSize),
            )
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = contentColor)
    }
}

/**
 * Whether the assistant backend can be reached: a coloured dot beside a word, never the colour
 * alone. The dot pulses while a check runs.
 *
 * TalkBack hears a single phrase such as "Assistant online", announced politely when it changes.
 * It has no click action of its own, so it can sit inside a button that opens settings.
 */
@Composable
fun ConnectionPill(status: ConnectionStatus, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val look = when (status) {
        ConnectionStatus.UNKNOWN -> PillLook("Not checked", "Assistant connection not checked yet", colors.inkMuted)
        ConnectionStatus.CHECKING -> PillLook("Checking…", "Checking the assistant connection", colors.accent)
        ConnectionStatus.ONLINE -> PillLook("Online", "Assistant online", colors.success)
        ConnectionStatus.OFFLINE -> PillLook("Offline", "Assistant offline", colors.danger)
    }
    Row(
        modifier = modifier
            .clearAndSetSemantics {
                contentDescription = look.spoken
                liveRegion = LiveRegionMode.Polite
            }
            .heightIn(min = ChipMinHeight)
            .background(colors.surface, CircleShape)
            .border(width = Hairline, color = MaterialTheme.colorScheme.outlineVariant, shape = CircleShape)
            .padding(horizontal = Spacing.sm, vertical = Spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(color = look.dot, pulsing = status == ConnectionStatus.CHECKING)
        Text(text = look.label, style = MaterialTheme.typography.labelLarge, color = colors.ink)
    }
}

private class PillLook(val label: String, val spoken: String, val dot: Color)

@Composable
private fun StatusDot(color: Color, pulsing: Boolean) {
    val pulse: State<Float>? = if (pulsing) {
        rememberInfiniteTransition(label = "statusDot").animateFloat(
            initialValue = 1f,
            targetValue = DOT_DIM_ALPHA,
            animationSpec = infiniteRepeatable(tween(DOT_PULSE_MILLIS), repeatMode = RepeatMode.Reverse),
            label = "statusDotAlpha",
        )
    } else {
        null
    }
    Box(
        Modifier
            .size(DotSize)
            .graphicsLayer { alpha = pulse?.value ?: 1f }
            .background(color, CircleShape),
    )
}

@Preview(name = "Chips")
@Preview(name = "Chips, dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ChipsPreview() {
    AssistiveTheme {
        val colors = AppTheme.colors
        Column(
            modifier = Modifier
                .background(colors.background)
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                StatusChip(text = "Listening", icon = Icons.Rounded.Mic)
                StatusChip(text = "Found", color = colors.success, icon = Icons.Rounded.CheckCircle)
                StatusChip(text = "Failed", color = colors.danger)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                StatusChip(text = "Limit reached", color = colors.warning)
                StatusChip(text = "Description", color = colors.ink)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                ConnectionPill(status = ConnectionStatus.ONLINE)
                ConnectionPill(status = ConnectionStatus.CHECKING)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                ConnectionPill(status = ConnectionStatus.OFFLINE)
                ConnectionPill(status = ConnectionStatus.UNKNOWN)
            }
        }
    }
}
