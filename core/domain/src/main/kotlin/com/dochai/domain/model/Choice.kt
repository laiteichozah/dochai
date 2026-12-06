package com.dochai.domain.model

import kotlinx.serialization.Serializable

/** What happens when the user taps a choice chip. */
@Serializable
sealed interface ChoicePayload {
    /** Run this text as if the user had typed it. */
    @Serializable
    data class RunCommand(val text: String) : ChoicePayload

    /** Open exactly this installed app (resolves an ambiguity without guessing again). */
    @Serializable
    data class LaunchApp(val appId: String, val label: String) : ChoicePayload
}

/** A tappable option in a ClarificationCard, suggestion row, or help card. */
@Serializable
data class Choice(val label: String, val payload: ChoicePayload)
