package com.dochai.feature.assistant

import com.dochai.domain.history.MessageRole
import com.dochai.testing.InMemoryConversations
import com.dochai.testing.InMemorySettings
import com.dochai.testing.RecordingDiagnostics
import com.dochai.testing.TestRig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryAndCommandsTest {
    private val dispatcher = StandardTestDispatcher()
    private val history = InMemoryConversations()
    private val settings = InMemorySettings()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private suspend fun seed(title: String, reply: String, now: Long) {
        val id = history.createConversation(now)
        history.addMessage(id, MessageRole.USER, title, null, now)
        history.addMessage(id, MessageRole.ASSISTANT, reply, null, now)
    }

    @Test
    fun `history lists conversations newest first and searches by text`() = runTest(dispatcher) {
        seed("what time is it", "It's 7:42 PM", now = 1_000)
        seed("battery level", "82%", now = 2_000)
        val vm = HistoryViewModel(history, settings, RecordingDiagnostics())
        vm.state.onEach { }.launchIn(backgroundScope)
        advanceTimeBy(500)
        advanceUntilIdle()
        val all = (vm.state.value.list as HistoryList.Loaded).items
        assertEquals(listOf("battery level", "what time is it"), all.map { it.title })

        vm.onQueryChange("7:42")
        advanceTimeBy(500)
        advanceUntilIdle()
        assertEquals(listOf("what time is it"), (vm.state.value.list as HistoryList.Loaded).items.map { it.title })

        vm.onQueryChange("zzz")
        advanceTimeBy(500)
        advanceUntilIdle()
        assertTrue((vm.state.value.list as HistoryList.Loaded).items.isEmpty())
    }

    @Test
    fun `deleting a conversation and deleting all report their outcome`() = runTest(dispatcher) {
        seed("a", "x", 1)
        seed("b", "y", 2)
        val vm = HistoryViewModel(history, settings, RecordingDiagnostics())
        val events = mutableListOf<HistoryEvent>()
        vm.events.onEach { events += it }.launchIn(backgroundScope)
        vm.state.onEach { }.launchIn(backgroundScope)
        advanceUntilIdle()
        vm.delete(1)
        advanceUntilIdle()
        assertEquals(1, history.conversationCount)
        vm.deleteAll()
        advanceUntilIdle()
        assertEquals(0, history.conversationCount)
        assertEquals(listOf(HistoryEvent.CONVERSATION_DELETED, HistoryEvent.ALL_DELETED), events)
    }

    @Test
    fun `history shows the off notice state when saving is disabled`() = runTest(dispatcher) {
        settings.setIncognito(true)
        val vm = HistoryViewModel(history, settings, RecordingDiagnostics())
        vm.state.onEach { }.launchIn(backgroundScope)
        advanceTimeBy(500)
        advanceUntilIdle()
        assertFalse(vm.state.value.historySaved)
    }

    @Test
    fun `the commands catalog lists only visible phase one commands and always has examples`() {
        val groups = CommandsViewModel(TestRig().registry).groups
        val ids = groups.flatMap { g -> g.commands.map { it.id } }
        assertTrue("time" in ids && "battery" in ids && "open_app" in ids && "help" in ids, "got $ids")
        assertFalse("affirm" in ids || "deny" in ids || "cancel" in ids, "hidden intents must not be listed")
        assertTrue(groups.flatMap { it.commands }.all { it.examples.isNotEmpty() && it.title.isNotBlank() })
    }
}
