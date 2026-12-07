package com.dochai.feature.assistant

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.runtime.mutableStateOf
import com.dochai.designsystem.theme.DochaiTheme
import com.dochai.domain.history.Conversation
import com.dochai.domain.history.MessageRole
import com.dochai.domain.model.AssistantReply
import com.dochai.domain.model.Choice
import com.dochai.domain.model.ChoicePayload
import com.dochai.domain.model.ClarificationReason
import com.dochai.domain.model.OutcomeStatus
import com.dochai.domain.model.ResultCard
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Core UI behavior of the Assistant, History and Commands screens. Needs Robolectric to run on the JVM. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AssistantScreensUiTest {
    @get:Rule val compose = createComposeRule()

    private fun assistant(
        state: AssistantUiState,
        draft: String = "",
        onSend: () -> Unit = {},
        onSuggestion: (String) -> Unit = {},
        onChoice: (Choice) -> Unit = {},
        onDraft: (String) -> Unit = {},
    ) = compose.setContent {
        DochaiTheme {
            AssistantScreen(
                state = state, draft = draft, snackbar = SnackbarHostState(),
                onDraftChange = onDraft, onSend = onSend, onSuggestion = onSuggestion, onChoice = onChoice,
                onConfirm = {}, onDeleteMessage = {}, onNewConversation = {}, onOpenSettings = {},
            )
        }
    }

    @Test
    fun emptyConversationShowsReadinessChipWithoutADeadAction() {
        assistant(AssistantUiState(loading = false))
        val label = "Setup incomplete — coming in a later update"
        compose.onNodeWithText(label).assertIsDisplayed()
        // The chip explains a state; it must not be tappable while there is nothing behind it (Phase 1 rule).
        compose.onNode(hasText(label) and hasClickAction()).assertDoesNotExist()
    }

    @Test
    fun starterSuggestionsSendTheirText() {
        var sent: String? = null
        assistant(AssistantUiState(loading = false), onSuggestion = { sent = it })
        compose.onNodeWithText("Battery level").performClick()
        assertEquals("Battery level", sent)
    }

    @Test
    fun sendButtonNeedsText() {
        val draft = mutableStateOf("")
        compose.setContent {
            DochaiTheme {
                AssistantScreen(
                    state = AssistantUiState(loading = false), draft = draft.value, snackbar = SnackbarHostState(),
                    onDraftChange = { draft.value = it }, onSend = {}, onSuggestion = {}, onChoice = {},
                    onConfirm = {}, onDeleteMessage = {}, onNewConversation = {}, onOpenSettings = {},
                )
            }
        }
        compose.onNodeWithContentDescription("Send").assertIsNotEnabled()
        compose.onNodeWithText("Type a command").performTextInput("what time is it")
        compose.onNodeWithContentDescription("Send").assertIsEnabled()
    }

    @Test
    fun notSavedNoticeShowsWhenHistoryIsOff() {
        assistant(AssistantUiState(loading = false, historySaved = false))
        compose.onNodeWithText("This conversation isn't being saved.").assertIsDisplayed()
    }

    @Test
    fun onlyTheNewestClarificationCanBeAnswered() {
        val choices = listOf(Choice("Camera", ChoicePayload.LaunchApp("pkg.camera", "Camera")), Choice("CamScanner", ChoicePayload.LaunchApp("pkg.camscanner", "CamScanner")))
        fun clarification(prompt: String) = AssistantReply(
            prompt, card = ResultCard.Clarification(prompt, choices, ClarificationReason.AMBIGUOUS), status = OutcomeStatus.NEEDS_INPUT, suggestions = choices,
        )
        val messages = listOf(
            UiMessage(1, null, MessageRole.ASSISTANT, "Old question?", clarification("Old question?")),
            UiMessage(2, null, MessageRole.USER, "open cam", null),
            UiMessage(3, null, MessageRole.ASSISTANT, "New question?", clarification("New question?")),
        )
        var picked: Choice? = null
        assistant(AssistantUiState(messages = messages, loading = false), onChoice = { picked = it })
        compose.onAllNodesWithText("Camera").assertCountEquals(2)
        compose.onAllNodesWithText("Camera")[0].assertIsNotEnabled()
        compose.onAllNodesWithText("Camera")[1].performClick()
        assertTrue(picked?.label == "Camera")
    }

    @Test
    fun historyShowsItsEmptyAndNoResultStates() {
        compose.setContent {
            DochaiTheme {
                HistoryScreen(HistoryUiState(list = HistoryList.Loaded(emptyList())), SnackbarHostState(), {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("No conversations yet").assertIsDisplayed()
        compose.onNodeWithText("Start a conversation").assertIsDisplayed()
    }

    @Test
    fun historyRowsOpenAndConfirmBeforeDeleting() {
        var opened: Long? = null
        var deleted: Long? = null
        val item = Conversation(7, "what time is it", 0, 1_000, 2)
        compose.setContent {
            DochaiTheme {
                HistoryScreen(HistoryUiState(list = HistoryList.Loaded(listOf(item))), SnackbarHostState(), {}, { opened = it }, { deleted = it }, {}, {})
            }
        }
        compose.onNodeWithText("what time is it").performClick()
        assertEquals(7L, opened)
        compose.onNodeWithContentDescription("Delete conversation").performClick()
        compose.onNodeWithText("Delete this conversation?").assertIsDisplayed()
        assertEquals(null, deleted)
        compose.onNodeWithText("Delete").performClick()
        assertEquals(7L, deleted)
    }

    @Test
    fun commandsListExamplesAndAnHonestComingLaterNote() {
        var tried: String? = null
        val groups = listOf(CommandGroup("Basics", listOf(CommandEntry("time", "Time", "Tell you the time.", listOf("What time is it?")))))
        compose.setContent { DochaiTheme { CommandsScreen(groups, { tried = it }) } }
        compose.onNodeWithText("What time is it?").performClick()
        assertEquals("What time is it?", tried)
        compose.onNodeWithText("Coming later").assertIsDisplayed()
    }
}
