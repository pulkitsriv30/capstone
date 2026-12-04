package com.example.ai_assistive_navigation_app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

private val InkBlack = Color(0xFF12151A)
private val White = Color(0xFFFFFFFF)

/*
 * Every pairing promised by the AppColors docs was checked against WCAG 2.x in both themes:
 * text roles reach at least 4.5:1 on background, surface and surfaceRaised, and outline at least
 * 3:1. Glass is 62% ink, which keeps white text at 5.3:1 even over a pure white image; a lighter
 * glass would look airier but fail over bright camera frames.
 */

internal val LightAppColors = AppColors(
    background = Color(0xFFF7F5F0),
    surface = White,
    surfaceRaised = Color(0xFFEEEBE4),
    ink = InkBlack,
    inkMuted = Color(0xFF565C67),
    inkOnImage = White,
    accent = Color(0xFFFF6A3D),
    onAccent = InkBlack,
    accentSoft = Color(0xFFFFE1D4),
    success = Color(0xFF17683F),
    warning = Color(0xFF7F5100),
    danger = Color(0xFFBE2A1F),
    onDanger = White,
    navBar = Color(0xFF14171D),
    onNavBar = White,
    onNavBarMuted = Color(0xFFA3A9B4),
    glass = Color(0x9E0E1116),
    glassBorder = Color(0x2EFFFFFF),
    outline = Color(0xFF767C86),
)

internal val DarkAppColors = AppColors(
    background = Color(0xFF0E1014),
    surface = Color(0xFF181B21),
    surfaceRaised = Color(0xFF23272F),
    ink = Color(0xFFF3F0E9),
    inkMuted = Color(0xFFA9B0BB),
    inkOnImage = White,
    accent = Color(0xFFFF7A4D),
    onAccent = InkBlack,
    accentSoft = Color(0xFF4A2B21),
    success = Color(0xFF5CCF8F),
    warning = Color(0xFFF2B851),
    danger = Color(0xFFFF6B73),
    onDanger = Color(0xFF1A0709),
    // Lifted off the near-black background so the floating bar still reads as a separate layer.
    navBar = Color(0xFF262A33),
    onNavBar = White,
    onNavBarMuted = Color(0xFFA3A9B4),
    glass = Color(0x9E0E1116),
    glassBorder = Color(0x2EFFFFFF),
    outline = Color(0xFF6E7581),
)

/**
 * Near-black or white, whichever contrasts more with [background]. For text and icons on fills
 * whose colour is chosen at runtime, such as status chips; every status and accent fill in both
 * themes reaches at least 4.5:1 with the colour this returns.
 */
internal fun readableOn(background: Color): Color =
    if (contrastRatio(White, background) >= contrastRatio(InkBlack, background)) White else InkBlack

private fun contrastRatio(first: Color, second: Color): Float {
    val a = first.luminance() + 0.05f
    val b = second.luminance() + 0.05f
    return if (a > b) a / b else b / a
}
