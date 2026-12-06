package com.dochai.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dochai.data.db.DochaiDatabase
import com.dochai.data.db.RoomConversationRepository
import com.dochai.domain.history.MessageRole
import com.dochai.domain.model.AssistantReply
import com.dochai.domain.model.Choice
import com.dochai.domain.model.ChoicePayload
import com.dochai.domain.model.ClarificationReason
import com.dochai.domain.model.OutcomeStatus
import com.dochai.domain.model.ResultCard
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomConversationRepositoryTest {
    private lateinit var db: DochaiDatabase
    private lateinit var repo: RoomConversationRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, DochaiDatabase::class.java).allowMainThreadQueries().build()
        repo = RoomConversationRepository(db)
    }

    @After
    fun tearDown() = db.close()

    private fun reply(text: String) = AssistantReply(
        text, card = ResultCard.Clarification("Which?", listOf(Choice("Camera", ChoicePayload.LaunchApp("pkg", "Camera"))), ClarificationReason.AMBIGUOUS),
        status = OutcomeStatus.NEEDS_INPUT,
    )

    @Test
    fun `messages round trip with their cards and the first user message becomes the title`() = runBlocking {
        val id = repo.createConversation(1_000)
        repo.addMessage(id, MessageRole.USER, "open cam", null, 1_001)
        repo.addMessage(id, MessageRole.ASSISTANT, "Which?", reply("Which?"), 1_002)

        val messages = repo.observeMessages(id).first()
        assertEquals(listOf(MessageRole.USER, MessageRole.ASSISTANT), messages.map { it.role })
        assertEquals(reply("Which?"), messages[1].reply)
        assertNull(messages[0].reply)

        val list = repo.observeConversations().first()
        assertEquals("open cam", list.single().title)
        assertEquals(2, list.single().messageCount)
        assertEquals(1_002, list.single().updatedAtMillis)
    }

    @Test
    fun `conversations are listed newest first and latest id follows activity`() = runBlocking {
        val a = repo.createConversation(1)
        val b = repo.createConversation(2)
        repo.addMessage(a, MessageRole.USER, "older chat, newer message", null, 10)
        assertEquals(listOf(a, b), repo.observeConversations().first().map { it.id })
        assertEquals(a, repo.latestConversationId())
    }

    @Test
    fun `search matches titles and message text and treats wildcards literally`() = runBlocking {
        val a = repo.createConversation(1)
        repo.addMessage(a, MessageRole.USER, "battery please", null, 2)
        repo.addMessage(a, MessageRole.ASSISTANT, "Battery is at 50%.", null, 3)
        val b = repo.createConversation(4)
        repo.addMessage(b, MessageRole.USER, "what time is it", null, 5)

        assertEquals(listOf(a), repo.observeConversations("Battery").first().map { it.id })
        assertEquals(listOf(a), repo.observeConversations("50%").first().map { it.id })
        assertTrue(repo.observeConversations("5_%").first().isEmpty(), "% and _ must not act as wildcards")
        assertEquals(2, repo.observeConversations("  ").first().size)
    }

    @Test
    fun `deleting the last message removes the empty conversation`() = runBlocking {
        val id = repo.createConversation(1)
        val m1 = repo.addMessage(id, MessageRole.USER, "one", null, 2)
        val m2 = repo.addMessage(id, MessageRole.USER, "two", null, 3)
        repo.deleteMessage(m1)
        assertEquals(1, repo.observeConversations().first().single().messageCount)
        repo.deleteMessage(m2)
        assertTrue(repo.observeConversations().first().isEmpty())
    }

    @Test
    fun `deleting a conversation cascades to its messages`() = runBlocking {
        val id = repo.createConversation(1)
        repo.addMessage(id, MessageRole.USER, "hello", null, 2)
        repo.deleteConversation(id)
        assertTrue(repo.observeMessages(id).first().isEmpty())
        assertTrue(repo.observeConversations().first().isEmpty())
    }

    @Test
    fun `retention purge removes only conversations older than the cutoff`() = runBlocking {
        val old = repo.createConversation(100)
        repo.addMessage(old, MessageRole.USER, "old", null, 100)
        val fresh = repo.createConversation(5_000)
        repo.addMessage(fresh, MessageRole.USER, "fresh", null, 5_000)
        repo.purgeOlderThan(1_000)
        assertEquals(listOf(fresh), repo.observeConversations().first().map { it.id })
    }

    @Test
    fun `delete all and export`() = runBlocking {
        val a = repo.createConversation(1)
        repo.addMessage(a, MessageRole.USER, "hello", null, 2)
        repo.addMessage(a, MessageRole.ASSISTANT, "Hi", null, 3)
        val export = repo.exportAll()
        assertEquals(1, export.size)
        assertEquals(listOf("hello", "Hi"), export.single().messages.map { it.text })
        repo.deleteAll()
        assertTrue(repo.exportAll().isEmpty())
    }

    @Test
    fun `a corrupt stored reply degrades to plain text instead of crashing`() = runBlocking {
        val id = repo.createConversation(1)
        db.openHelper.writableDatabase.execSQL(
            "INSERT INTO message (conversation_id, role, text, reply_json, created_at) VALUES ($id, 'ASSISTANT', 'plain', '{not json', 2)",
        )
        val m = repo.observeMessages(id).first().single()
        assertEquals("plain", m.text)
        assertNull(m.reply)
    }

    @Test
    fun `mara letters survive storage and search`() = runBlocking {
        val id = repo.createConversation(1)
        repo.addMessage(id, MessageRole.USER, "chhâ chhô", null, 2)
        assertEquals("chhâ chhô", repo.observeMessages(id).first().single().text)
        assertEquals(1, repo.observeConversations("chhô").first().size)
    }
}
