package com.dochai.feature.settings

import com.dochai.domain.history.ChatMessage
import com.dochai.domain.history.Conversation
import com.dochai.domain.history.ConversationExport
import com.dochai.domain.history.MessageRole
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class HistoryExporterTest {
    private val export = ConversationExport(
        Conversation(1, "Mara: ô â test", 0, 1_000, 2),
        listOf(
            ChatMessage(1, 1, MessageRole.USER, "open camera", null, 500),
            ChatMessage(2, 1, MessageRole.ASSISTANT, "Opening Camera.", null, 600),
        ),
    )

    @Test
    fun `export holds titles roles text and ISO timestamps`() {
        val json: JsonObject = HistoryExporter.toJson(listOf(export))
        assertEquals("dochai-history", json["format"]!!.jsonPrimitive.content)
        val conversation = json["conversations"]!!.jsonArray.single().jsonObject
        assertEquals("1970-01-01T00:00:01Z", conversation["updatedAt"]!!.jsonPrimitive.content)
        val messages: JsonArray = conversation["messages"]!!.jsonArray
        assertEquals(listOf("user", "assistant"), messages.map { it.jsonObject["role"]!!.jsonPrimitive.content })
        assertEquals("open camera", messages[0].jsonObject["text"]!!.jsonPrimitive.content)
    }

    @Test
    fun `diacritics survive the export untouched`() {
        val title = HistoryExporter.toJson(listOf(export))["conversations"]!!.jsonArray.single().jsonObject["title"]!!.jsonPrimitive.content
        assertEquals("Mara: ô â test", title)
    }

    @Test
    fun `export carries no internal ids or card payloads`() {
        val text = HistoryExporter.toJson(listOf(export)).toString()
        assertFalse(text.contains("conversationId") || text.contains("\"id\"") || text.contains("card"))
    }
}
