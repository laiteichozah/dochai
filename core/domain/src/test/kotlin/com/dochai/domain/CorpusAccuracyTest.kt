package com.dochai.domain

import com.dochai.testing.Corpus
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Runs the English TUNING corpus through the real normalizer, matcher and thresholds.
 * The grammar was tuned against this file, so its accuracy is a regression bar, not a measure of real-world understanding.
 * For that, see [HeldOutAccuracyTest]. Accuracy is written to build/reports/corpus/accuracy.txt.
 */
class CorpusAccuracyTest {
    private val evaluator = CorpusEvaluator()

    @Test
    fun `english corpus meets the accuracy bar`() {
        val entries = Corpus.load("corpus/en-phase1.tsv")
        assertTrue(entries.size >= 300, "Corpus must hold at least 300 utterances, has ${entries.size}")

        val results = evaluator.evaluate(entries)
        val failures = results.filter { !it.ok }
            .map { "'${it.entry.utterance}' expected ${it.entry.expectedIntent ?: "no action"} ${it.entry.expectedSlots} but got ${it.got}" }

        val accuracy = 1.0 - failures.size.toDouble() / entries.size
        val report = buildString {
            appendLine("English tuning corpus: ${entries.size} utterances, ${entries.size - failures.size} correct, accuracy ${"%.2f".format(accuracy * 100)}%")
            appendLine("Negative cases (must not act): ${entries.count { it.expectedIntent == null }}")
            failures.forEach { appendLine("FAIL $it") }
        }
        File("build/reports/corpus").apply { mkdirs() }.resolve("accuracy.txt").writeText(report)
        println(report)
        assertTrue(failures.isEmpty(), "Corpus regressions:\n" + failures.joinToString("\n"))
    }
}
