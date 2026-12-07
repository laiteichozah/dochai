package com.dochai.domain

import com.dochai.domain.apps.AppMatcher
import com.dochai.domain.apps.AppResolution
import com.dochai.domain.engine.Interpretation
import com.dochai.domain.engine.Interpreter
import com.dochai.domain.model.DateOrder
import com.dochai.domain.registry.IntentRegistry
import com.dochai.domain.registry.MatchContext
import com.dochai.testing.CorpusEntry
import com.dochai.testing.FakeAppsIndex
import java.time.LocalDate

/** Scores corpus rows through the real normalizer, matcher and thresholds. Shared by the tuning and held-out tests. */
class CorpusEvaluator(locale: String = "en") {
    private val registry = IntentRegistry.load(locale)
    val interpreter = Interpreter(registry)
    private val ctx = MatchContext(lastIntentId = null, today = LocalDate.of(2026, 12, 6), dateOrder = DateOrder.DAY_MONTH)

    /** How a row came out. WRONG_ACTION is the serious one: Dochai did something the user did not ask for. */
    enum class Outcome { CORRECT, ASKED_RIGHT_INTENT, MISSED, WRONG_ACTION }

    data class Result(
        val entry: CorpusEntry,
        val ok: Boolean,
        val got: String,
        val outcome: Outcome,
        /** The intent that ran can change something (risk above READ_ONLY: launch an app, clear the chat). Text-only replies are false. */
        val sideEffect: Boolean = false,
    ) {
        /** Group key for per-command reporting: the expected intent, or "nonrun". */
        val group: String get() = entry.expectedIntent ?: "nonrun"
    }

    private val appMatcher = AppMatcher(interpreter.normalizer)

    /**
     * An utterance that should do nothing but is read as "open <name>" is harmless when no installed app matches: the real handler
     * answers "I couldn't find an app called ..." and launches nothing (AppMatcher refuses weak matches). Judged end to end against the
     * fake installed-app list, so "open sesame" is not counted as a wrong action.
     */
    private fun opensNothing(result: Interpretation): Boolean {
        val run = (result as? Interpretation.Run)?.candidate ?: return false
        if (run.intent.id != "open_app") return false
        val query = run.slots["app"] ?: return false
        return appMatcher.resolve(query, FakeAppsIndex.DEFAULT_APPS) is AppResolution.NotFound
    }

    fun evaluate(entries: List<CorpusEntry>): List<Result> = entries.map { e ->
        val result = interpreter.interpret(interpreter.normalizer.normalize(e.utterance), ctx)
        val ok = when {
            e.expectedIntent == null -> result !is Interpretation.Run || opensNothing(result)
            e.soft -> when (result) {
                is Interpretation.Run -> result.candidate.intent.id == e.expectedIntent
                is Interpretation.Clarify -> result.candidates.any { it.intent.id == e.expectedIntent }
                is Interpretation.Fallback -> false
            }
            result is Interpretation.Run && result.candidate.intent.id == e.expectedIntent ->
                e.expectedSlots.all { (k, v) -> result.candidate.slots[k] == v }
            else -> false
        }
        val outcome = when {
            ok -> Outcome.CORRECT
            e.expectedIntent != null && result is Interpretation.Clarify && result.candidates.any { it.intent.id == e.expectedIntent } ->
                Outcome.ASKED_RIGHT_INTENT
            result is Interpretation.Run -> Outcome.WRONG_ACTION
            else -> Outcome.MISSED
        }
        val ran = (result as? Interpretation.Run)?.candidate?.intent
        Result(e, ok, describe(result), outcome, sideEffect = ran != null && ran.definition.risk != com.dochai.domain.model.RiskTier.READ_ONLY)
    }

    fun normalize(text: String): String = interpreter.normalizer.normalize(text).text

    private fun describe(r: Interpretation) = when (r) {
        is Interpretation.Run -> "run ${r.candidate.intent.id} ${r.candidate.slots} (${"%.2f".format(r.candidate.score)})"
        is Interpretation.Clarify -> "clarify ${r.candidates.map { it.intent.id to "%.2f".format(it.score) }}"
        is Interpretation.Fallback -> "fallback"
    }
}
