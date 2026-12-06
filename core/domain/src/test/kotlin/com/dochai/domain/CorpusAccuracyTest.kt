package com.dochai.domain

import com.dochai.domain.engine.Interpretation
import com.dochai.domain.engine.Interpreter
import com.dochai.domain.model.DateOrder
import com.dochai.domain.registry.IntentRegistry
import com.dochai.domain.registry.MatchContext
import com.dochai.testing.Corpus
import java.io.File
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Runs the English utterance corpus through the real normalizer, matcher and thresholds.
 * Accuracy is written to build/reports/corpus/accuracy.txt; any regression below the bar fails the build.
 */
class CorpusAccuracyTest {
    private val registry = IntentRegistry.load("en")
    private val interpreter = Interpreter(registry)
    private val ctx = MatchContext(lastIntentId = null, today = LocalDate.of(2026, 12, 6), dateOrder = DateOrder.DAY_MONTH)

    @Test
    fun `english corpus meets the accuracy bar`() {
        val entries = Corpus.load("corpus/en-phase1.tsv")
        assertTrue(entries.size >= 300, "Corpus must hold at least 300 utterances, has ${entries.size}")

        val failures = mutableListOf<String>()
        entries.forEach { e ->
            val result = interpreter.interpret(interpreter.normalizer.normalize(e.utterance), ctx)
            val ok = when {
                e.expectedIntent == null -> result !is Interpretation.Run
                e.soft -> when (result) {
                    is Interpretation.Run -> result.candidate.intent.id == e.expectedIntent
                    is Interpretation.Clarify -> result.candidates.any { it.intent.id == e.expectedIntent }
                    is Interpretation.Fallback -> false
                }
                result is Interpretation.Run && result.candidate.intent.id == e.expectedIntent ->
                    e.expectedSlots.all { (k, v) -> result.candidate.slots[k] == v }
                else -> false
            }
            if (!ok) failures += "'${e.utterance}' expected ${e.expectedIntent ?: "no action"} ${e.expectedSlots} but got ${describe(result)}"
        }

        val accuracy = 1.0 - failures.size.toDouble() / entries.size
        val report = buildString {
            appendLine("English corpus: ${entries.size} utterances, ${entries.size - failures.size} correct, accuracy ${"%.2f".format(accuracy * 100)}%")
            appendLine("Negative cases (must not act): ${entries.count { it.expectedIntent == null }}")
            failures.forEach { appendLine("FAIL $it") }
        }
        File("build/reports/corpus").apply { mkdirs() }.resolve("accuracy.txt").writeText(report)
        println(report)
        assertTrue(failures.isEmpty(), "Corpus regressions:\n" + failures.joinToString("\n"))
    }

    private fun describe(r: Interpretation) = when (r) {
        is Interpretation.Run -> "run ${r.candidate.intent.id} ${r.candidate.slots} (${"%.2f".format(r.candidate.score)})"
        is Interpretation.Clarify -> "clarify ${r.candidates.map { it.intent.id to "%.2f".format(it.score) }}"
        is Interpretation.Fallback -> "fallback"
    }
}
