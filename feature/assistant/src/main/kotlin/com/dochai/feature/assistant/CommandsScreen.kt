package com.dochai.feature.assistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.dochai.designsystem.components.DochaiScreen
import com.dochai.designsystem.components.EmptyState
import com.dochai.designsystem.components.ResultCardFrame
import com.dochai.designsystem.theme.Spacing

@Composable
fun CommandsRoute(
    onTry: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CommandsViewModel = hiltViewModel(),
) {
    CommandsScreen(viewModel.groups, onTry, modifier)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommandsScreen(groups: List<CommandGroup>, onTry: (String) -> Unit, modifier: Modifier = Modifier) {
    DochaiScreen(title = stringResource(R.string.commands_title), onBack = null, modifier = modifier) { padding ->
        if (groups.isEmpty()) {
            EmptyState(stringResource(R.string.commands_empty), Modifier.padding(padding))
            return@DochaiScreen
        }
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            item {
                Text(stringResource(R.string.commands_intro), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            groups.forEach { group ->
                if (group.category.isNotBlank()) item(key = "h-${group.category}") {
                    Text(
                        group.category,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                items(group.commands, key = { it.id }) { command ->
                    ResultCardFrame(Modifier.fillMaxWidth(), "${command.title}. ${command.description}") {
                        Text(command.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        if (command.description.isNotBlank()) {
                            Text(command.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            command.examples.forEach { example ->
                                AssistChip(onClick = { onTry(example) }, label = { Text(example) })
                            }
                        }
                    }
                }
            }
            item(key = "later") {
                ResultCardFrame(Modifier.fillMaxWidth(), stringResource(R.string.commands_coming_later_title)) {
                    Text(stringResource(R.string.commands_coming_later_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(stringResource(R.string.commands_coming_later_message), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
