package com.dochai.feature.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dochai.domain.history.Conversation
import com.dochai.domain.history.ConversationRepository
import com.dochai.domain.log.ErrorReporter
import com.dochai.domain.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface HistoryList {
    data object Loading : HistoryList
    data object Failed : HistoryList
    data class Loaded(val items: List<Conversation>) : HistoryList
}

data class HistoryUiState(
    val query: String = "",
    val list: HistoryList = HistoryList.Loading,
    val historySaved: Boolean = true,
)

enum class HistoryEvent { CONVERSATION_DELETED, ALL_DELETED, DELETE_FAILED }

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val conversations: ConversationRepository,
    settings: SettingsRepository,
    private val errors: ErrorReporter,
) : ViewModel() {

    private val query = MutableStateFlow("")

    private val list = query.debounce(150).flatMapLatest { q ->
        conversations.observeConversations(q.trim().takeIf { it.isNotEmpty() })
            .map<List<Conversation>, HistoryList> { HistoryList.Loaded(it) }
            .onStart { emit(HistoryList.Loading) }
            .catch { e ->
                if (e is CancellationException) throw e
                errors.record("history.observe", e)
                emit(HistoryList.Failed)
            }
    }

    val state: StateFlow<HistoryUiState> =
        combine(query, list, settings.settings) { q, l, s -> HistoryUiState(q, l, s.historySaved) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    private val eventChannel = Channel<HistoryEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun delete(id: Long) = launchDelete(HistoryEvent.CONVERSATION_DELETED) { conversations.deleteConversation(id) }

    fun deleteAll() = launchDelete(HistoryEvent.ALL_DELETED) { conversations.deleteAll() }

    private fun launchDelete(success: HistoryEvent, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                eventChannel.trySend(success)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errors.record("history.delete", e)
                eventChannel.trySend(HistoryEvent.DELETE_FAILED)
            }
        }
    }
}
