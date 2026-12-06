package com.dochai.feature.assistant

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dochai.domain.device.DeviceFormats
import com.dochai.domain.engine.CommandEngine
import com.dochai.domain.history.ConversationRepository
import com.dochai.domain.history.MessageRole
import com.dochai.domain.log.ErrorReporter
import com.dochai.domain.model.AssistantReply
import com.dochai.domain.model.Choice
import com.dochai.domain.model.ChoicePayload
import com.dochai.domain.model.ConversationContext
import com.dochai.domain.model.EngineInput
import com.dochai.domain.model.UiAction
import com.dochai.domain.settings.AppSettings
import com.dochai.domain.settings.SettingsRepository
import com.dochai.domain.time.ClockProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import javax.inject.Inject

/** One line on screen. [key] is stable for the list; [dbId] is null until (and unless) it is saved to History. */
data class UiMessage(
    val key: Long,
    val dbId: Long?,
    val role: MessageRole,
    val text: String,
    val reply: AssistantReply?,
    /** Set for NOTICE rows; the UI maps it to a string resource. */
    val notice: NoticeKind? = null,
)

enum class NoticeKind { ENGINE_ERROR }

data class AssistantUiState(
    val messages: List<UiMessage> = emptyList(),
    val busy: Boolean = false,
    val historySaved: Boolean = true,
    val loading: Boolean = true,
    val loadFailed: Boolean = false,
)

sealed interface AssistantEvent {
    data object OpenSettings : AssistantEvent
    data object OpenCommands : AssistantEvent
}

/**
 * Owns one conversation: the on-screen list, the engine's short-term context and persistence to History.
 * What must survive process death (draft, conversation id, engine context, one-shot command) lives in
 * [SavedStateHandle]; the messages themselves are re-read from the database when the conversation is saved.
 */
@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val engine: CommandEngine,
    private val conversations: ConversationRepository,
    settingsRepository: SettingsRepository,
    private val formats: DeviceFormats,
    private val clock: ClockProvider,
    private val errors: ErrorReporter,
    private val saved: SavedStateHandle,
) : ViewModel() {

    private val settings: StateFlow<AppSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val messages = MutableStateFlow<List<UiMessage>>(emptyList())
    private val busy = MutableStateFlow(false)
    private val loading = MutableStateFlow(true)
    private val loadFailed = MutableStateFlow(false)
    private val turnLock = Mutex()
    private var nextKey = 1L
    private var knownConversationIds: Set<Long> = emptySet()

    private val json = Json { ignoreUnknownKeys = true }

    val draft: StateFlow<String> = saved.getStateFlow(DRAFT, "")

    val state: StateFlow<AssistantUiState> =
        combine(messages, busy, settings, loading, loadFailed) { m, b, s, l, f ->
            AssistantUiState(m, b, s.historySaved, l, f)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AssistantUiState())

    private val eventChannel = Channel<AssistantEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    private var conversationId: Long?
        get() = saved.get<Long>(CONVERSATION)?.takeIf { it > 0 }
        set(value) { saved[CONVERSATION] = value ?: 0L }

    private var context: ConversationContext
        get() = saved.get<String>(CONTEXT)?.let { runCatching { json.decodeFromString(ConversationContext.serializer(), it) }.getOrNull() }
            ?: ConversationContext()
        set(value) { saved[CONTEXT] = json.encodeToString(ConversationContext.serializer(), value) }

    init {
        viewModelScope.launch { restore() }
        viewModelScope.launch { watchForDeletedConversation() }
    }

    private suspend fun restore() {
        val id = conversationId ?: saved.get<Long>(ARG_CONVERSATION)?.takeIf { it > 0 }
        if (id != null) {
            try {
                val stored = conversations.observeMessages(id).first()
                conversationId = id
                messages.value = stored.map { UiMessage(nextKey++, it.id, it.role, it.text, it.reply) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errors.record("assistant.restore", e)
                conversationId = null
                loadFailed.value = true
            }
        }
        loading.value = false
        saved.get<String>(ARG_COMMAND)?.takeIf { it.isNotBlank() && saved.get<Boolean>(COMMAND_SENT) != true }?.let {
            saved[COMMAND_SENT] = true
            send(it)
        }
    }

    /** If the open conversation disappears (deleted in History, or "Delete all app data"), start over. */
    private suspend fun watchForDeletedConversation() {
        conversations.observeConversations().collect { list ->
            val ids = list.map { it.id }.toSet()
            val current = conversationId
            // Only react to a conversation we have seen listed: a new one is not listed until its first write lands.
            if (current != null && current in knownConversationIds && current !in ids) resetConversation()
            knownConversationIds = ids
        }
    }

    fun onDraftChange(value: String) {
        saved[DRAFT] = value
    }

    fun sendDraft() {
        val text = draft.value.trim()
        if (text.isEmpty()) return
        saved[DRAFT] = ""
        send(text)
    }

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        runTurn(trimmed, EngineInput.Text(trimmed))
    }

    fun choose(choice: Choice) {
        val shown = when (val p = choice.payload) {
            is ChoicePayload.RunCommand -> p.text
            is ChoicePayload.LaunchApp -> choice.label
        }
        runTurn(shown, EngineInput.Chosen(choice))
    }

    fun confirm(accepted: Boolean, label: String) {
        runTurn(label, EngineInput.Confirmation(accepted))
    }

    fun newConversation() {
        viewModelScope.launch { turnLock.withLock { resetConversation() } }
    }

    fun deleteMessage(key: Long) {
        val target = messages.value.firstOrNull { it.key == key } ?: return
        messages.update { list -> list.filterNot { it.key == key } }
        val dbId = target.dbId ?: return
        viewModelScope.launch { guarded("assistant.deleteMessage") { conversations.deleteMessage(dbId) } }
    }

    private fun runTurn(userText: String, input: EngineInput) {
        viewModelScope.launch {
            turnLock.withLock {
                busy.value = true
                try {
                    append(MessageRole.USER, userText, null)
                    val turn = try {
                        engine.handle(input, context, formats.environment(settings.value.historySaved))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        errors.record("assistant.engine", e)
                        null
                    }
                    if (turn == null) {
                        append(MessageRole.NOTICE, "", null, notice = NoticeKind.ENGINE_ERROR)
                        return@withLock
                    }
                    context = turn.context
                    val action = turn.reply.uiAction
                    if (action is UiAction.ClearChat) {
                        val old = conversationId
                        resetConversation(deleteStored = action.discardCurrent)
                        // The farewell is shown on the fresh screen and is not itself saved.
                        if (old != null || !action.discardCurrent) append(MessageRole.ASSISTANT, turn.reply.text, turn.reply, persist = false)
                    } else {
                        append(MessageRole.ASSISTANT, turn.reply.text, turn.reply)
                        when (action) {
                            UiAction.OpenSettings -> eventChannel.trySend(AssistantEvent.OpenSettings)
                            UiAction.OpenCommands -> eventChannel.trySend(AssistantEvent.OpenCommands)
                            else -> Unit
                        }
                    }
                } finally {
                    busy.value = false
                }
            }
        }
    }

    private suspend fun append(
        role: MessageRole,
        text: String,
        reply: AssistantReply?,
        persist: Boolean = true,
        notice: NoticeKind? = null,
    ) {
        val key = nextKey++
        messages.update { it + UiMessage(key, null, role, text, reply, notice) }
        if (!persist || role == MessageRole.NOTICE || !settings.value.historySaved) return
        guarded("assistant.save") {
            val now = clock.now().toEpochMilli()
            val cid = conversationId ?: conversations.createConversation(now).also { conversationId = it }
            val dbId = conversations.addMessage(cid, role, text, reply, now)
            messages.update { list -> list.map { if (it.key == key) it.copy(dbId = dbId) else it } }
        }
    }

    private suspend fun resetConversation(deleteStored: Boolean = false) {
        val old = conversationId
        messages.value = emptyList()
        conversationId = null
        context = ConversationContext()
        saved[DRAFT] = ""
        if (deleteStored && old != null) guarded("assistant.deleteConversation") { conversations.deleteConversation(old) }
    }

    private suspend inline fun guarded(component: String, block: () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errors.record(component, e)
        }
    }

    companion object {
        /** Navigation arguments (type-safe route properties become SavedStateHandle keys). */
        const val ARG_CONVERSATION = "conversationId"
        const val ARG_COMMAND = "command"

        private const val DRAFT = "draft"
        private const val CONVERSATION = "cid"
        private const val CONTEXT = "ctx"
        private const val COMMAND_SENT = "commandSent"
    }
}
