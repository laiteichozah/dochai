package com.dochai.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dochai.designsystem.icons.DochaiIcons
import com.dochai.designsystem.theme.DochaiText
import com.dochai.designsystem.theme.DochaiTheme
import com.dochai.designsystem.theme.Motion
import com.dochai.designsystem.theme.Radii
import com.dochai.designsystem.theme.Spacing
import com.dochai.designsystem.theme.isReducedMotion

/** The frame every result card shares: tonal surface, 16dp radius, hairline border. */
@Composable
fun ResultCardFrame(
    modifier: Modifier = Modifier,
    description: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = description },
        shape = RoundedCornerShape(Radii.card),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { content() }
    }
}

@Composable
private fun CardLabel(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun TimeCard(title: String, display: String, modifier: Modifier = Modifier) {
    ResultCardFrame(modifier, "$title, $display") {
        CardLabel(DochaiIcons.History, title)
        Text(display, style = DochaiText.ResultValue, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun DateCard(title: String, weekday: String, date: String, modifier: Modifier = Modifier) {
    ResultCardFrame(modifier, "$title, $weekday, $date") {
        CardLabel(Icons.Filled.DateRange, title)
        Text(weekday, style = DochaiText.ResultValue, color = MaterialTheme.colorScheme.onSurface)
        Text(date, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Level ring + percentage. The state is also written out and iconified, never color alone. */
@Composable
fun BatteryCard(
    title: String,
    levelPercent: Int,
    statusLine: String,
    charging: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduced = isReducedMotion(LocalContext.current)
    val sweep by animateFloatAsState(
        targetValue = levelPercent / 100f,
        animationSpec = tween(if (reduced) 0 else Motion.Long, easing = Motion.EmphasizedIn),
        label = "battery-ring",
    )
    val track = MaterialTheme.colorScheme.outlineVariant
    val low = levelPercent <= 15 && !charging
    val ring = if (low) MaterialTheme.colorScheme.error else if (charging) DochaiTheme.extras.success else MaterialTheme.colorScheme.primary
    ResultCardFrame(modifier, "$title, $statusLine") {
        CardLabel(DochaiIcons.Bolt.takeIf { charging } ?: Icons.Filled.Info, title)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(72.dp)) {
                    val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                    val inset = stroke.width / 2
                    val arc = Size(size.width - stroke.width, size.height - stroke.width)
                    drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = stroke)
                    drawArc(ring, -90f, 360f * sweep, false, Offset(inset, inset), arc, style = stroke)
                }
                Text("$levelPercent%", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            Text(statusLine, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun AppLaunchCard(label: String, statusText: String, failed: Boolean, modifier: Modifier = Modifier) {
    ResultCardFrame(modifier, "$statusText") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        label.firstOrNull()?.uppercase() ?: "?",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(statusText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                if (failed) Icons.Filled.Warning else Icons.Filled.Check,
                contentDescription = null,
                tint = if (failed) MaterialTheme.colorScheme.error else DochaiTheme.extras.success,
            )
        }
    }
}

/**
 * Choice chips for "which one?" and "did you mean?". [enabled] is false once the user has moved on.
 * [details] gives an optional second line per chip (same index as [choices]) so choices that share a label can be told apart by text,
 * never by color alone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClarificationCard(
    prompt: String,
    choices: List<String>,
    onChoice: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    details: List<String?> = emptyList(),
) {
    ResultCardFrame(modifier, prompt) {
        Text(prompt, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            choices.forEachIndexed { index, label ->
                val detail = details.getOrNull(index)
                AssistChip(
                    onClick = { onChoice(index) },
                    label = {
                        if (detail == null) {
                            Text(label)
                        } else {
                            Column(Modifier.padding(vertical = Spacing.xxs)) {
                                Text(label)
                                Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    },
                    enabled = enabled,
                )
            }
        }
    }
}

@Composable
fun ConfirmationCard(
    summary: String,
    confirmLabel: String,
    cancelLabel: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    ResultCardFrame(modifier, summary) {
        CardLabel(Icons.Filled.Lock, summary)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Button(onClick = onConfirm, enabled = enabled) { Text(confirmLabel) }
            OutlinedButton(onClick = onCancel, enabled = enabled) { Text(cancelLabel) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HelpCard(intro: String, examples: List<String>, onExample: (Int) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    ResultCardFrame(modifier, intro) {
        Text(intro, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            examples.forEachIndexed { i, label -> AssistChip(onClick = { onExample(i) }, label = { Text(label) }, enabled = enabled) }
        }
    }
}

/** "I work offline, so I can't check the weather" plus what Dochai can do instead. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfflineLimitCard(
    message: String,
    alternatives: List<String>,
    onAlternative: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    ResultCardFrame(modifier, message) {
        CardLabel(Icons.Filled.Info, message)
        if (alternatives.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                alternatives.forEachIndexed { i, label -> AssistChip(onClick = { onAlternative(i) }, label = { Text(label) }, enabled = enabled) }
            }
        }
    }
}

@Composable
fun ErrorCard(message: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Surface(
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = message },
        shape = RoundedCornerShape(Radii.card),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Icon(Icons.Filled.Warning, contentDescription = null)
            Text(message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            if (actionLabel != null && onAction != null) TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

