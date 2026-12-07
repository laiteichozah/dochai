package com.dochai.feature.assistant

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dochai.designsystem.components.BubbleRole
import com.dochai.designsystem.components.Composer
import com.dochai.designsystem.components.DochaiTopBar
import com.dochai.designsystem.components.GreetingHeader
import com.dochai.designsystem.components.LoadingState
import com.dochai.designsystem.components.CardMessage
import com.dochai.designsystem.components.MessageBubble
import com.dochai.designsystem.components.ReadinessKind
import com.dochai.designsystem.components.SuggestionChipsRow
import com.dochai.designsystem.components.rememberDochaiHaptics
import com.dochai.designsystem.theme.Spacing
import com.dochai.designsystem.theme.isReducedMotion
import com.dochai.domain.history.MessageRole
import com.dochai.domain.model.Choice
import kotlinx.coroutines.launch
import java.time.LocalTime

/** Stateful entry point: wires the ViewModel to the stateless [AssistantScreen]. */
@Composable
fun AssistantRoute(
    onOpenSettings: () -> Unit,
    onOpenCommands: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AssistantViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val haptics = rememberDochaiHaptics()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                AssistantEvent.OpenSettings -> onOpenSettings()
                AssistantEvent.OpenCommands -> onOpenCommands()
            }
        }
    }
    val confirmLabel = stringResource(R.string.card_confirm)
    val cancelLabel = stringResource(R.string.card_cancel)
    AssistantScreen(
        state = state,
        draft = draft,
        snackbar = snackbar,
        onDraftChange = viewModel::onDraftChange,
        onSend = { haptics.tick(); viewModel.sendDraft() },
        onSuggestion = { haptics.tick(); viewModel.send(it) },
        onChoice = { haptics.tick(); viewModel.choose(it) },
        onConfirm = { accepted -> haptics.confirm(); viewModel.confirm(accepted, if (accepted) confirmLabel else cancelLabel) },
        onDeleteMessage = viewModel::deleteMessage,
        onNewConversation = viewModel::newConversation,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
    )
}

@Composable
fun AssistantScreen(
    state: AssistantUiState,
    draft: String,
    snackbar: SnackbarHostState,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onSuggestion: (String) -> Unit,
    onChoice: (Choice) -> Unit,
    onConfirm: (Boolean) -> Unit,
    onDeleteMessage: (Long) -> Unit,
    onNewConversation: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copied = stringResource(R.string.assistant_copied)
    val list = rememberLazyListState()
    val reduced = isReducedMotion(context)

    // Follow the conversation: scroll to the newest line, instantly when the user prefers reduced motion.
    val lastKey = state.messages.lastOrNull()?.key
    LaunchedEffect(lastKey) {
        if (state.messages.isNotEmpty()) {
            if (reduced) list.scrollToItem(state.messages.lastIndex) else list.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Column(modifier.fillMaxSize().imePadding()) {
        DochaiTopBar(
            wordmark = stringResource(R.string.assistant_wordmark),
            readinessLabel = stringResource(R.string.assistant_readiness_incomplete),
            readinessKind = ReadinessKind.INCOMPLETE,
            actions = {
                if (state.messages.isNotEmpty()) {
                    IconButton(onClick = onNewConversation) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.assistant_new_chat))
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.assistant_open_settings))
                }
            },
        )
        if (!state.historySaved) {
            Text(
                stringResource(R.string.assistant_not_saved),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.md),
            )
        }
        Column(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.loading -> LoadingState()
                state.messages.isEmpty() -> EmptyConversation(state.loadFailed, onSuggestion)
                else -> LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Spacing.md, vertical = Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    val lastIndex = state.messages.lastIndex
                    items(state.messages.size, key = { state.messages[it].key }) { index ->
                        val message = state.messages[index]
                        MessageItem(
                            message = message,
                            active = index == lastIndex && !state.busy,
                            onChoice = onChoice,
                            onConfirm = onConfirm,
                            onCopy = {
                                scope.launch {
                                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, message.text)))
                                    snackbar.showSnackbar(copied)
                                }
                            },
                            onShare = { shareText(context, message.text) },
                            onDelete = { onDeleteMessage(message.key) },
                        )
                    }
                }
            }
        }
        if (state.busy) {
            val working = stringResource(R.string.assistant_working)
            LinearProgressIndicator(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.md).semantics { contentDescription = working; liveRegion = LiveRegionMode.Polite },
            )
        }
        SnackbarHost(snackbar)
        val followUps = state.messages.lastOrNull()
            ?.takeIf { it.role == MessageRole.ASSISTANT && !state.busy && !it.reply?.card.carriesOwnText() }
            ?.reply?.suggestions.orEmpty()
        if (followUps.isNotEmpty()) {
            SuggestionChipsRow(followUps.map { it.label }, { onChoice(followUps[it]) }, Modifier.padding(bottom = Spacing.xs))
        }
        Composer(
            value = draft,
            onValueChange = onDraftChange,
            onSend = onSend,
            enabled = !state.loading,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
        )
    }
}

@Composable
private fun EmptyConversation(loadFailed: Boolean, onSuggestion: (String) -> Unit) {
    val greeting = remember {
        when (LocalTime.now().hour) {
            in 5..11 -> R.string.assistant_greeting_morning
            in 12..17 -> R.string.assistant_greeting_afternoon
            else -> R.string.assistant_greeting_evening
        }
    }
    val starters = listOf(
        stringResource(R.string.assistant_starter_time),
        stringResource(R.string.assistant_starter_date),
        stringResource(R.string.assistant_starter_battery),
        stringResource(R.string.assistant_starter_open),
        stringResource(R.string.assistant_starter_help),
    )
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        GreetingHeader(stringResource(greeting), stringResource(R.string.assistant_greeting_subtitle))
        if (loadFailed) {
            Text(
                stringResource(R.string.assistant_loading_failed),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
            )
        }
        SuggestionChipsRow(starters, { onSuggestion(starters[it]) })
    }
}

@Composable
private fun MessageItem(
    message: UiMessage,
    active: Boolean,
    onChoice: (Choice) -> Unit,
    onConfirm: (Boolean) -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val card = message.reply?.card
    when {
        message.role == MessageRole.NOTICE -> MessageBubble(
            text = when (message.notice) {
                NoticeKind.ENGINE_ERROR, null -> stringResource(R.string.assistant_error_generic)
            },
            role = BubbleRole.NOTICE,
        )
        message.role == MessageRole.ASSISTANT && card.carriesOwnText() && card != null ->
            ReplyCard(card, active, onChoice, onConfirm)
        message.role == MessageRole.ASSISTANT && card.replacesBubble() && card != null ->
            CardMessage(text = message.text, onCopy = onCopy, onShare = onShare, onDelete = onDelete) {
                ReplyCard(card, active, onChoice, onConfirm)
            }
        else -> MessageBubble(
            text = message.text,
            role = if (message.role == MessageRole.USER) BubbleRole.USER else BubbleRole.ASSISTANT,
            onCopy = onCopy,
            onShare = onShare,
            onDelete = onDelete,
            below = card?.let { { ReplyCard(it, active, onChoice, onConfirm) } },
        )
    }
}

private fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, context.getString(R.string.assistant_share_chooser)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
