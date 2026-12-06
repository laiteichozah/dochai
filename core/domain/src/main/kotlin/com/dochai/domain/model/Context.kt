package com.dochai.domain.model

import kotlinx.serialization.Serializable

/** What the assistant is waiting for. Persisted so process death never loses a pending confirmation. */
@Serializable
sealed interface Pending {
    /** Waiting for the user to pick one of [choices] (or type something matching one). */
    @Serializable
    data class Clarification(val choices: List<Choice>, val intentId: String?) : Pending

    /** Waiting for a missing required slot, e.g. "Which app should I open?". */
    @Serializable
    data class SlotQuestion(val intentId: String, val slot: String) : Pending

    /** Waiting for yes/no before running [intentId] with [slots]. */
    @Serializable
    data class Confirmation(val intentId: String, val slots: Map<String, String>) : Pending
}

/** A remembered fact ("the last app was Camera") with its own age, so it expires independently of other turns. */
@Serializable
data class Remembered(val value: String, val recordedAtMillis: Long, val turnsSince: Int = 0) {
    fun valid(nowMillis: Long): Boolean =
        turnsSince <= ConversationContext.MAX_TURNS && nowMillis - recordedAtMillis <= ConversationContext.MAX_AGE_MILLIS
}

/**
 * Short-term conversational memory (Section 11.5): expires after [MAX_TURNS] turns or [MAX_AGE_MILLIS].
 * Immutable and serializable; the ViewModel owns the single copy.
 */
@Serializable
data class ConversationContext(
    val lastIntentId: String? = null,
    /** Facts from recent turns, each aging on its own: the last app, the last date asked about. */
    val entities: Map<String, Remembered> = emptyMap(),
    val lastReply: AssistantReply? = null,
    /** Epoch millis of the turn that produced the memory above. */
    val recordedAtMillis: Long = 0L,
    /** Turns elapsed since [recordedAtMillis]. */
    val turnsSince: Int = 0,
    val pending: Pending? = null,
    val pendingSinceMillis: Long = 0L,
    val pendingTurnsSince: Int = 0,
) {
    fun entity(key: String): String? = entities[key]?.value

    fun memoryValid(nowMillis: Long): Boolean =
        lastIntentId != null && turnsSince <= MAX_TURNS && nowMillis - recordedAtMillis <= MAX_AGE_MILLIS

    fun pendingValid(nowMillis: Long): Boolean =
        pending != null && pendingTurnsSince <= MAX_TURNS && nowMillis - pendingSinceMillis <= MAX_AGE_MILLIS

    /** Age every memory by one turn, dropping what has expired. Called once at the start of each turn. */
    fun ageOneTurn(nowMillis: Long): ConversationContext {
        val aged = copy(
            turnsSince = if (lastIntentId != null) turnsSince + 1 else 0,
            pendingTurnsSince = if (pending != null) pendingTurnsSince + 1 else 0,
            entities = entities.mapValues { it.value.copy(turnsSince = it.value.turnsSince + 1) }
                .filterValues { it.valid(nowMillis) },
        )
        return aged.let { if (it.memoryValid(nowMillis)) it else it.forgetIntent() }
            .let { if (it.pending == null || it.pendingValid(nowMillis)) it else it.copy(pending = null) }
    }

    private fun forgetIntent(): ConversationContext = copy(lastIntentId = null, lastReply = null, turnsSince = 0)

    companion object {
        const val MAX_TURNS = 5
        const val MAX_AGE_MILLIS = 10 * 60 * 1000L
    }
}

/** Per-call facts about the device and the user's settings that influence replies and policy. */
data class EngineEnvironment(
    val use24Hour: Boolean = false,
    val dateOrder: DateOrder = DateOrder.DAY_MONTH,
    /** False when History retention is "Don't save" or incognito mode is on. */
    val historySaved: Boolean = true,
)

enum class DateOrder { DAY_MONTH, MONTH_DAY }

/** One thing the user (or the UI) sends to the engine. */
sealed interface EngineInput {
    data class Text(val text: String) : EngineInput
    data class Chosen(val choice: Choice) : EngineInput
    data class Confirmation(val accepted: Boolean) : EngineInput
}

data class EngineTurn(val reply: AssistantReply, val context: ConversationContext)
