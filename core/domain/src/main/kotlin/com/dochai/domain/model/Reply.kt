package com.dochai.domain.model

import kotlinx.serialization.Serializable

/** Truthful outcome category (Section 11.6). The UI and the spoken form depend on it. */
@Serializable
enum class OutcomeStatus {
    /** Answered from information the app itself read or computed (time, date, battery). */
    ANSWERED,

    /** Launched without error; Android does not confirm more than that. */
    LAUNCHED,

    /** Handed to another app/system screen; completion is not verifiable. */
    HANDED_OFF,

    /** A device or app-level action the app verified. */
    VERIFIED,

    /** The assistant needs more input (clarification, missing slot, confirmation). */
    NEEDS_INPUT,

    /** Needs the internet; the assistant says so and offers alternatives. */
    OFFLINE_LIMIT,

    /** The assistant did not understand. */
    NOT_UNDERSTOOD,

    FAILED,
    CANCELLED,
}

@Serializable
enum class ClarificationReason { AMBIGUOUS, DID_YOU_MEAN, NOT_UNDERSTOOD, APP_NOT_FOUND }

@Serializable
enum class ErrorKind { BATTERY_UNAVAILABLE, APP_LAUNCH_FAILED, NO_APPS, INTERNAL }

@Serializable
enum class OfflineLimitKind { WEATHER, NEWS, SEARCH, TRAFFIC, WORLD_TIME, SPORTS, STOCKS, GENERIC }

@Serializable
enum class LaunchState { LAUNCHED, FAILED }

/** Typed result cards rendered by the design system. Text comes from locale data, labels from string resources. */
@Serializable
sealed interface ResultCard {
    @Serializable
    data class Time(val display: String, val hour: Int, val minute: Int) : ResultCard

    @Serializable
    data class Date(
        val label: String,
        val weekday: String,
        val display: String,
        val isoDate: String,
        val relation: DateRelation,
    ) : ResultCard

    @Serializable
    data class Battery(
        val levelPercent: Int,
        val charging: Boolean,
        val full: Boolean,
        val minutesToFull: Int?,
        val powerSaver: Boolean,
        val statusLine: String,
    ) : ResultCard

    @Serializable
    data class AppLaunch(val appId: String, val label: String, val state: LaunchState) : ResultCard

    @Serializable
    data class Clarification(
        val prompt: String,
        val choices: List<Choice>,
        val reason: ClarificationReason,
    ) : ResultCard

    @Serializable
    data class Confirmation(val summary: String) : ResultCard

    @Serializable
    data class Help(val intro: String, val examples: List<Choice>) : ResultCard

    @Serializable
    data class OfflineLimit(
        val kind: OfflineLimitKind,
        val message: String,
        val alternatives: List<Choice>,
    ) : ResultCard

    @Serializable
    data class Error(val kind: ErrorKind, val message: String) : ResultCard
}

@Serializable
enum class DateRelation { PAST, TODAY, FUTURE }

/** Things only the presentation layer can do. The engine requests, the ViewModel performs. */
@Serializable
sealed interface UiAction {
    @Serializable
    data object OpenSettings : UiAction

    @Serializable
    data object OpenCommands : UiAction

    /** Start a fresh conversation. The old one stays in History if it was being saved. */
    @Serializable
    data class ClearChat(val discardCurrent: Boolean) : UiAction
}

/** Everything the assistant says in one turn. */
@Serializable
data class AssistantReply(
    val text: String,
    /** Short form for text-to-speech (Phase 4). Falls back to [text]. */
    val spoken: String = text,
    val card: ResultCard? = null,
    val status: OutcomeStatus = OutcomeStatus.ANSWERED,
    val suggestions: List<Choice> = emptyList(),
    val uiAction: UiAction? = null,
)
