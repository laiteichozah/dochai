package com.dochai.feature.assistant

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dochai.designsystem.components.DochaiScreen
import com.dochai.designsystem.components.EmptyState
import com.dochai.designsystem.components.LoadingState
import com.dochai.designsystem.theme.Spacing
import com.dochai.domain.history.Conversation
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryRoute(
    onOpenConversation: (Long) -> Unit,
    onStartConversation: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val deleted = stringResource(R.string.history_deleted)
    val allDeleted = stringResource(R.string.history_all_deleted)
    val failed = stringResource(R.string.assistant_error_generic)
    LaunchedEffect(viewModel) {
        viewModel.events.collect {
            snackbar.showSnackbar(
                when (it) {
                    HistoryEvent.CONVERSATION_DELETED -> deleted
                    HistoryEvent.ALL_DELETED -> allDeleted
                    HistoryEvent.DELETE_FAILED -> failed
                },
            )
        }
    }
    HistoryScreen(
        state = state,
        snackbar = snackbar,
        onQueryChange = viewModel::onQueryChange,
        onOpen = onOpenConversation,
        onDelete = viewModel::delete,
        onDeleteAll = viewModel::deleteAll,
        onStart = onStartConversation,
        modifier = modifier,
    )
}

@Composable
fun HistoryScreen(
    state: HistoryUiState,
    snackbar: SnackbarHostState,
    onQueryChange: (String) -> Unit,
    onOpen: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onDeleteAll: () -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmDeleteAll by rememberSaveable { mutableStateOf(false) }
    val hasItems = (state.list as? HistoryList.Loaded)?.items?.isNotEmpty() == true

    DochaiScreen(
        title = stringResource(R.string.history_title),
        onBack = null,
        modifier = modifier,
        actions = {
            if (hasItems && state.query.isBlank()) {
                IconButton(onClick = { confirmDeleteAll = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.history_delete_all))
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.history_search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.history_clear_search))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xs),
            )
            if (!state.historySaved) {
                Text(
                    stringResource(R.string.history_off_notice),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
                )
            }
            when (val list = state.list) {
                HistoryList.Loading -> LoadingState()
                HistoryList.Failed -> EmptyState(stringResource(R.string.assistant_loading_failed))
                is HistoryList.Loaded -> if (list.items.isEmpty()) {
                    if (state.query.isBlank()) {
                        EmptyState(
                            title = stringResource(R.string.history_empty_title),
                            message = stringResource(R.string.history_empty_message),
                            actionLabel = stringResource(R.string.history_empty_action),
                            onAction = onStart,
                        )
                    } else {
                        EmptyState(stringResource(R.string.history_no_results, state.query.trim()))
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(list.items, key = { it.id }) { item ->
                            ConversationRow(item, onOpen = { onOpen(item.id) }, onDelete = { pendingDelete = item.id })
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar)
    }

    pendingDelete?.let { id ->
        ConfirmDialog(
            title = stringResource(R.string.history_delete_confirm_title),
            message = stringResource(R.string.history_delete_confirm_message),
            onConfirm = { onDelete(id); pendingDelete = null },
            onDismiss = { pendingDelete = null },
        )
    }
    if (confirmDeleteAll) {
        ConfirmDialog(
            title = stringResource(R.string.history_delete_all_confirm_title),
            message = stringResource(R.string.history_delete_all_confirm_message),
            onConfirm = { onDeleteAll(); confirmDeleteAll = false },
            onDismiss = { confirmDeleteAll = false },
        )
    }
}

@Composable
private fun ConversationRow(item: Conversation, onOpen: () -> Unit, onDelete: () -> Unit) {
    val title = item.title.ifBlank { stringResource(R.string.history_untitled) }
    val count = pluralStringResource(R.plurals.history_messages, item.messageCount, item.messageCount)
    val date = remember(item.updatedAtMillis) { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.updatedAtMillis)) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Spacing.minTouch)
            .clickable(onClick = onOpen)
            .padding(start = Spacing.md, end = Spacing.xs, top = Spacing.xs, bottom = Spacing.xs)
            .semantics(mergeDescendants = true) { contentDescription = "$title. $count. $date" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
            Text("$count · $date", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.history_delete))
        }
    }
}

@Composable
private fun ConfirmDialog(title: String, message: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.history_delete_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.history_cancel)) } },
    )
}
