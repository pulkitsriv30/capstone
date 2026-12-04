package com.example.ai_assistive_navigation_app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.sp
import com.example.ai_assistive_navigation_app.R

private val GoogleFontsProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs,
)

private val PlusJakartaSans = GoogleFont("Plus Jakarta Sans")

/**
 * Downloaded through Google Play services on first use. Until it arrives, or on a device without
 * Play services, Compose draws the platform sans-serif, so text is never blank.
 */
private val JakartaFamily = FontFamily(
    Font(googleFont = PlusJakartaSans, fontProvider = GoogleFontsProvider, weight = FontWeight.Normal),
    Font(googleFont = PlusJakartaSans, fontProvider = GoogleFontsProvider, weight = FontWeight.Medium),
    Font(googleFont = PlusJakartaSans, fontProvider = GoogleFontsProvider, weight = FontWeight.SemiBold),
    Font(googleFont = PlusJakartaSans, fontProvider = GoogleFontsProvider, weight = FontWeight.Bold),
)

// Built on Material's defaults so their platform and line-height settings carry over. Sizes sit a
// step above Material's for low-vision readers; display sizes are tracked slightly tight.
private val Defaults = Typography()

internal val AppTypography = Typography(
    displayLarge = Defaults.displayLarge.copy(
        fontFamily = JakartaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-1).sp,
    ),
    displayMedium = Defaults.displayMedium.copy(
        fontFamily = JakartaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.8).sp,
    ),
    displaySmall = Defaults.displaySmall.copy(
        fontFamily = JakartaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineLarge = Defaults.headlineLarge.copy(
        fontFamily = JakartaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = Defaults.headlineMedium.copy(
        fontFamily = JakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineSmall = Defaults.headlineSmall.copy(
        fontFamily = JakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = Defaults.titleLarge.copy(
        fontFamily = JakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp,
    ),
    titleMedium = Defaults.titleMedium.copy(
        fontFamily = JakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = Defaults.titleSmall.copy(
        fontFamily = JakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    bodyLarge = Defaults.bodyLarge.copy(
        fontFamily = JakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyMedium = Defaults.bodyMedium.copy(
        fontFamily = JakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
    ),
    bodySmall = Defaults.bodySmall.copy(
        fontFamily = JakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    labelLarge = Defaults.labelLarge.copy(
        fontFamily = JakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = Defaults.labelMedium.copy(
        fontFamily = JakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = Defaults.labelSmall.copy(
        fontFamily = JakartaFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
)
