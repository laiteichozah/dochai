package com.dochai.domain

import com.dochai.domain.engine.Interpretation
import com.dochai.domain.registry.IntentRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The paraphrase frames and the lookup guard: what they must accept, and (more important) what they must leave alone. */
class FrameAndGuardTest {
    private val evaluator = CorpusEvaluator()
    private val registry = IntentRegistry.load("en")

    private fun outcome(text: String): String {
        val r = evaluator.interpreter.interpret(
            evaluator.interpreter.normalizer.normalize(text),
            com.dochai.domain.registry.MatchContext(null, java.time.LocalDate.of(2026, 12, 6), com.dochai.domain.model.DateOrder.DAY_MONTH),
        )
        return when (r) {
            is Interpretation.Run -> "run:${r.candidate.intent.id}"
            is Interpretation.Clarify -> "clarify"
            is Interpretation.Fallback -> "fallback"
        }
    }

    @Test
    fun `plain requests wrapped in everyday words run`() {
        mapOf(
            "give me the time" to "run:time",
            "any idea what the time is" to "run:time",
            "what time is it at the moment" to "run:time",
            "tell me today's date" to "run:date",
            "which day is it today" to "run:date",
            "how much power is left on my phone" to "run:battery",
            "thanks heaps" to "run:thanks",
            "yes do it" to "run:affirm",
            "no thank you" to "run:deny",
        ).forEach { (text, expected) -> assertEquals(expected, outcome(text), text) }
    }

    @Test
    fun `a content word outside the frame stops it matching`() {
        listOf(
            "what time does the movie start", "the time of my life", "my time is valuable", "the date was lovely",
            "battery low warning sound", "i need a new phone battery", "my battery is dead and i am sad", "date of birth form",
        ).forEach { assertTrue(!outcome(it).startsWith("run:"), "'$it' must not run, was ${outcome(it)}") }
    }

    @Test
    fun `the lookup catch-all leaves arithmetic, conversions and questions about the assistant alone`() {
        listOf("what is 5 plus 5", "what is 15 percent of 80", "how many km is a mile", "what is your name", "what is my name")
            .forEach { assertTrue(outcome(it) != "run:needs_internet", "'$it' must not become a web lookup, was ${outcome(it)}") }
        assertEquals("run:needs_internet", outcome("who is the prime minister of canada"))
        assertEquals("run:needs_internet", outcome("what does serendipity mean"))
    }

    @Test
    fun `specific grammar beats open app`() {
        assertEquals("run:help", outcome("what are you able to do"))
        assertEquals("run:open_own_settings", outcome("take me to dochai settings"))
        assertEquals("run:open_again", outcome("open the same one again"))
        assertEquals("run:open_app", outcome("open the settings"))
    }

    @Test
    fun `frame cores of different intents never overlap`() {
        // needs_internet holds several kinds that may share nothing either; every pair of distinct frames must be disjoint on cores.
        val all = registry.intents.flatMap { i -> i.frames.map { i.id to it.cores } }
        for (a in all.indices) for (b in a + 1 until all.size) {
            val overlap = all[a].second intersect all[b].second
            assertTrue(overlap.isEmpty(), "Frames of ${all[a].first} and ${all[b].first} share core words $overlap")
        }
    }

    @Test
    fun `no frame lists a content word as a shared wrapper`() {
        val shared = registry.locale.frameWrappers.toSet()
        val cores = registry.intents.flatMap { i -> i.frames.flatMap { it.cores } }.toSet()
        assertTrue((shared intersect cores).isEmpty(), "Shared wrappers that are also cores: ${shared intersect cores}")
    }
}
