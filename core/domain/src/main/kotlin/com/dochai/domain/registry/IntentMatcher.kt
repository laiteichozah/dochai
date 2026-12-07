package com.dochai.domain.registry

import com.dochai.domain.data.SlotType
import com.dochai.domain.model.DateOrder
import com.dochai.domain.text.NormalizedInput
import com.dochai.domain.text.StringSimilarity
import com.dochai.domain.time.DateExpressionParser
import java.time.LocalDate

enum class MatchKind { EXACT, PATTERN, FUZZY }

data class IntentCandidate(
    val intent: RegisteredIntent,
    val score: Double,
    val slots: Map<String, String>,
    val kind: MatchKind,
    val generic: Boolean = false,
)

data class MatchContext(
    /** The previous turn's intent, only when the short-term memory is still valid. */
    val lastIntentId: String?,
    val today: LocalDate,
    val dateOrder: DateOrder,
)

/**
 * Scoring (Section 11.3): exact alias 1.0, grammar pattern (its declared confidence, default 0.92),
 * token overlap and typo-tolerant matching (capped at 0.92 x weighted Dice).
 * Thresholds live in [Thresholds] and are tuned with the utterance corpus.
 */
class IntentMatcher(private val registry: IntentRegistry) {
    private val stop = registry.locale.stopwords.toSet()
    private val dateParser = DateExpressionParser(registry.locale.lexicon)

    fun match(input: NormalizedInput, ctx: MatchContext): List<IntentCandidate> {
        if (input.isEmpty) return emptyList()
        val first = candidates(input.text, input.tokens, ctx)
        val best = first.firstOrNull()?.score ?: 0.0
        if (best >= Thresholds.EXECUTE) return first
        // Second chance: correct a mistyped leading command verb ("opn camera") and keep the better result.
        val corrected = correctLeadingVerb(input.tokens) ?: return first
        val second = candidates(corrected.joinToString(" "), corrected, ctx)
        val merged = (first + second).groupBy { it.intent.id }.map { (_, list) -> list.maxBy { it.score } }
        return merged.sortedByDescending { it.score }
    }

    /** Ranks non-hidden intents by closeness, ignoring thresholds. Used for "did you mean" fallbacks. */
    fun closest(input: NormalizedInput, limit: Int = 3): List<RegisteredIntent> {
        val ranked = registry.intents.filter { !it.definition.hidden && it.examples.isNotEmpty() }
            .map { intent ->
                val best = intent.aliases.maxOfOrNull { rawDice(input.tokens, it) } ?: 0.0
                val chars = intent.aliasTexts.maxOfOrNull { StringSimilarity.jaroWinkler(input.text, it) } ?: 0.0
                intent to (best + 0.25 * chars)
            }
        return ranked.sortedByDescending { it.second }.take(limit).map { it.first }
    }

    private fun candidates(text: String, tokens: List<String>, ctx: MatchContext): List<IntentCandidate> {
        val result = registry.intents.mapNotNull { intent -> bestFor(intent, text, tokens, ctx) }
        return result.sortedByDescending { it.score }
    }

    private fun bestFor(intent: RegisteredIntent, text: String, tokens: List<String>, ctx: MatchContext): IntentCandidate? {
        var best: IntentCandidate? = null
        fun offer(c: IntentCandidate) {
            if (best == null || c.score > best!!.score) best = c
        }
        if (text in intent.aliasTexts) offer(IntentCandidate(intent, Thresholds.EXACT, emptyMap(), MatchKind.EXACT))
        for (p in intent.patterns) {
            if (p.requiresContext.isNotEmpty() && ctx.lastIntentId !in p.requiresContext) continue
            val slots = p.compiled.match(text) ?: continue
            if (!slotsValid(intent, slots, ctx)) continue
            if (p.generic && !isLookupTopic(slots)) continue
            offer(IntentCandidate(intent, p.confidence, slots + p.attrs, MatchKind.PATTERN, p.generic))
        }
        for (f in intent.frames) {
            val score = frameScore(f, tokens) ?: continue
            offer(IntentCandidate(intent, score, f.attrs, MatchKind.PATTERN))
        }
        if (!intent.definition.hidden) {
            val dice = intent.aliases.maxOfOrNull { rawDice(tokens, it) } ?: 0.0
            if (dice > 0.0) offer(IntentCandidate(intent, dice * Thresholds.FUZZY_CAP, emptyMap(), MatchKind.FUZZY))
        }
        return best
    }

    /**
     * Frame match (see FrameData): at least one core word, every other word a wrapper. Returns the frame's confidence, lowered a little
     * when a core was matched through a typo, or null when the utterance does not fit the frame.
     */
    private fun frameScore(f: RegisteredFrame, tokens: List<String>): Double? {
        if (tokens.isEmpty() || tokens.size > f.maxTokens) return null
        var coreHit = false
        var typo = false
        for (t in tokens) {
            when {
                t in f.cores -> coreHit = true
                t in f.wrappers -> Unit
                f.cores.any { it.length >= FUZZY_CORE_MIN_LENGTH && StringSimilarity.tokenSimilarity(t, it) >= FUZZY_CORE_MIN_SIMILARITY } -> {
                    coreHit = true
                    typo = true
                }
                else -> return null
            }
        }
        return if (coreHit) f.confidence - (if (typo) FRAME_TYPO_DISCOUNT else 0.0) else null
    }

    /**
     * The catch-all lookup grammar only claims real lookups. A topic that starts with a number or contains an operator or unit word is
     * arithmetic or a conversion, and one that starts with "you" or "my" is about the assistant or the user: neither is a web search.
     */
    private fun isLookupTopic(slots: Map<String, String>): Boolean {
        val guard = registry.locale.lookupGuard
        return slots.values.all { value ->
            val words = value.split(' ').filter { it.isNotEmpty() }
            words.isNotEmpty() && !words.first().first().isDigit() &&
                words.first() !in guardLead && words.none { it in guardBlocked }
        }
    }

    private val guardLead: Set<String> = registry.locale.lookupGuard.blockedLeadTokens.toSet()
    private val guardBlocked: Set<String> = registry.locale.lookupGuard.blockedTokens.toSet()

    /** Typed slots must parse; an invalid date means this pattern does not apply (no half-guessing). */
    private fun slotsValid(intent: RegisteredIntent, slots: Map<String, String>, ctx: MatchContext): Boolean =
        intent.definition.slots.all { schema ->
            val value = slots[schema.name]
            when {
                value == null -> true
                schema.type == SlotType.DATE -> dateParser.parse(value, ctx.today, ctx.dateOrder) != null
                else -> value.isNotBlank()
            }
        }

    private fun rawDice(input: List<String>, alias: List<String>): Double {
        if (input.isEmpty() || alias.isEmpty()) return 0.0
        val used = BooleanArray(input.size)
        var matched = 0.0
        for (a in alias) {
            var bestIdx = -1
            var bestSim = 0.0
            for (i in input.indices) {
                if (used[i]) continue
                val sim = StringSimilarity.tokenSimilarity(input[i], a)
                if (sim > bestSim) { bestSim = sim; bestIdx = i }
            }
            if (bestIdx >= 0) {
                used[bestIdx] = true
                matched += weight(a) * bestSim
            }
        }
        val total = input.sumOf { weight(it) } + alias.sumOf { weight(it) }
        return 2 * matched / total
    }

    private fun weight(token: String): Double = if (token in stop) STOP_WEIGHT else 1.0

    private fun correctLeadingVerb(tokens: List<String>): List<String>? {
        val head = tokens.firstOrNull() ?: return null
        if (head.length < 3 || head in registry.vocabulary) return null
        val fix = registry.commandVerbs
            .map { it to StringSimilarity.tokenSimilarity(head, it) }
            .filter { it.second > 0.0 }
            .maxByOrNull { it.second }?.first ?: return null
        return listOf(fix) + tokens.drop(1)
    }

    private companion object {
        const val STOP_WEIGHT = 0.35
        const val FUZZY_CORE_MIN_LENGTH = 5
        const val FUZZY_CORE_MIN_SIMILARITY = 0.8
        const val FRAME_TYPO_DISCOUNT = 0.03
    }
}

/** Decision thresholds from Section 11.3. Documented and tuned with the corpus (docs/adr). */
object Thresholds {
    const val EXACT = 1.0
    const val FUZZY_CAP = 0.92

    /** At or above: execute (subject to policy). */
    const val EXECUTE = 0.85

    /** Between CLARIFY and EXECUTE: ask with choice chips. Below: fallback with the closest commands. */
    const val CLARIFY = 0.60

    /** If the runner-up (a different intent) is this close, ask instead of guessing. */
    const val AMBIGUITY_MARGIN = 0.04
}
