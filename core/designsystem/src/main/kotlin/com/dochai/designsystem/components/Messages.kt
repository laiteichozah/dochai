package com.dochai.designsystem.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dochai.designsystem.R
import com.dochai.designsystem.theme.DochaiTheme
import com.dochai.designsystem.theme.Radii
import com.dochai.designsystem.theme.Spacing

enum class BubbleRole { USER, ASSISTANT, NOTICE }

/**
 * A message bubble: radius 22 with a 6dp tail corner on the sender's side (start/end aware, so it mirrors in RTL).
 * Long-press (or the TalkBack actions menu) offers Copy / Share / Delete.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(
    text: String,
    role: BubbleRole,
    modifier: Modifier = Modifier,
    onCopy: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    below: (@Composable () -> Unit)? = null,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val extras = DochaiTheme.extras
    val big = Radii.bubble
    val tail = Radii.bubbleTail
    val shape = when (role) {
        BubbleRole.USER -> RoundedCornerShape(topStart = big, topEnd = big, bottomEnd = tail, bottomStart = big)
        BubbleRole.ASSISTANT -> RoundedCornerShape(topStart = big, topEnd = big, bottomEnd = big, bottomStart = tail)
        BubbleRole.NOTICE -> RoundedCornerShape(big)
    }
    val container = when (role) {
        BubbleRole.USER -> extras.userBubble
        BubbleRole.ASSISTANT -> MaterialTheme.colorScheme.surfaceContainerHigh
        BubbleRole.NOTICE -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val content = when (role) {
        BubbleRole.USER -> extras.onUserBubble
        BubbleRole.ASSISTANT -> MaterialTheme.colorScheme.onSurface
        BubbleRole.NOTICE -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val who = stringResource(
        when (role) {
            BubbleRole.USER -> R.string.ds_message_you
            BubbleRole.ASSISTANT -> R.string.ds_message_assistant
            BubbleRole.NOTICE -> R.string.ds_message_notice
        },
    )
    val copy = stringResource(R.string.ds_action_copy)
    val share = stringResource(R.string.ds_action_share)
    val delete = stringResource(R.string.ds_action_delete)
    val actions = buildList {
        onCopy?.let { add(CustomAccessibilityAction(copy) { it(); true }) }
        onShare?.let { add(CustomAccessibilityAction(share) { it(); true }) }
        onDelete?.let { add(CustomAccessibilityAction(delete) { it(); true }) }
    }
    val hasMenu = actions.isNotEmpty()
    val align = when (role) {
        BubbleRole.USER -> Alignment.End
        BubbleRole.ASSISTANT -> Alignment.Start
        BubbleRole.NOTICE -> Alignment.CenterHorizontally
    }
    Column(
        modifier.fillMaxWidth().padding(vertical = Spacing.xxs),
        horizontalAlignment = align,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Box {
            Surface(
                shape = shape,
                color = container,
                contentColor = content,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "$who: $text"
                        customActions = actions
                    }
                    .then(
                        if (hasMenu) Modifier.combinedClickable(onClick = {}, onLongClick = { menuOpen = true }) else Modifier,
                    ),
            ) {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    textAlign = if (role == BubbleRole.NOTICE) TextAlign.Center else TextAlign.Start,
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                onCopy?.let { DropdownMenuItem(text = { Text(copy) }, onClick = { menuOpen = false; it() }) }
                onShare?.let { DropdownMenuItem(text = { Text(share) }, onClick = { menuOpen = false; it() }) }
                onDelete?.let { DropdownMenuItem(text = { Text(delete) }, onClick = { menuOpen = false; it() }) }
            }
        }
        below?.invoke()
    }
}

/**
 * An assistant message shown as its result card instead of a bubble plus a card repeating the same sentence. [text] is the reply's
 * sentence: TalkBack reads it, and Copy / Share use it, exactly as for a bubble. Long-press and the TalkBack actions menu offer the
 * same Copy / Share / Delete.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CardMessage(
    text: String,
    modifier: Modifier = Modifier,
    onCopy: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    card: @Composable () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val who = stringResource(R.string.ds_message_assistant)
    val copy = stringResource(R.string.ds_action_copy)
    val share = stringResource(R.string.ds_action_share)
    val delete = stringResource(R.string.ds_action_delete)
    val actions = buildList {
        onCopy?.let { add(CustomAccessibilityAction(copy) { it(); true }) }
        onShare?.let { add(CustomAccessibilityAction(share) { it(); true }) }
        onDelete?.let { add(CustomAccessibilityAction(delete) { it(); true }) }
    }
    Box(
        modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xxs)
            .clearAndSetSemantics {
                contentDescription = "$who: $text"
                customActions = actions
            }
            .then(if (actions.isNotEmpty()) Modifier.combinedClickable(onClick = {}, onLongClick = { menuOpen = true }) else Modifier),
    ) {
        card()
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            onCopy?.let { DropdownMenuItem(text = { Text(copy) }, onClick = { menuOpen = false; it() }) }
            onShare?.let { DropdownMenuItem(text = { Text(share) }, onClick = { menuOpen = false; it() }) }
            onDelete?.let { DropdownMenuItem(text = { Text(delete) }, onClick = { menuOpen = false; it() }) }
        }
    }
}
