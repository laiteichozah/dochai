package com.dochai.testing

import com.dochai.domain.device.AppInfo
import com.dochai.domain.device.AppInfoProvider
import com.dochai.domain.device.DeviceFormats
import com.dochai.domain.history.ChatMessage
import com.dochai.domain.history.Conversation
import com.dochai.domain.history.ConversationExport
import com.dochai.domain.history.ConversationRepository
import com.dochai.domain.history.MessageRole
import com.dochai.domain.log.DiagnosticsLog
import com.dochai.domain.model.AssistantReply
import com.dochai.domain.model.EngineEnvironment
import com.dochai.domain.settings.AppSettings
import com.dochai.domain.settings.HistoryRetention
import com.dochai.domain.settings.SettingsRepository
import com.dochai.domain.settings.ThemeChoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory History with the same observable behavior as the Room implementation, for ViewModel tests. */
class InMemoryConversations : ConversationRepository {
    private data class Row(val conversation: Conversation, val messages: List<ChatMessage>)

    private val rows = MutableStateFlow<List<Row>>(emptyList())
    private var nextId = 1L
    private var nextMessageId = 1L

    /** Make the next write fail, to exercise error paths. */
    var failWrites = false

    override fun observeConversations(query: String?): Flow<List<Conversation>> = rows.map { list ->
        list.filter { r ->
            query.isNullOrBlank() || r.conversation.title.contains(query, ignoreCase = true) ||
                r.messages.any { it.text.contains(query, ignoreCase = true) }
        }.map { it.conversation }.sortedByDescending { it.updatedAtMillis }
    }

    override fun observeMessages(conversationId: Long): Flow<List<ChatMessage>> =
        rows.map { list -> list.firstOrNull { it.conversation.id == conversationId }?.messages.orEmpty() }

    override suspend fun latestConversationId(): Long? = rows.value.maxByOrNull { it.conversation.updatedAtMillis }?.conversation?.id

    override suspend fun createConversation(nowMillis: Long): Long {
        check(!failWrites) { "write failed" }
        val id = nextId++
        rows.value += Row(Conversation(id, "", nowMillis, nowMillis, 0), emptyList())
        return id
    }

    override suspend fun addMessage(conversationId: Long, role: MessageRole, text: String, reply: AssistantReply?, nowMillis: Long): Long {
        check(!failWrites) { "write failed" }
        val id = nextMessageId++
        rows.value = rows.value.map { r ->
            if (r.conversation.id != conversationId) return@map r
            val title = if (r.conversation.title.isEmpty() && role == MessageRole.USER) text.take(60) else r.conversation.title
            val msgs = r.messages + ChatMessage(id, conversationId, role, text, reply, nowMillis)
            Row(r.conversation.copy(title = title, updatedAtMillis = nowMillis, messageCount = msgs.size), msgs)
        }
        return id
    }

    override suspend fun deleteMessage(messageId: Long) {
        rows.value = rows.value.map { r ->
            val msgs = r.messages.filterNot { it.id == messageId }
            Row(r.conversation.copy(messageCount = msgs.size), msgs)
        }
    }

    override suspend fun deleteConversation(conversationId: Long) {
        rows.value = rows.value.filterNot { it.conversation.id == conversationId }
    }

    override suspend fun deleteAll() { rows.value = emptyList() }

    override suspend fun purgeOlderThan(cutoffMillis: Long) {
        rows.value = rows.value.filter { it.conversation.updatedAtMillis >= cutoffMillis }
    }

    override suspend fun exportAll(): List<ConversationExport> = rows.value.map { ConversationExport(it.conversation, it.messages) }

    val conversationCount: Int get() = rows.value.size
    fun messagesOf(conversationId: Long): List<ChatMessage> = rows.value.first { it.conversation.id == conversationId }.messages
}

class InMemorySettings(initial: AppSettings = AppSettings()) : SettingsRepository {
    private val state = MutableStateFlow(initial)
    override val settings: Flow<AppSettings> = state
    override suspend fun setTheme(value: ThemeChoice) { state.value = state.value.copy(theme = value) }
    override suspend fun setDynamicColor(value: Boolean) { state.value = state.value.copy(dynamicColor = value) }
    override suspend fun setHaptics(value: Boolean) { state.value = state.value.copy(haptics = value) }
    override suspend fun setRetention(value: HistoryRetention) { state.value = state.value.copy(retention = value) }
    override suspend fun setIncognito(value: Boolean) { state.value = state.value.copy(incognito = value) }
    override suspend fun clear() { state.value = AppSettings() }
}

class FakeDeviceFormats(var env: EngineEnvironment = EngineEnvironment()) : DeviceFormats {
    override fun environment(historySaved: Boolean): EngineEnvironment = env.copy(historySaved = historySaved)
}

class FakeAppInfo(var info: AppInfo = AppInfo("0.1.0", 1, debuggable = true, requestedPermissions = emptyList())) : AppInfoProvider {
    override fun info(): AppInfo = info
}

class RecordingDiagnostics : DiagnosticsLog {
    val recorded = mutableListOf<Pair<String, Throwable>>()
    override suspend fun record(component: String, error: Throwable) { recorded += component to error }
    override suspend fun entries(): List<String> = recorded.map { "${it.first} ${it.second.javaClass.simpleName}" }.reversed()
    override suspend fun clear() { recorded.clear() }
}
