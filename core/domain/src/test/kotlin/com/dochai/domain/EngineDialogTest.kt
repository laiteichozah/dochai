package com.dochai.domain

import com.dochai.domain.apps.LaunchResult
import com.dochai.domain.device.BatteryStatus
import com.dochai.domain.model.AssistantReply
import com.dochai.domain.model.Choice
import com.dochai.domain.model.ChoicePayload
import com.dochai.domain.model.ClarificationReason
import com.dochai.domain.model.ConversationContext
import com.dochai.domain.model.DateRelation
import com.dochai.domain.model.EngineEnvironment
import com.dochai.domain.model.EngineInput
import com.dochai.domain.model.ErrorKind
import com.dochai.domain.model.LaunchState
import com.dochai.domain.model.OfflineLimitKind
import com.dochai.domain.model.OutcomeStatus
import com.dochai.domain.model.Pending
import com.dochai.domain.model.ResultCard
import com.dochai.domain.model.UiAction
import com.dochai.testing.TestRig
import kotlinx.coroutines.test.runTest
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A conversation against the real engine with fakes. Sunday 6 Dec 2026, 19:42 UTC unless a test moves the clock. */
class EngineDialogTest {
    private class Session(val rig: TestRig = TestRig(), var env: EngineEnvironment = EngineEnvironment()) {
        var ctx = ConversationContext()

        suspend fun say(text: String): AssistantReply = send(EngineInput.Text(text))

        suspend fun send(input: EngineInput): AssistantReply {
            val turn = rig.engine.handle(input, ctx, env)
            ctx = turn.context
            return turn.reply
        }
    }

    // ---- time ----

    @Test
    fun `time uses the 12 hour or 24 hour setting`() = runTest {
        val s = Session()
        val r12 = s.say("what time is it")
        assertEquals("It's 7:42 PM.", r12.text)
        assertEquals(ResultCard.Time("7:42 PM", 19, 42), r12.card)
        s.env = EngineEnvironment(use24Hour = true)
        assertTrue(s.say("what time is it").text.contains("19:42"))
    }

    @Test
    fun `phrasing varies but the facts never do`() = runTest {
        val s = Session(rig = TestRig(picker = com.dochai.domain.engine.RotatingVariantPicker()))
        val first = s.say("time").text
        val second = s.say("time").text
        assertNotEquals(first, second)
        assertTrue(first.contains("7:42 PM") && second.contains("7:42 PM"))
    }

    // ---- date and follow-ups ----

    @Test
    fun `date today and relative dates state the exact date`() = runTest {
        val s = Session()
        assertEquals("Today is Sunday, 6 December 2026.", s.say("what's the date").text)
        assertEquals("Tomorrow is Monday, 7 December 2026.", s.say("what is the date tomorrow").text)
        val past = s.say("what day was yesterday")
        assertEquals("Yesterday was Saturday, 5 December 2026.", past.text)
        assertEquals(DateRelation.PAST, assertIs<ResultCard.Date>(past.card).relation)
        assertEquals("Next Friday is 11 December 2026.", s.say("what day is next friday").text)
    }

    @Test
    fun `follow ups reuse the previous answer's context`() = runTest {
        val s = Session()
        s.say("what time is it")
        val date = s.say("and the date?")
        assertTrue(date.text.contains("6 December 2026"), date.text)
        val tomorrow = s.say("and tomorrow?")
        assertTrue(tomorrow.text.contains("7 December 2026"), tomorrow.text)
        val friday = s.say("what about friday")
        assertTrue(friday.text.contains("11 December 2026"), friday.text)
        assertTrue(s.say("and the battery").text.contains("82%"))
    }

    @Test
    fun `follow up phrases without context do not guess`() = runTest {
        val s = Session()
        val r = s.say("and tomorrow")
        assertNull((r.card as? ResultCard.Date))
        assertEquals(OutcomeStatus.NOT_UNDERSTOOD, r.status)
    }

    @Test
    fun `context expires after 5 turns`() = runTest {
        val s = Session()
        s.say("what time is it")
        repeat(4) { s.say("purple monkey dishwasher") }
        assertNotNull(s.say("and tomorrow").card as? ResultCard.Date, "still valid on the 5th turn")

        s.say("what time is it")
        repeat(5) { s.say("purple monkey dishwasher") }
        assertNull(s.say("and tomorrow").card as? ResultCard.Date, "expired on the 6th turn")
        assertNull(s.ctx.lastIntentId)
    }

    @Test
    fun `context expires after 10 minutes`() = runTest {
        val s = Session()
        s.say("what's the date")
        s.rig.clock.advanceMinutes(11)
        assertNull(s.say("and tomorrow").card as? ResultCard.Date)
        // Still valid inside the window.
        s.say("what's the date")
        s.rig.clock.advanceMinutes(9)
        assertNotNull(s.say("and tomorrow").card as? ResultCard.Date)
    }

    @Test
    fun `date answers are right across a month end and a time zone`() = runTest {
        val s = Session()
        s.rig.clock.set(ZonedDateTime.of(2026, 12, 31, 23, 30, 0, 0, ZoneId.of("Asia/Yangon")))
        assertEquals("Tomorrow is Friday, 1 January 2027.", s.say("what is the date tomorrow").text)
        // 23:30 in Yangon is still 31 Dec locally even though it is 17:00 UTC on the same day.
        assertEquals("Today is Thursday, 31 December 2026.", s.say("what's the date").text)
    }

    // ---- battery ----

    @Test
    fun `battery wording follows the facts`() = runTest {
        val s = Session()
        assertEquals("Battery is at 82%.", s.say("battery").text)

        s.rig.battery.status = BatteryStatus(55, charging = true, full = false, minutesToFull = null, powerSaver = false)
        assertEquals("Battery is at 55% and charging.", s.say("battery").text)

        s.rig.battery.status = BatteryStatus(55, charging = true, full = false, minutesToFull = 65, powerSaver = false)
        val eta = s.say("battery")
        assertTrue(eta.text.contains("1 hour 5 minutes"), eta.text)
        val card = assertIs<ResultCard.Battery>(eta.card)
        assertEquals(65, card.minutesToFull)
        assertTrue(card.charging)

        s.rig.battery.status = BatteryStatus(100, charging = true, full = true, minutesToFull = null, powerSaver = false)
        assertEquals("Battery is full, at 100%.", s.say("battery").text)

        s.rig.battery.status = BatteryStatus(15, charging = false, full = false, minutesToFull = null, powerSaver = true)
        assertTrue(s.say("battery").text.endsWith("Battery Saver is on."))
    }

    @Test
    fun `unreadable battery is an honest error`() = runTest {
        val s = Session()
        s.rig.battery.status = null
        val r = s.say("battery level")
        assertEquals(OutcomeStatus.FAILED, r.status)
        assertEquals(ErrorKind.BATTERY_UNAVAILABLE, assertIs<ResultCard.Error>(r.card).kind)
    }

    // ---- opening apps ----

    @Test
    fun `opening an app says opening only after launching without error`() = runTest {
        val s = Session()
        val r = s.say("open camera")
        assertEquals("Opening Camera.", r.text)
        assertEquals(OutcomeStatus.LAUNCHED, r.status)
        assertEquals(listOf("pkg.camera"), s.rig.launcher.launched)
        assertEquals(LaunchState.LAUNCHED, assertIs<ResultCard.AppLaunch>(r.card).state)
    }

    @Test
    fun `a failed launch never claims success`() = runTest {
        val s = Session()
        s.rig.launcher.result = LaunchResult.Failed("boom")
        val r = s.say("open camera")
        assertEquals(OutcomeStatus.FAILED, r.status)
        assertFalse(r.text.startsWith("Opening"))
        assertIs<ResultCard.Error>(r.card)
        // A failure must not become "open it again" memory.
        assertNull(s.ctx.entity("appId"))
    }

    @Test
    fun `an app that disappeared is reported not launched`() = runTest {
        val s = Session()
        s.rig.launcher.result = LaunchResult.NotInstalled
        val r = s.say("open calculator")
        assertEquals(OutcomeStatus.FAILED, r.status)
        assertTrue(r.text.contains("Calculator"))
    }

    @Test
    fun `ambiguous app names ask and then launch the chosen app`() = runTest {
        val s = Session()
        val ask = s.say("open cam")
        assertEquals(OutcomeStatus.NEEDS_INPUT, ask.status)
        val card = assertIs<ResultCard.Clarification>(ask.card)
        assertEquals(ClarificationReason.AMBIGUOUS, card.reason)
        assertEquals(setOf("Camera", "CamScanner"), card.choices.map { it.label }.toSet())
        assertTrue(s.rig.launcher.launched.isEmpty(), "nothing may launch before the user chooses")
        assertIs<Pending.Clarification>(s.ctx.pending)

        val chosen = card.choices.first { it.label == "CamScanner" }
        val done = s.send(EngineInput.Chosen(chosen))
        assertEquals("Opening CamScanner.", done.text)
        assertEquals(listOf("pkg.camscanner"), s.rig.launcher.launched)
        assertNull(s.ctx.pending)
    }

    @Test
    fun `typing the name of one choice also resolves the clarification`() = runTest {
        val s = Session()
        s.say("open cam")
        val r = s.say("camscanner")
        assertEquals("Opening CamScanner.", r.text)
    }

    @Test
    fun `unknown apps are not found and offer nothing invented`() = runTest {
        val s = Session()
        val r = s.say("open nonexistentapp")
        assertEquals(OutcomeStatus.FAILED, r.status)
        assertTrue(r.text.contains("nonexistentapp"))
        assertTrue(s.rig.launcher.launched.isEmpty())
    }

    @Test
    fun `close but unknown names offer suggestions as choices`() = runTest {
        val s = Session()
        val r = s.say("open galery")
        // Single close match above the execute threshold opens it; a weaker one would only be offered.
        assertTrue(r.status == OutcomeStatus.LAUNCHED || r.card is ResultCard.Clarification, r.toString())
    }

    @Test
    fun `open with no app asks which one and the next answer fills the slot`() = runTest {
        val s = Session()
        val ask = s.say("open")
        assertEquals("Which app should I open?", ask.text)
        assertIs<Pending.SlotQuestion>(s.ctx.pending)
        val r = s.say("calculator")
        assertEquals("Opening Calculator.", r.text)
        assertNull(s.ctx.pending)
    }

    @Test
    fun `a short answer that is also a command word is still an app name`() = runTest {
        val s = Session()
        s.say("open")
        // "clock" is an alias of the time command, but here it answers "Which app?".
        assertEquals("Opening Clock.", s.say("clock").text)
    }

    @Test
    fun `cancel abandons a pending question`() = runTest {
        val s = Session()
        s.say("open")
        val r = s.say("never mind")
        assertEquals(OutcomeStatus.CANCELLED, r.status)
        assertNull(s.ctx.pending)
        assertTrue(s.rig.launcher.launched.isEmpty())
    }

    @Test
    fun `open it again repeats the last app, and asks when there is none`() = runTest {
        val s = Session()
        assertEquals("Which app should I open?", s.say("open it again").text)
        s.say("calculator")
        s.say("what time is it")
        val r = s.say("open it again")
        assertEquals("Opening Calculator.", r.text)
        assertEquals(listOf("pkg.calculator", "pkg.calculator"), s.rig.launcher.launched)
    }

    @Test
    fun `the last app is remembered across unrelated turns but not forever`() = runTest {
        val s = Session()
        s.say("open camera")
        repeat(4) { s.say("hello") }
        assertEquals("Opening Camera.", s.say("open it again").text)
        repeat(6) { s.say("hello") }
        assertEquals("Which app should I open?", s.say("open it again").text)
        s.say("open camera")
        s.rig.clock.advanceMinutes(11)
        assertEquals("Which app should I open?", s.say("open it again").text)
    }

    @Test
    fun `an empty app list is reported`() = runTest {
        val s = Session()
        s.rig.apps.apps = emptyList()
        assertEquals(ErrorKind.NO_APPS, assertIs<ResultCard.Error>(s.say("open camera").card).kind)
    }

    @Test
    fun `typos in the command verb and the app name still open the right app`() = runTest {
        val s = Session()
        assertEquals("Opening Camera.", s.say("opn camra").text)
    }

    // ---- conversation control and policy ----

    @Test
    fun `clear chat runs directly when history is saved`() = runTest {
        val s = Session()
        val r = s.say("clear chat")
        assertEquals(UiAction.ClearChat(discardCurrent = false), r.uiAction)
        assertNull(s.ctx.pending)
    }

    @Test
    fun `clear chat asks first when the chat is not being saved`() = runTest {
        val s = Session(env = EngineEnvironment(historySaved = false))
        val ask = s.say("clear chat")
        assertIs<ResultCard.Confirmation>(ask.card)
        assertNull(ask.uiAction, "nothing may happen before the user confirms")
        assertIs<Pending.Confirmation>(s.ctx.pending)

        val done = s.send(EngineInput.Confirmation(accepted = true))
        assertEquals(UiAction.ClearChat(discardCurrent = true), done.uiAction)
        assertNull(s.ctx.pending)
    }

    @Test
    fun `declining or typing no cancels the confirmation`() = runTest {
        val s = Session(env = EngineEnvironment(historySaved = false))
        s.say("clear chat")
        assertNull(s.send(EngineInput.Confirmation(false)).uiAction)
        s.say("clear chat")
        val r = s.say("no")
        assertNull(r.uiAction)
        assertEquals(OutcomeStatus.CANCELLED, r.status)
        s.say("clear chat")
        assertEquals(UiAction.ClearChat(true), s.say("yes").uiAction)
    }

    @Test
    fun `anything else abandons a confirmation and is handled normally`() = runTest {
        val s = Session(env = EngineEnvironment(historySaved = false))
        s.say("clear chat")
        val r = s.say("what time is it")
        assertIs<ResultCard.Time>(r.card)
        assertNull(s.ctx.pending)
    }

    @Test
    fun `confirmation without anything pending is harmless`() = runTest {
        val s = Session()
        val r = s.send(EngineInput.Confirmation(true))
        assertNull(r.uiAction)
        assertEquals("Nothing is waiting for a yes or no.", r.text)
        assertEquals("Nothing is waiting for an answer. What would you like to do?", s.say("yes").text)
    }

    @Test
    fun `a bare acknowledgement with nothing pending gets a small acknowledgement`() = runTest {
        val s = Session()
        val acks = setOf("Okay.", "Alright.", "Okay. I'm here if you need anything.")
        listOf("okay", "ok", "alright", "thanks ok", "got it").forEach { text ->
            val r = s.say(text)
            assertTrue(r.text in acks, "'$text' got '${r.text}'")
            assertNull(r.uiAction)
        }
    }

    @Test
    fun `ok still confirms when a confirmation is pending`() = runTest {
        val s = Session(env = EngineEnvironment(historySaved = false))
        s.say("clear chat")
        assertIs<Pending.Confirmation>(s.ctx.pending)
        assertEquals(UiAction.ClearChat(true), s.say("okay").uiAction)
        assertNull(s.ctx.pending)
    }

    @Test
    fun `pending confirmations expire`() = runTest {
        val s = Session(env = EngineEnvironment(historySaved = false))
        s.say("clear chat")
        s.rig.clock.advanceMinutes(11)
        val r = s.send(EngineInput.Confirmation(true))
        assertNull(r.uiAction)
    }

    @Test
    fun `help show commands and own settings hand work to the UI`() = runTest {
        val s = Session()
        val help = s.say("what can you do")
        assertTrue(assertIs<ResultCard.Help>(help.card).examples.isNotEmpty())
        assertEquals(UiAction.OpenCommands, s.say("show all commands").uiAction)
        val settings = s.say("open dochai settings")
        assertEquals(UiAction.OpenSettings, settings.uiAction)
        assertTrue(s.rig.launcher.launched.isEmpty(), "own settings are not an installed-app launch")
    }

    @Test
    fun `repeat that returns the last answer`() = runTest {
        val s = Session()
        assertEquals("There's nothing to repeat yet.", s.say("repeat that").text)
        val first = s.say("battery")
        assertEquals(first.text, s.say("say that again").text)
        assertEquals(first.card, s.say("repeat that").card)
    }

    @Test
    fun `greeting follows the time of day`() = runTest {
        val s = Session()
        s.rig.clock.set(ZonedDateTime.of(2026, 12, 6, 8, 0, 0, 0, ZoneId.of("UTC")))
        assertTrue(s.say("hello").text.startsWith("Good morning"))
        s.rig.clock.set(ZonedDateTime.of(2026, 12, 6, 14, 0, 0, 0, ZoneId.of("UTC")))
        assertTrue(s.say("hi").text.startsWith("Good afternoon"))
        s.rig.clock.set(ZonedDateTime.of(2026, 12, 6, 19, 0, 0, 0, ZoneId.of("UTC")))
        assertTrue(s.say("hey").text.startsWith("Good evening"))
        s.rig.clock.set(ZonedDateTime.of(2026, 12, 6, 2, 0, 0, 0, ZoneId.of("UTC")))
        assertFalse(s.say("hey").text.startsWith("Good"))
    }

    // ---- offline honesty ----

    @Test
    fun `internet requests are declined plainly with alternatives`() = runTest {
        val s = Session()
        val r = s.say("what's the weather")
        assertEquals("I work offline, so I can't check the weather.", r.text)
        assertEquals(OutcomeStatus.OFFLINE_LIMIT, r.status)
        val card = assertIs<ResultCard.OfflineLimit>(r.card)
        assertEquals(OfflineLimitKind.WEATHER, card.kind)
        assertEquals(3, card.alternatives.size)
        assertEquals(card.alternatives, r.suggestions)
    }

    @Test
    fun `time in another city is declined but names the place`() = runTest {
        val s = Session()
        val r = s.say("what time is it in tokyo")
        assertTrue(r.text.contains("tokyo"), r.text)
        assertEquals(OfflineLimitKind.WORLD_TIME, assertIs<ResultCard.OfflineLimit>(r.card).kind)
    }

    @Test
    fun `general questions get the generic offline answer`() = runTest {
        val s = Session()
        assertEquals(OutcomeStatus.OFFLINE_LIMIT, s.say("who is the president of france").status)
    }

    // ---- unknown input ----

    @Test
    fun `unknown input offers the three closest commands and acts on nothing`() = runTest {
        val s = Session()
        val r = s.say("purple monkey dishwasher")
        assertEquals(OutcomeStatus.NOT_UNDERSTOOD, r.status)
        val card = assertIs<ResultCard.Clarification>(r.card)
        assertEquals(ClarificationReason.NOT_UNDERSTOOD, card.reason)
        assertEquals(3, card.choices.size)
        assertTrue(s.rig.launcher.launched.isEmpty())
    }

    @Test
    fun `the date card does not repeat its weekday`() = runTest {
        val card = assertIs<ResultCard.Date>(Session().say("what's the date tomorrow").card)
        assertTrue(card.weekday !in card.display, "weekday '${card.weekday}' repeated in '${card.display}'")
    }

    @Test
    fun `a near miss asks did you mean with a runnable choice`() = runTest {
        val s = Session()
        // "batery" (one typo in a frame core word) now runs outright, which is safe for a read-only command. A typo in a word that is
        // not a core word is still a near miss.
        val r = s.say("what tim is it")
        val card = assertIs<ResultCard.Clarification>(r.card)
        assertEquals(ClarificationReason.DID_YOU_MEAN, card.reason)
        val answer = s.send(EngineInput.Chosen(card.choices.first()))
        assertIs<ResultCard.Time>(answer.card)
    }

    @Test
    fun `choosing a suggestion runs it as a command`() = runTest {
        val s = Session()
        val r = s.send(EngineInput.Chosen(Choice("What time is it?", ChoicePayload.RunCommand("What time is it?"))))
        assertIs<ResultCard.Time>(r.card)
    }

    @Test
    fun `blank input is not understood and changes nothing`() = runTest {
        val s = Session()
        val r = s.say("  ?!  ")
        assertEquals(OutcomeStatus.NOT_UNDERSTOOD, r.status)
    }

    @Test
    fun `an unreadable app index never crashes the engine`() = runTest {
        val s = Session(rig = TestRig(apps = object : com.dochai.testing.FakeAppsIndex() {
            override suspend fun apps() = throw IllegalStateException("index broke")
        }))
        val r = s.say("open camera")
        assertEquals(OutcomeStatus.FAILED, r.status)
        assertIs<ResultCard.Error>(r.card)
    }
}
