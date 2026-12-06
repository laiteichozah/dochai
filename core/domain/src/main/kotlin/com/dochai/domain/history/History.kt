package com.dochai.domain.history

import com.dochai.domain.model.AssistantReply
import kotlinx.coroutines.flow.Flow

enum class MessageRole { USER, ASSISTANT, NOTICE }

data class ChatMessage(
    val id: Long,
    val conversationId: Long,
    val role: MessageRole,
    val text: String,
    /** Present for assistant messages: the typed card, status and suggestion chips, as the engine produced them. */
    val reply: AssistantReply?,
    val createdAtMillis: Long,
)

data class Conversation(
    val id: Long,
    val title: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val messageCount: Int,
)

/** A conversation with its messages, for export. */
data class ConversationExport(val conversation: Conversation, val messages: List<ChatMessage>)

/**
 * Local conversation storage. Implemented over Room in :core:data; faked in tests.
 * Nothing here ever touches the network.
 */
interface ConversationRepository {
    /** Conversations, newest first. A non-blank [query] filters by title or message text. */
    fun observeConversations(query: String? = null): Flow<List<Conversation>>

    fun observeMessages(conversationId: Long): Flow<List<ChatMessage>>

    suspend fun latestConversationId(): Long?

    suspend fun createConversation(nowMillis: Long): Long

    suspend fun addMessage(conversationId: Long, role: MessageRole, text: String, reply: AssistantReply?, nowMillis: Long): Long

    suspend fun deleteMessage(messageId: Long)

    suspend fun deleteConversation(conversationId: Long)

    suspend fun deleteAll()

    /** Removes everything older than [cutoffMillis] (History retention). */
    suspend fun purgeOlderThan(cutoffMillis: Long)

    suspend fun exportAll(): List<ConversationExport>
}
