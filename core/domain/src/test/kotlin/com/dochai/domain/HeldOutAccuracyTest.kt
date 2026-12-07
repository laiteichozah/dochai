package com.dochai.domain

import com.dochai.testing.Corpus
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Measures the engine on utterances it was NOT tuned on (corpus/en-heldout.tsv).
 *
 * This test REPORTS accuracy and deliberately does not fail on a miss: a failing gate invites tuning against the set, which would
 * destroy its value. It fails only on problems with the set itself: too small, or an utterance also present in the tuning corpus.
 * Read the numbers in build/reports/corpus/heldout-accuracy.txt (also printed). Commands below 90% are flagged.
 *
 * The set was written by the same assistant that wrote the grammar, so treat the result as an optimistic bound, not a user study.
 */
class HeldOutAccuracyTest {
    private val evaluator = CorpusEvaluator()

    @Test
    fun `held-out set is separate from the tuning corpus and its accuracy is reported`() {
        val heldOut = Corpus.loadOrNull("corpus/en-heldout.tsv")
        if (heldOut == null) {
            println("No held-out set present (corpus/en-heldout.tsv); nothing measured.")
            return
        }
        val tuning = CorpusAccuracyTest.TUNING_FILES.flatMap { Corpus.load(it) }
        assertTrue(heldOut.size >= 100, "Held-out set must hold at least 100 utterances, has ${heldOut.size}")

        val tuned = tuning.map { evaluator.normalize(it.utterance) }.toSet()
        val overlap = heldOut.filter { evaluator.normalize(it.utterance) in tuned }.map { it.utterance }
        assertTrue(overlap.isEmpty(), "Held-out rows also in the tuning corpus (write fresh ones): $overlap")
        val dupes = heldOut.groupBy { evaluator.normalize(it.utterance) }.filter { it.value.size > 1 }.keys
        assertTrue(dupes.isEmpty(), "Duplicate held-out rows: $dupes")

        val results = evaluator.evaluate(heldOut)
        val total = results.count { it.ok }
        val report = buildString {
            appendLine("English HELD-OUT set: ${results.size} utterances, $total correct, accuracy ${pct(total, results.size)}")
            appendLine("(Not tuned on. Optimistic bound: written by the same assistant as the grammar.)")
            appendLine("Strict accuracy = ran the expected intent (or correctly did nothing). Breakdown of the rest:")
            CorpusEvaluator.Outcome.entries.forEach { o -> appendLine("  %-20s %3d".format(o, results.count { it.outcome == o })) }
            appendLine("  (ASKED_RIGHT_INTENT = asked \"did you mean...?\" offering the right intent: safe, but costs the user a tap.)")
            appendLine("  (WRONG_ACTION = ran a different intent, or acted when it should not: the serious failures.)")
            val wrong = results.filter { it.outcome == CorpusEvaluator.Outcome.WRONG_ACTION }
            appendLine("  WRONG_ACTION with a side effect (risk above READ_ONLY): ${wrong.count { it.sideEffect }}; text-only replies: ${wrong.count { !it.sideEffect }}")
            val mustNot = results.filter { it.entry.expectedIntent == null }
            appendLine("  Must-not-act rows that ran something: ${mustNot.count { !it.ok }} of ${mustNot.size}")
            appendLine()
            appendLine("Per command (expected intent, 'nonrun' = must not act):")
            results.groupBy { it.group }.toSortedMap().forEach { (group, rows) ->
                val ok = rows.count { it.ok }
                val flag = if (ok.toDouble() / rows.size < 0.90) "  <-- BELOW 90%" else ""
                appendLine("  %-18s %3d/%-3d %s%s".format(group, ok, rows.size, pct(ok, rows.size), flag))
            }
            appendLine()
            appendLine("Misses:")
            results.filter { !it.ok }.forEach {
                appendLine("  [${it.outcome}] '${it.entry.utterance}' expected ${if (it.entry.soft) "soft:" else ""}${it.entry.expectedIntent ?: "no action"} " +
                    "${it.entry.expectedSlots} but got ${it.got}")
            }
        }
        File("build/reports/corpus").apply { mkdirs() }.resolve("heldout-accuracy.txt").writeText(report)
        println(report)
    }

    private fun pct(ok: Int, n: Int) = "%.1f%%".format(100.0 * ok / n)
}
