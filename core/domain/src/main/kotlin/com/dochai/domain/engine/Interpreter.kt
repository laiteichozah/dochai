package com.dochai.domain.engine

import com.dochai.domain.registry.IntentCandidate
import com.dochai.domain.registry.IntentMatcher
import com.dochai.domain.registry.IntentRegistry
import com.dochai.domain.registry.MatchContext
import com.dochai.domain.registry.RegisteredIntent
import com.dochai.domain.registry.Thresholds
import com.dochai.domain.text.NormalizedInput

/** What the engine decided to do with an utterance, before any side effect. */
sealed interface Interpretation {
    /** Confident: run this candidate (subject to policy). */
    data class Run(val candidate: IntentCandidate) : Interpretation

    /** 0.60-0.85, or two near-equal intents: ask with choice chips. */
    data class Clarify(val candidates: List<IntentCandidate>, val ambiguous: Boolean) : Interpretation

    /** Below 0.60: say so and offer the closest commands. */
    data class Fallback(val closest: List<RegisteredIntent>) : Interpretation
}

/** Matching plus the Section 11.3 thresholds. Pure and synchronous, so the utterance corpus can test it directly. */
class Interpreter(registry: IntentRegistry) {
    private val matcher = IntentMatcher(registry)
    val normalizer = registry.normalizer

    fun candidates(input: NormalizedInput, ctx: MatchContext): List<IntentCandidate> = matcher.match(input, ctx)

    fun closest(input: NormalizedInput, limit: Int = 3): List<RegisteredIntent> = matcher.closest(input, limit)

    fun interpret(input: NormalizedInput, ctx: MatchContext): Interpretation = decide(candidates(input, ctx), input)

    fun decide(all: List<IntentCandidate>, input: NormalizedInput): Interpretation {
        // Catch-all grammar only applies when nothing specific is even a plausible reading.
        val specific = all.filter { !it.generic }
        val candidates = if (specific.any { it.score >= Thresholds.CLARIFY }) specific else all
        val top = candidates.firstOrNull()
        if (top == null || top.score < Thresholds.CLARIFY) return Interpretation.Fallback(closest(input))
        if (top.score < Thresholds.EXECUTE) {
            return Interpretation.Clarify(candidates.filter { it.score >= Thresholds.CLARIFY }, ambiguous = false)
        }
        val second = candidates.getOrNull(1)
        if (second != null && second.score >= Thresholds.EXECUTE && top.score - second.score < Thresholds.AMBIGUITY_MARGIN) {
            return Interpretation.Clarify(listOf(top, second), ambiguous = true)
        }
        return Interpretation.Run(top)
    }
}
