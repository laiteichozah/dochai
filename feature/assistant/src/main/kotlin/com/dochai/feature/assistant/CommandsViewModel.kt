package com.dochai.feature.assistant

import androidx.lifecycle.ViewModel
import com.dochai.domain.registry.IntentRegistry
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

data class CommandEntry(val id: String, val title: String, val description: String, val examples: List<String>)

data class CommandGroup(val category: String, val commands: List<CommandEntry>)

/** The catalog is derived from the same registry the engine runs on, so it can never list a command that doesn't exist. */
@HiltViewModel
class CommandsViewModel @Inject constructor(registry: IntentRegistry) : ViewModel() {
    val groups: List<CommandGroup> = registry.intents
        .filter { !it.definition.hidden && it.definition.phase <= 1 && it.examples.isNotEmpty() }
        .map {
            CommandEntry(
                id = it.id,
                title = it.locale.title ?: it.id,
                description = it.locale.description.orEmpty(),
                examples = it.examples.take(MAX_EXAMPLES),
            )
        }
        .groupBy { registry.get(it.id)?.locale?.category ?: OTHER }
        .map { (category, commands) -> CommandGroup(category, commands) }

    private companion object {
        const val MAX_EXAMPLES = 4
        const val OTHER = "Other"
    }
}
