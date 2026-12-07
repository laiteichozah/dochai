package com.dochai.feature.assistant

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.dochai.designsystem.theme.DochaiTheme
import com.dochai.domain.history.MessageRole
import com.dochai.domain.model.AssistantReply
import com.dochai.domain.model.Choice
import com.dochai.domain.model.ChoicePayload
import com.dochai.domain.model.ClarificationReason
import com.dochai.domain.model.DateRelation
import com.dochai.domain.model.OutcomeStatus
import com.dochai.domain.model.ResultCard
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The three fixes from the first device run: distinguishable app chips, one sentence per answer, Enter sends. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReplyRenderingUiTest {
    @get:Rule val compose = createComposeRule()

    private fun show(messages: List<UiMessage>, onChoice: (Choice) -> Unit = {}) = compose.setContent {
        DochaiTheme {
            AssistantScreen(
                state = AssistantUiState(messages = messages, loading = false), draft = "", snackbar = SnackbarHostState(),
                onDraftChange = {}, onSend = {}, onSuggestion = {}, onChoice = onChoice,
                onConfirm = {}, onDeleteMessage = {}, onNewConversation = {}, onOpenSettings = {},
            )
        }
    }

    private fun answer(text: String, card: ResultCard, suggestions: List<Choice> = emptyList()) = listOf(
        UiMessage(1, null, MessageRole.USER, "question", null),
        UiMessage(2, null, MessageRole.ASSISTANT, text, AssistantReply(text, card = card, status = OutcomeStatus.ANSWERED, suggestions = suggestions)),
    )

    @Test
    fun appChoicesThatShareALabelShowTheirPackage() {
        val choices = listOf(
            Choice("Calculator", ChoicePayload.LaunchApp("com.google.android.calculator", "Calculator")),
            Choice("Calculator", ChoicePayload.LaunchApp("com.sec.android.app.popupcalculator", "Calculator")),
            Choice("Calculator 2", ChoicePayload.LaunchApp("com.myscript.calculator", "Calculator 2")),
        )
        val prompt = "A few apps could be \"calculator\". Which one?"
        var picked: Choice? = null
        show(
            listOf(
                UiMessage(
                    1, null, MessageRole.ASSISTANT, prompt,
                    AssistantReply(prompt, card = ResultCard.Clarification(prompt, choices, ClarificationReason.AMBIGUOUS), status = OutcomeStatus.NEEDS_INPUT, suggestions = choices),
                ),
            ),
            onChoice = { picked = it },
        )
        compose.onNodeWithText("com.google.android.calculator", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("com.sec.android.app.popupcalculator", useUnmergedTree = true).assertIsDisplayed()
        // A unique label needs no second line.
        compose.onNodeWithText("com.myscript.calculator", useUnmergedTree = true).assertDoesNotExist()
        compose.onNode(hasText("com.sec.android.app.popupcalculator")).performClick()
        assertEquals("com.sec.android.app.popupcalculator", (picked?.payload as ChoicePayload.LaunchApp).appId)
    }

    /**
     * One message, not a bubble plus a card: exactly one "Dochai said: ..." item (a bubble and a card would make two), the sentence
     * appears as visible text at most once (the battery card's own status line), and Copy / Share / Delete survive on the card.
     */
    private fun assertShownOnce(sentence: String, card: ResultCard) {
        show(answer(sentence, card))
        compose.onAllNodesWithContentDescription("Dochai said: $sentence").assertCountEquals(1)
        val visible = compose.onAllNodes(hasText(sentence), useUnmergedTree = true).fetchSemanticsNodes().size
        assertTrue(visible <= 1, "'$sentence' is shown $visible times")
        compose.onNode(
            SemanticsMatcher("has Copy action") { node ->
                node.config.getOrNull(SemanticsActions.CustomActions)?.any { it.label == "Copy" } == true &&
                    node.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription)?.any { it.contains(sentence) } == true
            },
        ).assertExists()
    }

    @Test
    fun batterySaysItsSentenceOnce() = assertShownOnce(
        "Battery is at 93% and charging, about 11 minutes to full.",
        ResultCard.Battery(93, charging = true, full = false, minutesToFull = 11, powerSaver = false,
            statusLine = "Battery is at 93% and charging, about 11 minutes to full."),
    )

    @Test
    fun dateSaysItsSentenceOnce() = assertShownOnce(
        "Tomorrow is Tuesday, 8 December 2026.",
        ResultCard.Date("Tomorrow", "Tuesday", "8 December 2026", "2026-12-08", DateRelation.FUTURE),
    )

    @Test
    fun timeSaysItsSentenceOnce() = assertShownOnce("It's 10:49 AM.", ResultCard.Time("10:49 AM", 10, 49))

    @Test
    fun followUpChipsStillShowUnderAnAnswerCard() {
        val follow = listOf(Choice("And tomorrow?", ChoicePayload.RunCommand("And tomorrow?")))
        show(answer("Today is Monday, 7 December 2026.", ResultCard.Date("Today", "Monday", "7 December 2026", "2026-12-07", DateRelation.TODAY), follow))
        compose.onNodeWithText("And tomorrow?").assertIsDisplayed()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun enterSendsAndShiftEnterDoesNot() {
        val draft = mutableStateOf("what time is it")
        var sends = 0
        compose.setContent {
            DochaiTheme {
                AssistantScreen(
                    state = AssistantUiState(loading = false), draft = draft.value, snackbar = SnackbarHostState(),
                    onDraftChange = { draft.value = it }, onSend = { sends++ }, onSuggestion = {}, onChoice = {},
                    onConfirm = {}, onDeleteMessage = {}, onNewConversation = {}, onOpenSettings = {},
                )
            }
        }
        val field = compose.onNode(hasSetTextAction())
        field.performClick()
        field.performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Enter) } }
        assertEquals(0, sends, "Shift+Enter must not send")
        assertEquals("what time is it\n", draft.value, "Shift+Enter inserts a newline")
        field.performKeyInput { pressKey(Key.Enter) }
        assertEquals(1, sends, "Enter must send")
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun enterOnAnEmptyDraftDoesNothing() {
        var sends = 0
        compose.setContent {
            DochaiTheme {
                AssistantScreen(
                    state = AssistantUiState(loading = false), draft = "", snackbar = SnackbarHostState(),
                    onDraftChange = {}, onSend = { sends++ }, onSuggestion = {}, onChoice = {},
                    onConfirm = {}, onDeleteMessage = {}, onNewConversation = {}, onOpenSettings = {},
                )
            }
        }
        val field = compose.onNode(hasSetTextAction())
        field.performClick()
        field.performKeyInput { pressKey(Key.Enter) }
        assertEquals(0, sends)
    }
}
