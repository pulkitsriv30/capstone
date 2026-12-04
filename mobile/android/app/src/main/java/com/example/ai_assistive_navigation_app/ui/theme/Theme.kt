package com.example.ai_assistive_navigation_app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/**
 * The app's colour roles, read through [AppTheme.colors].
 *
 * Every text pairing named here meets WCAG AA (4.5:1) in both themes. [accent] is for fills and
 * graphics: text on it uses [onAccent], and text on the background uses [ink], because accent-
 * coloured text on the light background falls below 4.5:1.
 */
@Immutable
data class AppColors(
    /** Behind every screen. */
    val background: Color,
    /** Cards and sheets on [background]. */
    val surface: Color,
    /** Controls and nested panels that sit on [surface], such as fields and selected rows. */
    val surfaceRaised: Color,
    /** Primary text and icons on [background], [surface] and [surfaceRaised]. */
    val ink: Color,
    /** Secondary text, still at least 4.5:1 on every surface. */
    val inkMuted: Color,
    /** Text and icons over imagery or the camera, always on a scrim or a [glass] panel. */
    val inkOnImage: Color,
    /** The single brand colour, sunset coral: fills, selection, focus and the mic orb. */
    val accent: Color,
    /** Text and icons on [accent]. */
    val onAccent: Color,
    /** A soft tint of [accent] for highlights; text on it uses [ink]. */
    val accentSoft: Color,
    /** Positive status such as connected or found; readable as text on every surface. */
    val success: Color,
    /** Cautionary status; readable as text on every surface. */
    val warning: Color,
    /** Errors, SOS and recording; readable as text on every surface. */
    val danger: Color,
    /** Text and icons on [danger]. */
    val onDanger: Color,
    /** The floating bottom bar. */
    val navBar: Color,
    /** Emphasised content on [navBar]. */
    val onNavBar: Color,
    /** Unselected icons on [navBar]. */
    val onNavBarMuted: Color,
    /** Translucent dark panel over imagery; [inkOnImage] on it stays above 4.5:1 even over white. */
    val glass: Color,
    /** Hairline edge of [glass] panels. */
    val glassBorder: Color,
    /** Borders that identify a control, at least 3:1 against [background] and [surface]. */
    val outline: Color,
)

/** Provided by [AssistiveTheme]; reading it outside the theme is a programming error. */
val LocalAppColors: ProvidableCompositionLocal<AppColors> = staticCompositionLocalOf {
    error("No AppColors provided. Wrap the UI in AssistiveTheme.")
}

object AppTheme {
    val colors: AppColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAppColors.current
}

@Composable
fun AssistiveTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkAppColors else LightAppColors
    val colorScheme = remember(darkTheme) { colors.toColorScheme(darkTheme) }
    CompositionLocalProvider(LocalAppColors provides colors) {
        MaterialTheme(colorScheme = colorScheme, shapes = AppShapes, typography = AppTypography) {
            // Material sets a content colour only inside a Surface. Defaulting the rest to ink keeps
            // text drawn straight on the background from coming out black in the dark theme.
            CompositionLocalProvider(LocalContentColor provides colors.ink, content = content)
        }
    }
}

private const val ERROR_CONTAINER_TINT = 0.14f
private const val OUTLINE_VARIANT_MIX = 0.35f

private fun AppColors.toColorScheme(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentSoft,
        onPrimaryContainer = ink,
        inversePrimary = accent,
        secondary = navBar,
        onSecondary = onNavBar,
        secondaryContainer = surfaceRaised,
        onSecondaryContainer = ink,
        tertiary = success,
        onTertiary = readableOn(success),
        tertiaryContainer = surfaceRaised,
        onTertiaryContainer = ink,
        background = background,
        onBackground = ink,
        surface = surface,
        onSurface = ink,
        surfaceVariant = surfaceRaised,
        onSurfaceVariant = inkMuted,
        // Material tints elevated surfaces with surfaceTint; tinting with the surface itself keeps
        // cards neutral instead of washing them coral.
        surfaceTint = surface,
        inverseSurface = navBar,
        inverseOnSurface = onNavBar,
        error = danger,
        onError = onDanger,
        errorContainer = lerp(surface, danger, ERROR_CONTAINER_TINT),
        onErrorContainer = ink,
        outline = outline,
        outlineVariant = lerp(background, outline, OUTLINE_VARIANT_MIX),
        scrim = Color.Black,
        surfaceBright = surface,
        surfaceDim = background,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surface,
        surfaceContainerHighest = surfaceRaised,
    )
}

/** Material component shapes on the same generous radii as the cards. */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(Radii.sm),
    medium = RoundedCornerShape(Radii.md),
    large = RoundedCornerShape(Radii.lg),
    extraLarge = RoundedCornerShape(Radii.xl),
)
