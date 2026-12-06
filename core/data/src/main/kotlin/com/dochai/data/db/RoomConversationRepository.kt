package com.dochai.data.db

import androidx.room.withTransaction
import com.dochai.domain.history.ChatMessage
import com.dochai.domain.history.Conversation
import com.dochai.domain.history.ConversationExport
import com.dochai.domain.history.ConversationRepository
import com.dochai.domain.history.MessageRole
import com.dochai.domain.model.AssistantReply
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

class RoomConversationRepository(
    private val db: DochaiDatabase,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true },
) : ConversationRepository {
    private val conversations = db.conversations()
    private val messages = db.messages()

    override fun observeConversations(query: String?): Flow<List<Conversation>> {
        val source = if (query.isNullOrBlank()) conversations.observeAll() else conversations.search(likePattern(query))
        return source.map { rows -> rows.map { Conversation(it.id, it.title, it.createdAt, it.updatedAt, it.messageCount) } }
    }

    override fun observeMessages(conversationId: Long): Flow<List<ChatMessage>> =
        messages.observe(conversationId).map { rows -> rows.map(::toDomain) }

    override suspend fun latestConversationId(): Long? = conversations.latestId()

    override suspend fun createConversation(nowMillis: Long): Long =
        conversations.insert(ConversationEntity(title = "", createdAt = nowMillis, updatedAt = nowMillis))

    override suspend fun addMessage(
        conversationId: Long,
        role: MessageRole,
        text: String,
        reply: AssistantReply?,
        nowMillis: Long,
    ): Long = db.withTransaction {
        val id = messages.insert(
            MessageEntity(
                conversationId = conversationId,
                role = role.name,
                text = text,
                replyJson = reply?.let { json.encodeToString(AssistantReply.serializer(), it) },
                createdAt = nowMillis,
            ),
        )
        val existing = conversations.get(conversationId)
        if (existing != null && existing.title.isEmpty() && role == MessageRole.USER) {
            conversations.updateTitle(conversationId, text.take(TITLE_MAX), nowMillis)
        } else {
            conversations.touch(conversationId, nowMillis)
        }
        id
    }

    override suspend fun deleteMessage(messageId: Long) {
        // Look up the owner first so an emptied conversation does not linger as a blank row.
        val owner = db.openHelper.readableDatabase.query("SELECT conversation_id FROM message WHERE id = $messageId").use {
            if (it.moveToFirst()) it.getLong(0) else null
        } ?: return
        messages.deleteMessageAndPruneEmpty(messageId, owner)
    }

    override suspend fun deleteConversation(conversationId: Long) = conversations.delete(conversationId)

    override suspend fun deleteAll() = conversations.deleteAll()

    override suspend fun purgeOlderThan(cutoffMillis: Long) = conversations.deleteOlderThan(cutoffMillis)

    override suspend fun exportAll(): List<ConversationExport> = db.withTransaction {
        conversations.all().map { c ->
            val msgs = messages.forConversation(c.id).map(::toDomain)
            ConversationExport(Conversation(c.id, c.title, c.createdAt, c.updatedAt, msgs.size), msgs)
        }
    }

    private fun toDomain(e: MessageEntity) = ChatMessage(
        id = e.id,
        conversationId = e.conversationId,
        role = MessageRole.valueOf(e.role),
        text = e.text,
        reply = e.replyJson?.let { runCatching { json.decodeFromString(AssistantReply.serializer(), it) }.getOrNull() },
        createdAtMillis = e.createdAt,
    )

    private companion object {
        const val TITLE_MAX = 60
    }
}
