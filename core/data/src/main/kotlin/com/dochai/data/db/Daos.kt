package com.dochai.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query(
        """
        SELECT c.id, c.title, c.created_at, c.updated_at, COUNT(m.id) AS message_count
        FROM conversation c LEFT JOIN message m ON m.conversation_id = c.id
        GROUP BY c.id ORDER BY c.updated_at DESC
        """,
    )
    fun observeAll(): Flow<List<ConversationWithCount>>

    /** [pattern] is a LIKE pattern with `\` as the escape character; see [likePattern]. */
    @Query(
        """
        SELECT c.id, c.title, c.created_at, c.updated_at, COUNT(m.id) AS message_count
        FROM conversation c LEFT JOIN message m ON m.conversation_id = c.id
        WHERE c.title LIKE :pattern ESCAPE '\' OR c.id IN (
            SELECT conversation_id FROM message WHERE text LIKE :pattern ESCAPE '\')
        GROUP BY c.id ORDER BY c.updated_at DESC
        """,
    )
    fun search(pattern: String): Flow<List<ConversationWithCount>>

    @Query("SELECT id FROM conversation ORDER BY updated_at DESC LIMIT 1")
    suspend fun latestId(): Long?

    @Query("SELECT * FROM conversation WHERE id = :id")
    suspend fun get(id: Long): ConversationEntity?

    @Insert
    suspend fun insert(entity: ConversationEntity): Long

    @Query("UPDATE conversation SET title = :title, updated_at = :now WHERE id = :id")
    suspend fun updateTitle(id: Long, title: String, now: Long)

    @Query("UPDATE conversation SET updated_at = :now WHERE id = :id")
    suspend fun touch(id: Long, now: Long)

    @Query("DELETE FROM conversation WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM conversation")
    suspend fun deleteAll()

    @Query("DELETE FROM conversation WHERE updated_at < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)

    @Query("SELECT * FROM conversation ORDER BY updated_at DESC")
    suspend fun all(): List<ConversationEntity>
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM message WHERE conversation_id = :conversationId ORDER BY created_at ASC, id ASC")
    fun observe(conversationId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM message WHERE conversation_id = :conversationId ORDER BY created_at ASC, id ASC")
    suspend fun forConversation(conversationId: Long): List<MessageEntity>

    @Insert
    suspend fun insert(entity: MessageEntity): Long

    @Query("DELETE FROM message WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM message WHERE conversation_id = :conversationId")
    suspend fun count(conversationId: Long): Int

    @Query("DELETE FROM conversation WHERE id = :conversationId AND NOT EXISTS (SELECT 1 FROM message WHERE conversation_id = :conversationId)")
    suspend fun deleteConversationIfEmpty(conversationId: Long)

    @Transaction
    suspend fun deleteMessageAndPruneEmpty(messageId: Long, conversationId: Long) {
        delete(messageId)
        deleteConversationIfEmpty(conversationId)
    }
}

/** Escapes LIKE wildcards so a user's "50%" matches literally. Pair with `ESCAPE '\'`. */
fun likePattern(query: String): String =
    "%" + query.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
