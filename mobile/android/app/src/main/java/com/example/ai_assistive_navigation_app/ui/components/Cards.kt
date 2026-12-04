package com.example.ai_assistive_navigation_app.ui.components

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ai_assistive_navigation_app.ui.theme.AppTheme
import com.example.ai_assistive_navigation_app.ui.theme.AssistiveTheme
import com.example.ai_assistive_navigation_app.ui.theme.Radii
import com.example.ai_assistive_navigation_app.ui.theme.Spacing

/** Width of card and pill outlines. */
internal val Hairline = 1.dp

private const val PRESSED_SCALE = 0.97f
private val ActionCardWidth = 168.dp
private val ActionCardHeight = 220.dp
private val ActionIconSize = 48.dp

// Hero scrim: clear across the sky, deepening to about 70% black at the bottom edge.
private val HeroScrim = Brush.verticalGradient(
    0f to Color.Transparent,
    0.35f to Color.Black.copy(alpha = 0.05f),
    1f to Color.Black.copy(alpha = 0.7f),
)

// Behind card text: at least 55% black wherever text sits, which keeps white text above 4.5:1
// even over a pure white sky.
private val TextScrimFloor = Color.Black.copy(alpha = 0.55f)
private val TextScrimDeep = Color.Black.copy(alpha = 0.72f)

/**
 * A large image card: a slowly drifting [SceneArt] landscape under a bottom scrim, with [content]
 * drawn on top. Text in [content] defaults to [AppTheme]'s inkOnImage; keep it on the scrim or a
 * [GlassSurface].
 *
 * With [onClick] the whole card is one button that shrinks slightly while pressed, and its
 * content is merged into a single TalkBack stop. Without it the card is a plain container whose
 * content keeps its own semantics, unless [contentDescription] asks for one merged description.
 */
@Composable
fun HeroCard(
    scene: Scene,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(Radii.xl)
    val interactionSource = remember { MutableInteractionSource() }
    val scale by animatePressScale(interactionSource)
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .then(
                if (onClick == null) {
                    Modifier
                } else {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = ripple(color = colors.inkOnImage),
                        role = Role.Button,
                        onClick = onClick,
                    )
                },
            )
            .then(
                if (contentDescription == null) {
                    Modifier
                } else {
                    Modifier.semantics(mergeDescendants = true) { this.contentDescription = contentDescription }
                },
            ),
    ) {
        SceneArt(scene = scene, modifier = Modifier.matchParentSize(), animated = true)
        Box(
            Modifier
                .matchParentSize()
                .background(HeroScrim),
        )
        CompositionLocalProvider(LocalContentColor provides colors.inkOnImage) {
            content()
        }
    }
}

/**
 * A tappable image card, about 168 x 220dp: a glass icon badge at the top and the [title] and
 * [subtitle] in white on a scrim at the bottom. The card grows taller rather than cut text off at
 * large font sizes, and TalkBack reads it as one button: "title, subtitle".
 */
@Composable
fun ActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    scene: Scene,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(Radii.lg)
    val interactionSource = remember { MutableInteractionSource() }
    val scale by animatePressScale(interactionSource)
    Box(
        // A width or height in the caller's modifier comes first and wins over these defaults.
        modifier = modifier
            .width(ActionCardWidth)
            .heightIn(min = ActionCardHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = colors.inkOnImage),
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        SceneArt(scene = scene, modifier = Modifier.matchParentSize())
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ActionCardHeight),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            GlassSurface(
                modifier = Modifier
                    .padding(Spacing.md)
                    .size(ActionIconSize),
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.inkOnImage,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .textScrim(fadeHeight = Spacing.xl)
                    .padding(start = Spacing.md, top = Spacing.xl, end = Spacing.md, bottom = Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.inkOnImage)
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.inkOnImage)
            }
        }
    }
}

/**
 * A dark translucent panel for content over imagery or the camera. Its tint keeps inkOnImage
 * text above 4.5:1 even over a white image, and that colour is the default for text and icons
 * inside. It takes no touches itself, so presses pass through to whatever lies beneath.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(Radii.md),
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = AppTheme.colors
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.glass)
            .border(width = Hairline, color = colors.glassBorder, shape = shape),
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.inkOnImage) {
            content()
        }
    }
}

/** A plain surface card on the screen background, for lists, settings groups and details. */
@Composable
fun InfoCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(Radii.lg)
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surface)
            .border(width = Hairline, color = MaterialTheme.colorScheme.outlineVariant, shape = shape)
            .padding(Spacing.md),
        content = content,
    )
}

@Composable
private fun animatePressScale(interactionSource: InteractionSource): State<Float> {
    val pressed by interactionSource.collectIsPressedAsState()
    return animateFloatAsState(targetValue = if (pressed) PRESSED_SCALE else 1f, label = "pressScale")
}

/** Fades in from clear over [fadeHeight], then stays at least [TextScrimFloor] behind the text. */
private fun Modifier.textScrim(fadeHeight: Dp): Modifier = drawWithCache {
    val fade = if (size.height > 0f) (fadeHeight.toPx() / size.height).coerceIn(0f, 1f) else 0f
    val brush = Brush.verticalGradient(
        0f to Color.Transparent,
        fade to TextScrimFloor,
        1f to TextScrimDeep,
    )
    onDrawBehind { drawRect(brush) }
}

@Preview(name = "Cards", widthDp = 380, heightDp = 860)
@Preview(name = "Cards, dark", widthDp = 380, heightDp = 860, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CardsPreview() {
    AssistiveTheme {
        Column(
            modifier = Modifier
                .background(AppTheme.colors.background)
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            HeroCard(
                scene = Scene.ALPINE_LAKE,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp),
            ) {
                GlassSurface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(Spacing.md),
                ) {
                    Text(
                        text = "Your keys are on the table, two steps to your left.",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(Spacing.md),
                    )
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                ActionCard(
                    title = "Describe surroundings",
                    subtitle = "Hear what is around you",
                    icon = Icons.Rounded.Visibility,
                    scene = Scene.DAWN_DUNES,
                    onClick = {},
                )
                ActionCard(
                    title = "Live camera assist",
                    subtitle = "Ask with the camera open",
                    icon = Icons.Rounded.CameraAlt,
                    scene = Scene.NIGHT_CITY,
                    onClick = {},
                )
            }
            InfoCard(modifier = Modifier.fillMaxWidth()) {
                Text(text = "Recent", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "A hallway with a closed door at the far end.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.inkMuted,
                )
            }
        }
    }
}
