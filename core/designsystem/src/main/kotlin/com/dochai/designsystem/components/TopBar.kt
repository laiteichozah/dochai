package com.dochai.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dochai.designsystem.theme.DochaiText
import com.dochai.designsystem.theme.DochaiTheme
import com.dochai.designsystem.theme.Spacing

enum class ReadinessKind { READY, INCOMPLETE, DOWNLOADING }

/**
 * "Offline ready" (forest), "Setup incomplete" (gold) or "Downloading 42%". Never relies on color alone:
 * each state has its own icon and text. [onClick] is null while there is nothing to open (Phase 1).
 */
@Composable
fun ReadinessChip(label: String, kind: ReadinessKind, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val extras = DochaiTheme.extras
    val (container, content) = when (kind) {
        ReadinessKind.READY -> extras.successContainer to extras.success
        ReadinessKind.INCOMPLETE -> MaterialTheme.colorScheme.surfaceContainerHigh to extras.attention
        ReadinessKind.DOWNLOADING -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.primary
    }
    val icon = when (kind) {
        ReadinessKind.READY -> Icons.Filled.Check
        ReadinessKind.INCOMPLETE -> Icons.Filled.Warning
        ReadinessKind.DOWNLOADING -> Icons.Filled.Refresh
    }
    val chipModifier = modifier.heightIn(min = 32.dp).semantics { contentDescription = label }
    val inner: @Composable () -> Unit = {
        Row(
            Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = content, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    val shape = CircleShape
    val border = BorderStroke(1.dp, content.copy(alpha = 0.35f))
    if (onClick != null) {
        Surface(onClick = onClick, modifier = chipModifier, shape = shape, color = container, border = border, content = inner)
    } else {
        Surface(modifier = chipModifier, shape = shape, color = container, border = border, content = inner)
    }
}

/** Wordmark on the left, readiness chip beneath it, optional actions on the right. */
@Composable
fun DochaiTopBar(
    wordmark: String,
    readinessLabel: String,
    readinessKind: ReadinessKind,
    modifier: Modifier = Modifier,
    onReadinessClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(wordmark, style = DochaiText.Wordmark, color = MaterialTheme.colorScheme.primary)
            ReadinessChip(readinessLabel, readinessKind, onClick = onReadinessClick)
        }
        Spacer(Modifier.width(Spacing.xs))
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}
