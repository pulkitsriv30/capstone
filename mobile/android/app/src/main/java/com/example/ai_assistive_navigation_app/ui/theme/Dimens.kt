package com.example.ai_assistive_navigation_app.ui.theme

import androidx.compose.ui.unit.dp

/** Spacing scale. Lay screens out with these steps rather than ad-hoc values. */
object Spacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp
}

/** Corner radii, from small controls up to hero imagery. */
object Radii {
    val sm = 12.dp
    val md = 20.dp
    val lg = 28.dp
    val xl = 36.dp
}

/**
 * Smallest width and height of anything tappable. Larger than Material's 48dp because the
 * primary users have low vision or find precise touches hard.
 */
val MinTouchTarget = 56.dp

/**
 * Bottom padding a screen leaves so its last content clears the floating PillBottomBar:
 * the 72dp bar, its 16dp bottom margin and 24dp of breathing room.
 */
val BottomBarClearance = 112.dp
