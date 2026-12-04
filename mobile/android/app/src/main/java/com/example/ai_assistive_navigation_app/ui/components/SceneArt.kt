package com.example.ai_assistive_navigation_app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ai_assistive_navigation_app.ui.theme.Radii
import com.example.ai_assistive_navigation_app.ui.theme.Spacing
import kotlin.math.floor
import kotlin.math.sin

/** The illustrated landscapes that stand in for photography across the app. */
enum class Scene { DAWN_DUNES, ALPINE_LAKE, COASTAL_DUSK, NIGHT_CITY, EMBER_ALERT, MINT_MEADOW }

private const val SUN_DRIFT_MILLIS = 24_000
private const val CLOUD_DRIFT_MILLIS = 90_000
private const val SUN_DRIFT_X = 0.03f
private const val SUN_DRIFT_Y = 0.012f
private const val GLOW_SCALE = 3.2f
private const val REFLECTION_ALPHA = 0.42f
private const val RIDGE_STEPS = 64
private const val SNOW_LINE = 0.3f
private const val SHIMMER_LINES = 7
private const val STAR_COUNT = 48
private const val STAR_SEED = 41
private const val WINDOW_CELL_DP = 9f
private const val WINDOW_PANE_DP = 3.5f
private const val LIT_WINDOW_SHARE = 0.3f
private const val TAU = 6.2831855f

/**
 * A landscape drawn in code: a sky gradient, a glowing sun or moon, layered silhouettes and, in
 * some scenes, water that mirrors the far shore.
 *
 * Purely decorative, so it adds nothing to the semantics tree. The skies are bright, so text over a
 * scene needs a scrim or a glass panel. Like a Canvas, it takes its size from [modifier]. With
 * [animated] the sun and clouds drift slowly.
 */
@Composable
fun SceneArt(scene: Scene, modifier: Modifier = Modifier, animated: Boolean = false) {
    val spec = specFor(scene)
    if (animated) {
        val transition = rememberInfiniteTransition(label = "SceneArt")
        val sunDrift = transition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(SUN_DRIFT_MILLIS, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "sunDrift",
        )
        val cloudDrift = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(CLOUD_DRIFT_MILLIS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "cloudDrift",
        )
        SceneCanvas(
            spec = spec,
            sunDrift = { sunDrift.value },
            cloudDrift = { cloudDrift.value },
            modifier = modifier,
        )
    } else {
        SceneCanvas(spec = spec, sunDrift = { 0f }, cloudDrift = { 0f }, modifier = modifier)
    }
}

// The shapes are built once per size; the drift lambdas are read only while drawing, so an
// animated scene redraws every frame without recomposing.
@Composable
private fun SceneCanvas(
    spec: SceneSpec,
    sunDrift: () -> Float,
    cloudDrift: () -> Float,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier.drawWithCache {
            // Gradient shaders reject a zero radius, and an empty scene has nothing to show.
            if (size.width <= 0f || size.height <= 0f) return@drawWithCache onDrawBehind {}

            val unit = 1.dp.toPx()
            val horizonY = size.height * spec.horizon
            val sky = Brush.verticalGradient(spec.sky, startY = 0f, endY = horizonY)
            val ridges = spec.ridges.map { it.render(size, unit) }
            val clouds = spec.clouds.map { RenderedCloud(it, cloudPath(size.width * it.width)) }
            val stars = if (spec.stars) starField(size, horizonY, unit) else emptyList()
            val water = spec.water
            val waterBrush = water?.let {
                Brush.verticalGradient(listOf(it.top, it.bottom), startY = horizonY, endY = size.height)
            }

            onDrawBehind {
                drawRect(sky)
                stars.forEach { drawCircle(Color.White, radius = it.radius, center = it.center, alpha = it.alpha) }
                val sun = spec.body.centerIn(size, sunDrift())
                drawCelestial(spec.body, sun)
                val drift = cloudDrift()
                clouds.forEach { drawCloud(it, drift, spec.cloudColor) }

                if (water == null || waterBrush == null) {
                    ridges.forEach { drawRidge(it) }
                } else {
                    // The far shore stands on the horizon; the water covers its lower half and
                    // mirrors the upper half, then anything nearer is drawn over the water.
                    val shore = ridges.take(water.reflectedRidges)
                    shore.forEach { drawRidge(it) }
                    drawRect(
                        brush = waterBrush,
                        topLeft = Offset(0f, horizonY),
                        size = Size(size.width, size.height - horizonY),
                    )
                    clipRect(top = horizonY) {
                        scale(scaleX = 1f, scaleY = -1f, pivot = Offset(0f, horizonY)) {
                            shore.forEach { drawPath(it.outline, it.color, alpha = REFLECTION_ALPHA) }
                        }
                    }
                    drawShimmer(sun.x, horizonY, size.minDimension * spec.body.radius, spec.body.core, unit)
                    ridges.drop(water.reflectedRidges).forEach { drawRidge(it) }
                }
            }
        },
    )
}

private class SceneSpec(
    /** Sky colours from the top of the scene down to [horizon]. */
    val sky: List<Color>,
    /** Fraction of the height where the sky meets land or water. */
    val horizon: Float,
    val body: Celestial,
    /** Silhouettes from the farthest to the nearest. */
    val ridges: List<Ridge>,
    val clouds: List<CloudSpec> = emptyList(),
    val cloudColor: Color = Color.White,
    val stars: Boolean = false,
    val water: Water? = null,
)

/** A sun or moon at ([x], [y]) as fractions of the size; [radius] is a fraction of the shorter side. */
private class Celestial(
    val x: Float,
    val y: Float,
    val radius: Float,
    val core: Color,
    val glow: Color,
) {
    fun centerIn(size: Size, drift: Float) = Offset(
        x = size.width * (x + drift * SUN_DRIFT_X),
        y = size.height * (y + drift * SUN_DRIFT_Y),
    )
}

/** A cloud whose left edge rests at [left] when still; all three are fractions of the size. */
private class CloudSpec(val left: Float, val top: Float, val width: Float)

/** Water from the horizon down. The first [reflectedRidges] ridges form its far shore. */
private class Water(val top: Color, val bottom: Color, val reflectedRidges: Int)

private sealed class Ridge(val color: Color) {
    abstract fun outline(size: Size): Path

    /** Colour of [detail], such as snow caps or lit windows; null when the ridge has none. */
    open val detailColor: Color? get() = null

    open fun detail(size: Size, unit: Float): Path? = null

    fun render(size: Size, unit: Float) = RenderedRidge(color, outline(size), detail(size, unit), detailColor)
}

/** Rolling hills or dunes: two blended sine waves around [baseline], as fractions of the height. */
private class Hills(
    color: Color,
    private val baseline: Float,
    private val amplitude: Float,
    private val waves: Float,
    private val phase: Float,
) : Ridge(color) {
    override fun outline(size: Size): Path = Path().apply {
        moveTo(0f, size.height)
        for (step in 0..RIDGE_STEPS) {
            val t = step / RIDGE_STEPS.toFloat()
            val wave = 0.65f * sin(TAU * waves * t + phase) + 0.35f * sin(TAU * waves * 2.3f * t + phase * 1.7f)
            lineTo(size.width * t, size.height * (baseline - amplitude * wave))
        }
        lineTo(size.width, size.height)
        close()
    }
}

/** A mountain range of [count] peaks rising up to [height] above [baseline], optionally snow-capped. */
private class Peaks(
    color: Color,
    private val baseline: Float,
    private val height: Float,
    private val count: Int,
    private val seed: Int,
    override val detailColor: Color? = null,
) : Ridge(color) {
    /** Valley, peak, valley, ... from the left edge to the right edge. */
    private fun points(size: Size): List<Offset> {
        val span = size.width / count
        fun valleyY(index: Int) = size.height * (baseline - height * (0.12f + 0.2f * noise(seed + 1, index)))
        val points = mutableListOf(Offset(0f, valleyY(0)))
        for (i in 0 until count) {
            val peakX = span * (i + 0.5f + (noise(seed, i) - 0.5f) * 0.5f)
            val peakY = size.height * (baseline - height * (0.6f + 0.4f * noise(seed + 2, i)))
            points += Offset(peakX, peakY)
            points += Offset(span * (i + 1), valleyY(i + 1))
        }
        return points
    }

    override fun outline(size: Size): Path = Path().apply {
        moveTo(0f, size.height)
        points(size).forEach { lineTo(it.x, it.y) }
        lineTo(size.width, size.height)
        close()
    }

    override fun detail(size: Size, unit: Float): Path? {
        if (detailColor == null) return null
        val points = points(size)
        return Path().apply {
            for (i in 1 until points.size - 1 step 2) {
                addSnowCap(peak = points[i], left = points[i - 1], right = points[i + 1])
            }
        }
    }
}

/** A cliff that rises from the left edge to [top] and slopes down to [base], [reach] of the way across. */
private class Headland(
    color: Color,
    private val top: Float,
    private val reach: Float,
    private val base: Float,
) : Ridge(color) {
    override fun outline(size: Size): Path = Path().apply {
        val end = size.width * reach
        moveTo(0f, size.height)
        lineTo(0f, size.height * top)
        cubicTo(end * 0.45f, size.height * top, end * 0.6f, size.height * base, end, size.height * base)
        lineTo(end, size.height)
        close()
    }
}

/** City towers rising up to [height] above [baseline]; [detailColor] lights some of their windows. */
private class Skyline(
    color: Color,
    private val baseline: Float,
    private val height: Float,
    private val seed: Int,
    override val detailColor: Color? = null,
) : Ridge(color) {
    private fun towers(size: Size): List<Rect> {
        val towers = mutableListOf<Rect>()
        var left = 0f
        var index = 0
        while (left < size.width) {
            val width = size.width * (0.07f + 0.09f * noise(seed, index))
            val top = size.height * (baseline - height * (0.35f + 0.65f * noise(seed + 1, index)))
            towers += Rect(left, top, left + width, size.height)
            left += width + size.width * 0.015f * noise(seed + 2, index)
            index++
        }
        return towers
    }

    override fun outline(size: Size): Path = Path().apply { towers(size).forEach { addRect(it) } }

    override fun detail(size: Size, unit: Float): Path? {
        if (detailColor == null) return null
        val cell = unit * WINDOW_CELL_DP
        val pane = unit * WINDOW_PANE_DP
        val margin = cell - pane
        return Path().apply {
            towers(size).forEachIndexed { tower, rect ->
                var row = 0
                var y = rect.top + cell
                while (y + pane < size.height) {
                    var column = 0
                    var x = rect.left + margin
                    while (x + pane < rect.right - margin) {
                        if (noise(seed + 3, tower * 997 + row * 31 + column) < LIT_WINDOW_SHARE) {
                            addRect(Rect(x, y, x + pane, y + pane))
                        }
                        x += cell
                        column++
                    }
                    y += cell
                    row++
                }
            }
        }
    }
}

private class RenderedRidge(val color: Color, val outline: Path, val detail: Path?, val detailColor: Color?)

private class RenderedCloud(val spec: CloudSpec, val path: Path)

private class Star(val center: Offset, val radius: Float, val alpha: Float)

private fun DrawScope.drawRidge(ridge: RenderedRidge) {
    drawPath(ridge.outline, ridge.color)
    if (ridge.detail != null && ridge.detailColor != null) drawPath(ridge.detail, ridge.detailColor)
}

private fun DrawScope.drawCelestial(body: Celestial, center: Offset) {
    val radius = size.minDimension * body.radius
    val glowRadius = radius * GLOW_SCALE
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(body.glow.copy(alpha = 0.55f), body.glow.copy(alpha = 0.16f), Color.Transparent),
            center = center,
            radius = glowRadius,
        ),
        radius = glowRadius,
        center = center,
    )
    drawCircle(color = body.core, radius = radius, center = center)
}

/** Clouds travel right and wrap around fully off-screen, so the loop never shows a jump. */
private fun DrawScope.drawCloud(cloud: RenderedCloud, drift: Float, color: Color) {
    val width = size.width * cloud.spec.width
    val travel = size.width + width
    val start = (cloud.spec.left + cloud.spec.width) / (1f + cloud.spec.width)
    val left = ((start + drift) % 1f) * travel - width
    translate(left = left, top = size.height * cloud.spec.top) {
        drawPath(cloud.path, color)
    }
}

/** Sunlight on the water: short strokes under the sun, narrowing and fading with depth. */
private fun DrawScope.drawShimmer(centerX: Float, horizonY: Float, sunRadius: Float, color: Color, unit: Float) {
    repeat(SHIMMER_LINES) { line ->
        val y = horizonY + unit * (5f + line * 7f)
        if (y < size.height) {
            val halfWidth = sunRadius * (1.3f - line * 0.13f)
            drawLine(
                color = color,
                start = Offset(centerX - halfWidth, y),
                end = Offset(centerX + halfWidth, y),
                strokeWidth = unit * 2f,
                cap = StrokeCap.Round,
                alpha = 0.55f - line * 0.06f,
            )
        }
    }
}

// One path, so overlapping puffs fill once and a translucent cloud shows no seams.
private fun cloudPath(width: Float): Path {
    val height = width * 0.36f
    return Path().apply {
        addRoundRect(
            RoundRect(rect = Rect(0f, height * 0.5f, width, height), cornerRadius = CornerRadius(height * 0.25f)),
        )
        addOval(Rect(center = Offset(width * 0.33f, height * 0.55f), radius = height * 0.36f))
        addOval(Rect(center = Offset(width * 0.6f, height * 0.42f), radius = height * 0.42f))
    }
}

private fun Path.addSnowCap(peak: Offset, left: Offset, right: Offset) {
    val capLeft = mix(peak, left, SNOW_LINE)
    val capRight = mix(peak, right, SNOW_LINE * 0.85f)
    val base = (capLeft.y + capRight.y) / 2f
    val depth = base - peak.y
    moveTo(peak.x, peak.y)
    lineTo(capRight.x, capRight.y)
    lineTo(mix(capRight.x, capLeft.x, 0.35f), base - depth * 0.3f)
    lineTo(mix(capRight.x, capLeft.x, 0.65f), base - depth * 0.05f)
    lineTo(capLeft.x, capLeft.y)
    close()
}

private fun starField(size: Size, horizonY: Float, unit: Float): List<Star> = List(STAR_COUNT) { i ->
    Star(
        center = Offset(size.width * noise(STAR_SEED, i), horizonY * 0.8f * noise(STAR_SEED + 1, i)),
        radius = unit * (0.5f + 0.9f * noise(STAR_SEED + 2, i)),
        alpha = 0.35f + 0.6f * noise(STAR_SEED + 3, i),
    )
}

/** Deterministic pseudo-random value in 0..1, so a scene looks the same every time it is drawn. */
private fun noise(seed: Int, index: Int): Float {
    val x = sin(seed * 12.9898 + index * 78.233) * 43758.5453
    return (x - floor(x)).toFloat()
}

private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun mix(a: Offset, b: Offset, t: Float): Offset = Offset(mix(a.x, b.x, t), mix(a.y, b.y, t))

private fun specFor(scene: Scene): SceneSpec = when (scene) {
    Scene.DAWN_DUNES -> DawnDunes
    Scene.ALPINE_LAKE -> AlpineLake
    Scene.COASTAL_DUSK -> CoastalDusk
    Scene.NIGHT_CITY -> NightCity
    Scene.EMBER_ALERT -> EmberAlert
    Scene.MINT_MEADOW -> MintMeadow
}

private val DawnDunes = SceneSpec(
    sky = listOf(Color(0xFF8FA6D8), Color(0xFFE2B4B8), Color(0xFFFFCFA0), Color(0xFFFFE7C2)),
    horizon = 0.6f,
    body = Celestial(x = 0.7f, y = 0.44f, radius = 0.12f, core = Color(0xFFFFF7E6), glow = Color(0xFFFFC983)),
    ridges = listOf(
        Hills(Color(0xFFEDBA8E), baseline = 0.6f, amplitude = 0.045f, waves = 1.3f, phase = 0.3f),
        Hills(Color(0xFFDB9963), baseline = 0.69f, amplitude = 0.055f, waves = 1.05f, phase = 1.9f),
        Hills(Color(0xFFC1784A), baseline = 0.79f, amplitude = 0.06f, waves = 0.85f, phase = 3.3f),
        Hills(Color(0xFF8E4E2C), baseline = 0.91f, amplitude = 0.05f, waves = 1.2f, phase = 4.6f),
    ),
)

private val AlpineLake = SceneSpec(
    sky = listOf(Color(0xFF4A82CC), Color(0xFF8DBAE8), Color(0xFFD9EAF7)),
    horizon = 0.64f,
    body = Celestial(x = 0.24f, y = 0.19f, radius = 0.085f, core = Color(0xFFFFFFFF), glow = Color(0xFFFFF2C8)),
    ridges = listOf(
        Peaks(Color(0xFFA3B9D6), baseline = 0.64f, height = 0.34f, count = 3, seed = 5, detailColor = Color(0xFFF5F9FD)),
        Peaks(Color(0xFF6E8CB3), baseline = 0.64f, height = 0.22f, count = 5, seed = 9, detailColor = Color(0xFFDCE7F3)),
        Hills(Color(0xFF2E5650), baseline = 0.64f, amplitude = 0.02f, waves = 4f, phase = 0.7f),
        Hills(Color(0xFF1F3F3A), baseline = 0.95f, amplitude = 0.035f, waves = 0.7f, phase = 2.2f),
    ),
    clouds = listOf(
        CloudSpec(left = 0.06f, top = 0.08f, width = 0.3f),
        CloudSpec(left = 0.6f, top = 0.22f, width = 0.22f),
    ),
    cloudColor = Color(0xCCFFFFFF),
    water = Water(top = Color(0xFF86AED6), bottom = Color(0xFF2A5478), reflectedRidges = 3),
)

private val CoastalDusk = SceneSpec(
    sky = listOf(Color(0xFF2B2766), Color(0xFF74408A), Color(0xFFD3607A), Color(0xFFF5976A), Color(0xFFFFD08C)),
    horizon = 0.63f,
    body = Celestial(x = 0.6f, y = 0.6f, radius = 0.13f, core = Color(0xFFFFF0CC), glow = Color(0xFFFF9A6A)),
    ridges = listOf(
        Hills(Color(0xFF8A4F7E), baseline = 0.63f, amplitude = 0.025f, waves = 0.6f, phase = 1.2f),
        Headland(Color(0xFF2A1D45), top = 0.44f, reach = 0.42f, base = 0.63f),
        Hills(Color(0xFF1C1431), baseline = 0.96f, amplitude = 0.03f, waves = 0.6f, phase = 1f),
    ),
    clouds = listOf(
        CloudSpec(left = 0.52f, top = 0.12f, width = 0.26f),
        CloudSpec(left = 0.08f, top = 0.27f, width = 0.2f),
    ),
    cloudColor = Color(0x99FFC6B5),
    water = Water(top = Color(0xFFE08A7E), bottom = Color(0xFF2C2352), reflectedRidges = 2),
)

private val NightCity = SceneSpec(
    sky = listOf(Color(0xFF060A1C), Color(0xFF121947), Color(0xFF2B2C69), Color(0xFF4B3D7C)),
    horizon = 0.74f,
    body = Celestial(x = 0.78f, y = 0.17f, radius = 0.065f, core = Color(0xFFF4F0E2), glow = Color(0xFF8C9CFF)),
    ridges = listOf(
        Skyline(Color(0xFF262D60), baseline = 0.74f, height = 0.36f, seed = 11, detailColor = Color(0x66FFD27A)),
        Skyline(Color(0xFF10142F), baseline = 0.86f, height = 0.3f, seed = 23, detailColor = Color(0xE6FFD27A)),
    ),
    stars = true,
)

private val EmberAlert = SceneSpec(
    sky = listOf(Color(0xFF2A0508), Color(0xFF6B0F15), Color(0xFFBE301F), Color(0xFFEE772B), Color(0xFFFFB04A)),
    horizon = 0.62f,
    body = Celestial(x = 0.5f, y = 0.56f, radius = 0.15f, core = Color(0xFFFFE3A3), glow = Color(0xFFFF7A2E)),
    ridges = listOf(
        Hills(Color(0xFF7C1B15), baseline = 0.62f, amplitude = 0.045f, waves = 1.2f, phase = 0.5f),
        Hills(Color(0xFF4F0E0F), baseline = 0.73f, amplitude = 0.055f, waves = 0.9f, phase = 2.1f),
        Hills(Color(0xFF2A0609), baseline = 0.87f, amplitude = 0.05f, waves = 1.15f, phase = 3.7f),
    ),
)

private val MintMeadow = SceneSpec(
    sky = listOf(Color(0xFF67C3B4), Color(0xFFB7E6D8), Color(0xFFEEF9EC)),
    horizon = 0.6f,
    body = Celestial(x = 0.72f, y = 0.22f, radius = 0.095f, core = Color(0xFFFFFDF2), glow = Color(0xFFFFEFAE)),
    ridges = listOf(
        Hills(Color(0xFFACDDB2), baseline = 0.59f, amplitude = 0.05f, waves = 1f, phase = 0.8f),
        Hills(Color(0xFF78C28C), baseline = 0.69f, amplitude = 0.055f, waves = 1.3f, phase = 2f),
        Hills(Color(0xFF409C68), baseline = 0.8f, amplitude = 0.05f, waves = 0.9f, phase = 3.3f),
        Hills(Color(0xFF236B45), baseline = 0.92f, amplitude = 0.04f, waves = 1.4f, phase = 4.1f),
    ),
    clouds = listOf(
        CloudSpec(left = 0.08f, top = 0.1f, width = 0.28f),
        CloudSpec(left = 0.5f, top = 0.05f, width = 0.2f),
    ),
    cloudColor = Color(0xD9FFFFFF),
)

@Preview(name = "Scenes", widthDp = 360, heightDp = 400)
@Composable
private fun SceneArtPreview() {
    Column(
        modifier = Modifier.padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Scene.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                row.forEach { scene ->
                    SceneArt(
                        scene = scene,
                        modifier = Modifier
                            .size(width = 100.dp, height = 170.dp)
                            .clip(RoundedCornerShape(Radii.md)),
                    )
                }
            }
        }
    }
}
