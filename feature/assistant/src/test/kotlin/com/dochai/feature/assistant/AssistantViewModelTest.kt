package com.dochai.feature.assistant

import androidx.lifecycle.SavedStateHandle
import com.dochai.domain.history.MessageRole
import com.dochai.domain.model.ChoicePayload
import com.dochai.domain.model.ResultCard
import com.dochai.domain.settings.AppSettings
import com.dochai.domain.settings.HistoryRetention
import com.dochai.testing.FakeDeviceFormats
import com.dochai.testing.InMemoryConversations
import com.dochai.testing.InMemorySettings
import com.dochai.testing.RecordingDiagnostics
import com.dochai.testing.TestRig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AssistantViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var rig: TestRig
    private lateinit var history: InMemoryConversations
    private lateinit var settings: InMemorySettings
    private lateinit var diagnostics: RecordingDiagnostics

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        rig = TestRig()
        history = InMemoryConversations()
        settings = InMemorySettings()
        diagnostics = RecordingDiagnostics()
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) =
        AssistantViewModel(rig.engine, history, settings, FakeDeviceFormats(), rig.clock, diagnostics, handle)

    private fun TestScope.started(vm: AssistantViewModel): AssistantViewModel {
        // The state flow only runs while observed, exactly as in the UI.
        vm.state.onEach { }.launchIn(backgroundScope)
        advanceUntilIdle()
        return vm
    }

    @Test
    fun `a fresh conversation is empty and finished loading`() = runTest(dispatcher) {
        val vm = started(viewModel())
        assertTrue(vm.state.value.messages.isEmpty())
        assertFalse(vm.state.value.loading)
    }

    @Test
    fun `sending a command adds the user line and the assistant card`() = runTest(dispatcher) {
        val vm = started(viewModel())
        vm.send("what time is it")
        advanceUntilIdle()
        val messages = vm.state.value.messages
        assertEquals(listOf(MessageRole.USER, MessageRole.ASSISTANT), messages.map { it.role })
        assertEquals("what time is it", messages[0].text)
        assertTrue(messages[1].reply?.card is ResultCard.Time)
        assertFalse(vm.state.value.busy)
    }

    @Test
    fun `a blank draft sends nothing`() = runTest(dispatcher) {
        val vm = started(viewModel())
        vm.onDraftChange("   ")
        vm.sendDraft()
        advanceUntilIdle()
        assertTrue(vm.state.value.messages.isEmpty())
    }

    @Test
    fun `sending the draft clears it`() = runTest(dispatcher) {
        val vm = started(viewModel())
        vm.onDraftChange("battery")
        vm.sendDraft()
        advanceUntilIdle()
        assertEquals("", vm.draft.value)
        assertEquals(2, vm.state.value.messages.size)
    }

    @Test
    fun `conversations are saved to history with a title from the first message`() = runTest(dispatcher) {
        val vm = started(viewModel())
        vm.send("what time is it")
        advanceUntilIdle()
        assertEquals(1, history.conversationCount)
        val saved = history.messagesOf(1)
        assertEquals(listOf(MessageRole.USER, MessageRole.ASSISTANT), saved.map { it.role })
        assertNotNull(saved[1].reply)
        assertTrue(vm.state.value.messages.all { it.dbId != null })
    }

    @Test
    fun `incognito saves nothing and says so`() = runTest(dispatcher) {
        settings.setIncognito(true)
        val vm = started(viewModel())
        vm.send("what time is it")
        advanceUntilIdle()
        assertEquals(0, history.conversationCount)
        assertFalse(vm.state.value.historySaved)
        assertEquals(2, vm.state.value.messages.size)
        assertTrue(vm.state.value.messages.all { it.dbId == null })
    }

    @Test
    fun `dont save retention saves nothing`() = runTest(dispatcher) {
        settings.setRetention(HistoryRetention.DONT_SAVE)
        val vm = started(viewModel())
        vm.send("battery")
        advanceUntilIdle()
        assertEquals(0, history.conversationCount)
    }

    @Test
    fun `a failed history write is logged and the conversation carries on`() = runTest(dispatcher) {
        history.failWrites = true
        val vm = started(viewModel())
        vm.send("what time is it")
        advanceUntilIdle()
        assertEquals(2, vm.state.value.messages.size)
        assertTrue(diagnostics.recorded.any { it.first == "assistant.save" })
        assertTrue(vm.state.value.messages.none { it.notice != null })
    }

    @Test
    fun `an unclear command offers choices and picking one runs it`() = runTest(dispatcher) {
        val vm = started(viewModel())
        vm.send("open cam")
        advanceUntilIdle()
        val card = vm.state.value.messages.last().reply?.card
        assertTrue(card is ResultCard.Clarification, "expected a clarification, got $card")
        val choice = card.choices.first { it.payload is ChoicePayload.LaunchApp }
        vm.choose(choice)
        advanceUntilIdle()
        assertEquals(listOf((choice.payload as ChoicePayload.LaunchApp).appId), rig.launcher.launched)
        // The transcript shows what the user tapped, as their own line.
        assertTrue(vm.state.value.messages.any { it.role == MessageRole.USER && it.text == choice.label })
    }

    @Test
    fun `new conversation clears the screen and the next message starts a new history entry`() = runTest(dispatcher) {
        val vm = started(viewModel())
        vm.send("what time is it")
        advanceUntilIdle()
        vm.newConversation()
        advanceUntilIdle()
        assertTrue(vm.state.value.messages.isEmpty())
        vm.send("battery")
        advanceUntilIdle()
        assertEquals(2, history.conversationCount)
    }

    @Test
    fun `deleting a message removes it from the screen and from history`() = runTest(dispatcher) {
        val vm = started(viewModel())
        vm.send("what time is it")
        advanceUntilIdle()
        val first = vm.state.value.messages.first()
        vm.deleteMessage(first.key)
        advanceUntilIdle()
        assertEquals(1, vm.state.value.messages.size)
        assertEquals(1, history.messagesOf(1).size)
    }

    @Test
    fun `opening a saved conversation loads its messages`() = runTest(dispatcher) {
        val first = started(viewModel())
        first.send("what time is it")
        advanceUntilIdle()
        val reopened = started(viewModel(SavedStateHandle(mapOf(AssistantViewModel.ARG_CONVERSATION to 1L))))
        assertEquals(2, reopened.state.value.messages.size)
        assertEquals("what time is it", reopened.state.value.messages.first().text)
    }

    @Test
    fun `a command argument is sent once and not again after the handle is restored`() = runTest(dispatcher) {
        val handle = SavedStateHandle(mapOf(AssistantViewModel.ARG_COMMAND to "what time is it"))
        val vm = started(viewModel(handle))
        assertEquals(2, vm.state.value.messages.size)
        // Process death: a new ViewModel gets the same saved state, including the "already sent" flag.
        val restored = started(viewModel(handle))
        assertEquals(2, restored.state.value.messages.size)
        assertEquals(1, history.conversationCount)
    }

    @Test
    fun `the engine context survives a restored handle so a follow up still works`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val vm = started(viewModel(handle))
        vm.send("what is the date today")
        advanceUntilIdle()
        val restored = started(viewModel(handle))
        restored.send("and tomorrow")
        advanceUntilIdle()
        val card = restored.state.value.messages.last().reply?.card
        assertTrue(card is ResultCard.Date, "follow-up should reuse the date intent, got $card")
    }

    @Test
    fun `deleting the open conversation elsewhere resets the screen`() = runTest(dispatcher) {
        val vm = started(viewModel())
        vm.send("what time is it")
        advanceUntilIdle()
        history.deleteAll()
        advanceUntilIdle()
        assertTrue(vm.state.value.messages.isEmpty())
    }

    @Test
    fun `clear chat discards the conversation when asked to`() = runTest(dispatcher) {
        val vm = started(viewModel())
        vm.send("what time is it")
        advanceUntilIdle()
        vm.send("clear the chat")
        advanceUntilIdle()
        val remaining = vm.state.value.messages
        assertTrue(remaining.size <= 1, "only the farewell may remain, got ${remaining.size}")
        assertNull(remaining.firstOrNull { it.role == MessageRole.USER })
    }

    @Test
    fun `the default settings value saves history`() {
        assertTrue(AppSettings().historySaved)
    }
}
