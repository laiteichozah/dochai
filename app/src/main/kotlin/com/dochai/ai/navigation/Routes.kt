package com.dochai.ai.navigation

import kotlinx.serialization.Serializable

/** Type-safe destinations (ADR-0003). Argument names double as SavedStateHandle keys in the ViewModels. */
@Serializable
data class AssistantDestination(val conversationId: Long = 0L, val command: String? = null)

@Serializable
data object HistoryDestination

@Serializable
data object CommandsDestination

@Serializable
data object SettingsDestination

@Serializable
data object AboutDestination

@Serializable
data object DiagnosticsDestination
