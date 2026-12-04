package com.example.ai_assistive_navigation_app.ui.components

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.ai_assistive_navigation_app.ui.theme.AppTheme
import com.example.ai_assistive_navigation_app.ui.theme.AssistiveTheme
import com.example.ai_assistive_navigation_app.ui.theme.MinTouchTarget
import com.example.ai_assistive_navigation_app.ui.theme.Radii
import com.example.ai_assistive_navigation_app.ui.theme.Spacing

private val BarHeight = 72.dp
private val BarInnerPadding = 8.dp
private val BarElevation = 12.dp
private val BarMaxWidth = 560.dp
private val TabPadding = 16.dp
private val TabIconSize = 24.dp

/** One destination in [PillBottomBar]. [label] is also what TalkBack reads for the tab. */
data class BottomNavItem(val route: String, val label: String, val icon: ImageVector)

/**
 * The floating navigation pill: a deep-ink bar inset [Spacing.md] from the sides and bottom, above
 * the system navigation bar, which is where BottomBarClearance expects it. The side inset shrinks
 * only when the screen is too narrow for every tab at its minimum target.
 *
 * The selected tab grows into an accent pill that shows its label beside the icon when the label
 * fits; on narrow phones with five tabs it stays an icon-only pill rather than truncate the word.
 * Every tab keeps at least a [MinTouchTarget] square, and each is a TalkBack tab
 * ("Home, tab, 1 of 5, selected").
 */
@Composable
fun PillBottomBar(
    items: List<BottomNavItem>,
    selectedRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(Radii.xl)
    BoxWithConstraints(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        // The side inset gives way before any tab drops below its minimum target, which happens on
        // narrow screens such as a phone set to the largest display size.
        val tabsMinWidth = MinTouchTarget * items.size + BarInnerPadding * 2
        val sideInset = ((maxWidth - tabsMinWidth) / 2).coerceIn(0.dp, Spacing.md)
        Row(
            modifier = Modifier
                .padding(start = sideInset, end = sideInset, bottom = Spacing.md)
                .widthIn(max = BarMaxWidth)
                .fillMaxWidth()
                .heightIn(min = BarHeight)
                .shadow(elevation = BarElevation, shape = shape)
                .background(colors.navBar, shape)
                .padding(horizontal = BarInnerPadding)
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                val selected = item.route == selectedRoute
                PillTab(
                    item = item,
                    selected = selected,
                    onClick = { onSelect(item.route) },
                    // Unselected tabs keep exactly the minimum target, so the selected one gets all
                    // the width that is left for its label.
                    modifier = if (selected) Modifier.weight(1f, fill = false) else Modifier.width(MinTouchTarget),
                )
            }
        }
    }
}

@Composable
private fun PillTab(
    item: BottomNavItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    val container by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.accent.copy(alpha = 0f),
        label = "tabContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) colors.onAccent else colors.onNavBarMuted,
        label = "tabContent",
    )
    Row(
        modifier = modifier
            .heightIn(min = MinTouchTarget)
            .clip(CircleShape)
            .background(container)
            .selectable(
                selected = selected,
                interactionSource = null,
                indication = ripple(color = colors.onNavBar),
                role = Role.Tab,
                onClick = onClick,
            )
            // The label is not always drawn, so the tab always carries its name.
            .semantics { contentDescription = item.label }
            .padding(horizontal = TabPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(TabIconSize),
        )
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
            exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start),
        ) {
            ShowIfFits {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = content,
                    maxLines = 1,
                    modifier = Modifier.padding(start = Spacing.xs),
                )
            }
        }
    }
}

/** Lays [content] out at its natural width, or not at all when that is wider than the space given. */
@Composable
private fun ShowIfFits(content: @Composable () -> Unit) {
    Layout(content = content) { measurables, constraints ->
        val placeable = measurables.firstOrNull()
            ?.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
        if (placeable == null || placeable.width > constraints.maxWidth) {
            layout(0, 0) {}
        } else {
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }
    }
}

@Preview(name = "Bottom bar, 300dp (largest display size)", widthDp = 300)
@Preview(name = "Bottom bar, 360dp", widthDp = 360)
@Preview(name = "Bottom bar, 412dp", widthDp = 412)
@Preview(name = "Bottom bar, dark", widthDp = 412, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PillBottomBarPreview() {
    val items = listOf(
        BottomNavItem("home", "Home", Icons.Rounded.Home),
        BottomNavItem("assist", "Assist", Icons.Rounded.CameraAlt),
        BottomNavItem("history", "History", Icons.Rounded.History),
        BottomNavItem("sos", "SOS", Icons.Rounded.Warning),
        BottomNavItem("settings", "Settings", Icons.Rounded.Settings),
    )
    var selected by remember { mutableStateOf("history") }
    AssistiveTheme {
        Box(Modifier.background(AppTheme.colors.background)) {
            PillBottomBar(items = items, selectedRoute = selected, onSelect = { selected = it })
        }
    }
}
