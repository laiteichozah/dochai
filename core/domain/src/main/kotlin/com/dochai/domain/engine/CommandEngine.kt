package com.dochai.domain.engine

import com.dochai.domain.apps.AppLauncher
import com.dochai.domain.apps.InstalledAppsIndex
import com.dochai.domain.device.BatteryInfoProvider
import com.dochai.domain.model.AssistantReply
import com.dochai.domain.model.Choice
import com.dochai.domain.model.ChoicePayload
import com.dochai.domain.model.ClarificationReason
import com.dochai.domain.model.ConversationContext
import com.dochai.domain.model.EngineEnvironment
import com.dochai.domain.model.EngineInput
import com.dochai.domain.model.EngineTurn
import com.dochai.domain.model.ErrorKind
import com.dochai.domain.model.OutcomeStatus
import com.dochai.domain.model.Pending
import com.dochai.domain.model.Remembered
import com.dochai.domain.model.ResultCard
import com.dochai.domain.registry.IntentCandidate
import com.dochai.domain.registry.IntentRegistry
import com.dochai.domain.registry.MatchContext
import com.dochai.domain.registry.MatchKind
import com.dochai.domain.registry.Thresholds
import com.dochai.domain.text.NormalizedInput
import com.dochai.domain.text.StringSimilarity
import com.dochai.domain.time.ClockProvider

/** The deterministic command engine. No generative model: grammar, context, clarification, policy. */
interface CommandEngine {
    suspend fun handle(input: EngineInput, context: ConversationContext, env: EngineEnvironment): EngineTurn
}

class DefaultCommandEngine(
    private val registry: IntentRegistry,
    private val clock: ClockProvider,
    apps: InstalledAppsIndex,
    launcher: AppLauncher,
    battery: BatteryInfoProvider,
    private val policy: ConfirmationPolicy = ConfirmationPolicy(),
    picker: VariantPicker = RotatingVariantPicker(),
) : CommandEngine {

    private val composer = ResponseComposer(registry.locale, picker)
    private val factory = ReplyFactory(registry, composer)
    private val handlers = Phase1Handlers(factory, clock, apps, launcher, battery).table()
    private val interpreter = Interpreter(registry)

    init {
        val missing = registry.intents.map { it.id }.filter { it !in handlers }
        check(missing.isEmpty()) { "Intents without a handler: $missing" }
    }

    override suspend fun handle(input: EngineInput, context: ConversationContext, env: EngineEnvironment): EngineTurn {
        val nowMillis = clock.now().toEpochMilli()
        val ctx = context.ageOneTurn(nowMillis)
        val outcome = try {
            when (input) {
                is EngineInput.Text -> handleText(input.text, ctx, env)
                is EngineInput.Chosen -> handleChoice(input.choice, ctx, env)
                is EngineInput.Confirmation -> handleConfirmation(input.accepted, ctx, env)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Outcome(
                HandlerResult(
                    factory.reply(
                        null, "internal_error", status = OutcomeStatus.FAILED,
                        card = ResultCard.Error(ErrorKind.INTERNAL, factory.text(null, "internal_error").first),
                    ),
                    remember = false,
                ),
                intentId = null,
            )
        }
        return outcome.toTurn(ctx, nowMillis)
    }

    private class Outcome(val result: HandlerResult, val intentId: String?)

    private fun Outcome.toTurn(ctx: ConversationContext, now: Long): EngineTurn {
        var next = ctx
        if (result.clearPending) next = next.copy(pending = null, pendingTurnsSince = 0)
        if (result.pending != null) {
            next = next.copy(pending = result.pending, pendingSinceMillis = now, pendingTurnsSince = 0)
        }
        if (result.remember && intentId != null) {
            next = next.copy(
                lastIntentId = intentId,
                entities = next.entities + result.entities.mapValues { Remembered(it.value, now) },
                lastReply = result.reply.copy(uiAction = null),
                recordedAtMillis = now,
                turnsSince = 0,
            )
        }
        return EngineTurn(result.reply, next)
    }

    // ---- text ----

    private suspend fun handleText(text: String, ctx: ConversationContext, env: EngineEnvironment): Outcome {
        val normalized = registry.normalizer.normalize(text)
        if (normalized.isEmpty) return reply(null, "empty", OutcomeStatus.NOT_UNDERSTOOD)

        val now = clock.now().toEpochMilli()
        val memoryValid = ctx.memoryValid(now)
        val mctx = MatchContext(
            lastIntentId = if (memoryValid) ctx.lastIntentId else null,
            today = clock.nowLocal().toLocalDate(),
            dateOrder = env.dateOrder,
        )
        val candidates = interpreter.candidates(normalized, mctx)
        val top = candidates.firstOrNull()
        val strong = top != null && top.score >= Thresholds.EXECUTE
        val pending = if (ctx.pendingValid(now)) ctx.pending else null

        when (pending) {
            is Pending.Confirmation -> {
                val answer = top?.takeIf { strong }?.intent?.let { it.definition.answersConfirmationAs ?: it.id }
                if (answer == "affirm" || answer == "deny" || answer == "cancel") {
                    return confirmationAnswer(answer == "affirm", pending, ctx, env)
                }
                // Anything other than yes/no abandons the confirmation and is handled as a fresh command.
                return decide(candidates, normalized, ctx.copy(pending = null), env)
            }

            is Pending.SlotQuestion -> {
                // Short answers such as "clock" or "date" are app names here, not commands. Only an explicit
                // grammar match (a verb plus object) or "cancel" overrides the question.
                val override = top != null && strong && (top.kind == MatchKind.PATTERN || top.intent.id == "cancel")
                if (override) return decide(candidates, normalized, ctx.copy(pending = null), env)
                return executeIntent(pending.intentId, mapOf(pending.slot to normalized.text), MatchKind.PATTERN, ctx.copy(pending = null), env)
            }

            is Pending.Clarification -> if (!strong) {
                matchChoice(normalized, pending.choices)?.let { return runChoice(it, ctx, env) }
            }

            null -> Unit
        }
        return decide(candidates, normalized, ctx, env)
    }

    private fun matchChoice(input: NormalizedInput, choices: List<Choice>): Choice? {
        val ordinal = ORDINALS[input.text]
        if (ordinal != null) return choices.getOrNull(ordinal)
        val scored = choices.map { c ->
            val label = registry.normalizer.normalize(c.label).text
            c to when {
                label == input.text -> 1.0
                label.startsWith(input.text) && input.text.length >= 3 -> 0.9
                else -> StringSimilarity.tokenSimilarity(input.text, label) * 0.95
            }
        }.sortedByDescending { it.second }
        val best = scored.firstOrNull() ?: return null
        val second = scored.getOrNull(1)
        return if (best.second >= 0.85 && (second == null || best.second - second.second >= 0.07)) best.first else null
    }

    private suspend fun decide(
        candidates: List<IntentCandidate>,
        input: NormalizedInput,
        ctx: ConversationContext,
        env: EngineEnvironment,
    ): Outcome = when (val d = interpreter.decide(candidates, input)) {
        is Interpretation.Run -> executeIntent(d.candidate.intent.id, d.candidate.slots, d.candidate.kind, ctx, env)
        is Interpretation.Clarify -> if (d.ambiguous) ambiguous(d.candidates) else didYouMean(d.candidates)
        is Interpretation.Fallback -> fallbackChoices(
            d.closest.mapNotNull { i -> i.examples.firstOrNull()?.let { Choice(it, ChoicePayload.RunCommand(it)) } },
        )
    }

    // ---- execution ----

    private suspend fun executeIntent(
        intentId: String,
        slots: Map<String, String>,
        kind: MatchKind,
        ctx: ConversationContext,
        env: EngineEnvironment,
        confirmed: Boolean = false,
    ): Outcome {
        val intent = registry.get(intentId) ?: return reply(null, "internal_error", OutcomeStatus.FAILED)
        val missing = intent.definition.slots.firstOrNull { it.required && slots[it.name].isNullOrBlank() && !(it.name == "app" && slots["appId"] != null) }
        if (missing != null) {
            val key = missing.promptKey ?: "missing_slot"
            return Outcome(
                HandlerResult(
                    factory.reply(intentId, key, status = OutcomeStatus.NEEDS_INPUT),
                    pending = Pending.SlotQuestion(intentId, missing.name),
                    remember = false,
                    clearPending = false,
                ),
                intentId,
            )
        }
        if (!confirmed && policy.decide(intent.definition, inferred = kind == MatchKind.FUZZY, env) == PolicyDecision.Confirm) {
            val summary = factory.text(intentId, "confirm").first
            return Outcome(
                HandlerResult(
                    factory.reply(intentId, "confirm", status = OutcomeStatus.NEEDS_INPUT, card = ResultCard.Confirmation(summary)),
                    pending = Pending.Confirmation(intentId, slots),
                    remember = false,
                    clearPending = false,
                ),
                intentId,
            )
        }
        val handler = handlers.getValue(intentId)
        return Outcome(handler.handle(IntentCall(intentId, slots, env, ctx, confirmed)), intentId)
    }

    private suspend fun handleChoice(choice: Choice, ctx: ConversationContext, env: EngineEnvironment): Outcome =
        runChoice(choice, ctx.copy(pending = null), env)

    private suspend fun runChoice(choice: Choice, ctx: ConversationContext, env: EngineEnvironment): Outcome =
        when (val p = choice.payload) {
            is ChoicePayload.RunCommand -> handleText(p.text, ctx.copy(pending = null), env)
            is ChoicePayload.LaunchApp ->
                executeIntent("open_app", mapOf("appId" to p.appId, "appLabel" to p.label), MatchKind.EXACT, ctx.copy(pending = null), env)
        }

    private suspend fun handleConfirmation(accepted: Boolean, ctx: ConversationContext, env: EngineEnvironment): Outcome {
        val now = clock.now().toEpochMilli()
        val pending = (if (ctx.pendingValid(now)) ctx.pending else null) as? Pending.Confirmation
            ?: return reply(null, "nothing_pending", OutcomeStatus.NOT_UNDERSTOOD)
        return confirmationAnswer(accepted, pending, ctx, env)
    }

    private suspend fun confirmationAnswer(
        accepted: Boolean,
        pending: Pending.Confirmation,
        ctx: ConversationContext,
        env: EngineEnvironment,
    ): Outcome {
        if (!accepted) return reply(null, "confirm_declined", OutcomeStatus.CANCELLED)
        return executeIntent(pending.intentId, pending.slots, MatchKind.EXACT, ctx.copy(pending = null), env, confirmed = true)
    }

    // ---- clarification and fallback ----

    private fun didYouMean(candidates: List<IntentCandidate>): Outcome {
        val choices = candidates.filter { it.score >= Thresholds.CLARIFY && !it.intent.definition.hidden }
            .take(3).mapNotNull { c -> c.intent.examples.firstOrNull()?.let { Choice(it, ChoicePayload.RunCommand(it)) } }
        if (choices.isEmpty()) return fallbackChoices(emptyList())
        val prompt = factory.text(null, "did_you_mean").first
        return clarification(prompt, choices, ClarificationReason.DID_YOU_MEAN, "did_you_mean")
    }

    private fun ambiguous(pair: List<IntentCandidate>): Outcome {
        val choices = pair.mapNotNull { c -> c.intent.examples.firstOrNull()?.let { Choice(it, ChoicePayload.RunCommand(it)) } }
        val prompt = factory.text(null, "ambiguous").first
        return clarification(prompt, choices, ClarificationReason.AMBIGUOUS, "ambiguous")
    }

    private fun fallbackChoices(choices: List<Choice>): Outcome {
        val prompt = factory.text(null, "fallback").first
        val reply = AssistantReply(
            prompt, prompt,
            ResultCard.Clarification(prompt, choices, ClarificationReason.NOT_UNDERSTOOD),
            OutcomeStatus.NOT_UNDERSTOOD, choices,
        )
        return Outcome(HandlerResult(reply, remember = false, pending = Pending.Clarification(choices, null), clearPending = false), null)
    }

    private fun clarification(prompt: String, choices: List<Choice>, reason: ClarificationReason, key: String): Outcome {
        val spoken = factory.text(null, key).second
        val reply = AssistantReply(prompt, spoken, ResultCard.Clarification(prompt, choices, reason), OutcomeStatus.NEEDS_INPUT, choices)
        return Outcome(HandlerResult(reply, remember = false, pending = Pending.Clarification(choices, null), clearPending = false), null)
    }

    private fun reply(intentId: String?, key: String, status: OutcomeStatus): Outcome =
        Outcome(HandlerResult(factory.reply(intentId, key, status = status), remember = false), null)

    private companion object {
        val ORDINALS = mapOf(
            "first" to 0, "1" to 0, "the first one" to 0, "first one" to 0,
            "second" to 1, "2" to 1, "the second one" to 1, "second one" to 1,
            "third" to 2, "3" to 2, "the third one" to 2, "third one" to 2,
        )
    }
}
