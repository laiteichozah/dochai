package com.dochai.feature.settings

import android.content.Context
import com.dochai.domain.history.ConversationExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.time.Instant

/**
 * Writes saved conversations as plain JSON into the app's cache (Android may clear it at any time) so the user can
 * share it through the system share sheet. Only text and timestamps are exported; nothing leaves the device unless
 * the user picks a destination.
 */
object HistoryExporter {
    private const val DIR = "exports"
    private const val FILE = "dochai-history.json"

    fun toJson(all: List<ConversationExport>): JsonObject = buildJsonObject {
        put("format", "dochai-history")
        put("version", 1)
        put(
            "conversations",
            buildJsonArray {
                all.forEach { export ->
                    add(
                        buildJsonObject {
                            put("title", export.conversation.title)
                            put("createdAt", Instant.ofEpochMilli(export.conversation.createdAtMillis).toString())
                            put("updatedAt", Instant.ofEpochMilli(export.conversation.updatedAtMillis).toString())
                            put(
                                "messages",
                                buildJsonArray {
                                    export.messages.forEach { m ->
                                        add(
                                            buildJsonObject {
                                                put("role", m.role.name.lowercase())
                                                put("text", m.text)
                                                put("time", Instant.ofEpochMilli(m.createdAtMillis).toString())
                                            },
                                        )
                                    }
                                },
                            )
                        },
                    )
                }
            },
        )
    }

    suspend fun write(context: Context, all: List<ConversationExport>): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, DIR).apply { mkdirs() }
        File(dir, FILE).also { it.writeText(PRETTY.encodeToString(JsonObject.serializer(), toJson(all)), Charsets.UTF_8) }
    }

    suspend fun clear(context: Context) = withContext(Dispatchers.IO) {
        File(context.cacheDir, DIR).deleteRecursively()
        Unit
    }

    private val PRETTY = Json { prettyPrint = true }

}
