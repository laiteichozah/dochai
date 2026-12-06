package com.dochai.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Phase 1 schema: Conversation and Message. Reminder, Task, TaskList, Note, UserAlias, PackRecord and
 * NetworkLogEntry arrive with the phases that use them; each addition is a migration with an exported schema.
 */
@Database(
    entities = [ConversationEntity::class, MessageEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class DochaiDatabase : RoomDatabase() {
    abstract fun conversations(): ConversationDao
    abstract fun messages(): MessageDao

    companion object {
        const val NAME = "dochai.db"
    }
}
