package com.example.ai_assistive_navigation_app.ui.components

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ai_assistive_navigation_app.data.AssistPhase
import com.example.ai_assistive_navigation_app.ui.theme.AppTheme
import com.example.ai_assistive_navigation_app.ui.theme.AssistiveTheme
import com.example.ai_assistive_navigation_app.ui.theme.Spacing
import com.example.ai_assistive_navigation_app.ui.theme.readableOn
import kotlin.math.sin

/** Core diameter as a share of the orb; the rings, arc and halo use the space around it. */
private const val CORE_FRACTION = 0.62f
private const val GLYPH_FRACTION = 0.46f
private const val BARS_FRACTION = 0.5f
private const val CORE_HIGHLIGHT = 0.18f
private const val TONE_MILLIS = 300
private const val BREATH_MILLIS = 2400
private const val BREATH_MIN_SCALE = 0.94f
private const val PULSE_MILLIS = 1600
private const val RING_COUNT = 3
private const val RING_ALPHA = 0.6f
private const val RING_STROKE = 0.05f
private const val SWEEP_MILLIS = 1100
private const val ARC_SWEEP_DEGREES = 110f
private const val ARC_STROKE = 0.07f
private const val BARS_MILLIS = 900
private const val BAR_PHASE_STEP = 0.9f
private const val BAR_MIN_HEIGHT = 0.3f
private const val TAU = 6.2831855f

/** Peak height of each speaking bar, tallest in the middle like a voice waveform. */
private val BarEnvelope = floatArrayOf(0.55f, 0.8f, 1f, 0.8f, 0.55f)

/**
 * The assistant's orb: a glowing core with a mic, whose motion shows the phase.
 *
 * Idle breathes gently, listening sends out pulse rings in the danger colour, analyzing turns a
 * sweep arc around the core, speaking animates five bars in place of the mic, and an error holds
 * still in the warning colour. Everything stays inside [size].
 *
 * Decorative: it adds no semantics, so the screen must also state the phase in text.
 */
@Composable
fun MicOrb(phase: AssistPhase, modifier: Modifier = Modifier, size: Dp = 120.dp) {
    val colors = AppTheme.colors
    val targetTone = when (phase) {
        AssistPhase.LISTENING -> colors.danger
        AssistPhase.ERROR -> colors.warning
        AssistPhase.IDLE, AssistPhase.ANALYZING, AssistPhase.SPEAKING -> colors.accent
    }
    val tone by animateColorAsState(targetTone, animationSpec = tween(TONE_MILLIS), label = "micOrbTone")
    val glyph by animateColorAsState(readableOn(targetTone), animationSpec = tween(TONE_MILLIS), label = "micOrbGlyph")
    // Only idle breathes; every other phase holds the core still.
    val breath: State<Float>? = if (phase == AssistPhase.IDLE) rememberBreath() else null

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        when (phase) {
            AssistPhase.IDLE -> Canvas(Modifier.fillMaxSize()) {
                drawHalo(tone, alpha = mix(0.18f, 0.38f, breath?.value ?: 0f))
            }
            AssistPhase.LISTENING -> PulseRings(tone, Modifier.fillMaxSize())
            AssistPhase.ANALYZING -> SweepArc(tone, Modifier.fillMaxSize())
            AssistPhase.SPEAKING, AssistPhase.ERROR -> Canvas(Modifier.fillMaxSize()) {
                drawHalo(tone, alpha = 0.25f)
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize(CORE_FRACTION)
                .graphicsLayer {
                    val scale = mix(BREATH_MIN_SCALE, 1f, breath?.value ?: 1f)
                    scaleX = scale
                    scaleY = scale
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) { drawCore(tone) }
            if (phase == AssistPhase.SPEAKING) {
                SpeakingBars(color = glyph, modifier = Modifier.fillMaxSize(BARS_FRACTION))
            } else {
                Icon(
                    imageVector = if (phase == AssistPhase.ERROR) Icons.Rounded.ErrorOutline else Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = glyph,
                    modifier = Modifier.fillMaxSize(GLYPH_FRACTION),
                )
            }
        }
    }
}

@Composable
private fun rememberBreath(): State<Float> =
    rememberInfiniteTransition(label = "micOrbBreath").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(BREATH_MILLIS, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath",
    )

/** Rings that leave the core's edge and fade out at the orb's edge, one after another. */
@Composable
private fun PulseRings(tone: Color, modifier: Modifier = Modifier) {
    val progress by rememberInfiniteTransition(label = "micOrbPulse").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(PULSE_MILLIS, easing = LinearEasing)),
        label = "pulse",
    )
    Canvas(modifier) {
        val outer = size.minDimension / 2f
        if (outer <= 0f) return@Canvas
        val inner = outer * CORE_FRACTION
        drawHalo(tone, alpha = 0.2f)
        repeat(RING_COUNT) { ring ->
            val t = (progress + ring.toFloat() / RING_COUNT) % 1f
            drawCircle(
                color = tone,
                radius = mix(inner, outer, t),
                alpha = (1f - t) * RING_ALPHA,
                style = Stroke(width = outer * RING_STROKE),
            )
        }
    }
}

/** A faint track with a bright arc chasing around it. */
@Composable
private fun SweepArc(tone: Color, modifier: Modifier = Modifier) {
    val angle by rememberInfiniteTransition(label = "micOrbSweep").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(SWEEP_MILLIS, easing = LinearEasing)),
        label = "sweep",
    )
    Canvas(modifier) {
        val outer = size.minDimension / 2f
        if (outer <= 0f) return@Canvas
        val stroke = outer * ARC_STROKE
        val radius = outer - stroke
        drawHalo(tone, alpha = 0.18f)
        drawCircle(color = tone, radius = radius, alpha = 0.22f, style = Stroke(width = stroke))
        rotate(angle) {
            drawArc(
                // Clear at the tail, solid at the head.
                brush = Brush.sweepGradient(
                    0f to tone.copy(alpha = 0f),
                    ARC_SWEEP_DEGREES / 360f to tone,
                    center = center,
                ),
                startAngle = 0f,
                sweepAngle = ARC_SWEEP_DEGREES,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}

/** Five rounded bars rising and falling out of step, like a voice. */
@Composable
private fun SpeakingBars(color: Color, modifier: Modifier = Modifier) {
    val cycle by rememberInfiniteTransition(label = "micOrbBars").animateFloat(
        initialValue = 0f,
        targetValue = TAU,
        animationSpec = infiniteRepeatable(tween(BARS_MILLIS, easing = LinearEasing)),
        label = "bars",
    )
    Canvas(modifier) {
        val slot = size.width / (BarEnvelope.size * 2 - 1)
        BarEnvelope.forEachIndexed { index, envelope ->
            val wave = (sin(cycle + index * BAR_PHASE_STEP) + 1f) / 2f
            val height = size.height * mix(BAR_MIN_HEIGHT, 1f, wave) * envelope
            drawRoundRect(
                color = color,
                topLeft = Offset(index * slot * 2f, (size.height - height) / 2f),
                size = Size(slot, height),
                cornerRadius = CornerRadius(slot / 2f),
            )
        }
    }
}

/** A soft glow that is solid out to the core's edge and fades to nothing at the orb's edge. */
private fun DrawScope.drawHalo(tone: Color, alpha: Float) {
    val radius = size.minDimension / 2f
    if (radius <= 0f) return
    drawCircle(
        brush = Brush.radialGradient(
            0f to tone.copy(alpha = alpha),
            CORE_FRACTION to tone.copy(alpha = alpha),
            1f to tone.copy(alpha = 0f),
            center = center,
            radius = radius,
        ),
        radius = radius,
    )
}

/** The core disc, lit slightly from the top left. */
private fun DrawScope.drawCore(tone: Color) {
    val radius = size.minDimension / 2f
    if (radius <= 0f) return
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(lerp(tone, Color.White, CORE_HIGHLIGHT), tone),
            center = Offset(center.x - radius * 0.35f, center.y - radius * 0.45f),
            radius = radius * 1.6f,
        ),
        radius = radius,
    )
}

private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

@Preview(name = "Mic orb phases", widthDp = 420, heightDp = 160)
@Preview(name = "Mic orb phases, dark", widthDp = 420, heightDp = 160, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MicOrbPreview() {
    AssistiveTheme {
        Row(
            modifier = Modifier
                .background(AppTheme.colors.background)
                .padding(Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AssistPhase.entries.forEach { phase -> MicOrb(phase = phase, size = 72.dp) }
        }
    }
}
