package com.example.ai_assistive_navigation_app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ai_assistive_navigation_app.ui.theme.AppTheme
import com.example.ai_assistive_navigation_app.ui.theme.AssistiveTheme
import com.example.ai_assistive_navigation_app.ui.theme.MinTouchTarget
import com.example.ai_assistive_navigation_app.ui.theme.Spacing

private val ChevronSize = 20.dp

/**
 * A section title, marked as a TalkBack heading so readers can jump between sections, with an
 * optional text action such as "See all" at the end. The action shows only when both
 * [actionLabel] and [onAction] are given.
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = AppTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.ink,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.width(Spacing.xs))
            TextButton(
                onClick = onAction,
                modifier = Modifier
                    .heightIn(min = MinTouchTarget)
                    .widthIn(min = MinTouchTarget),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.ink),
                contentPadding = PaddingValues(start = Spacing.sm, end = Spacing.xs),
            ) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(ChevronSize),
                )
            }
        }
    }
}

@Preview(name = "Section header", widthDp = 360)
@Composable
private fun SectionHeaderPreview() {
    AssistiveTheme {
        Column(
            modifier = Modifier
                .background(AppTheme.colors.background)
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            SectionHeader(title = "Recent", actionLabel = "See all", onAction = {})
            SectionHeader(title = "Quick actions")
        }
    }
}
