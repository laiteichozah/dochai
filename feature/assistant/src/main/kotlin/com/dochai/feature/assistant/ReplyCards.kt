package com.dochai.feature.assistant

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.dochai.designsystem.components.AppLaunchCard
import com.dochai.designsystem.components.BatteryCard
import com.dochai.designsystem.components.ClarificationCard
import com.dochai.designsystem.components.ConfirmationCard
import com.dochai.designsystem.components.DateCard
import com.dochai.designsystem.components.ErrorCard
import com.dochai.designsystem.components.HelpCard
import com.dochai.designsystem.components.OfflineLimitCard
import com.dochai.designsystem.components.TimeCard
import com.dochai.domain.model.Choice
import com.dochai.domain.model.LaunchState
import com.dochai.domain.model.ResultCard

/**
 * Cards that carry their own sentence (a question, a warning, an example list). For these the message is shown
 * once, inside the card, instead of as a bubble plus a card repeating it.
 */
fun ResultCard?.carriesOwnText(): Boolean = when (this) {
    is ResultCard.Clarification, is ResultCard.Confirmation, is ResultCard.Help, is ResultCard.OfflineLimit, is ResultCard.Error -> true
    else -> false
}

/**
 * Result cards that state the whole answer (time, date, battery). The message is shown once, as the card, which keeps the bubble's
 * Copy / Share / Delete and the follow-up chips. App launch is not included: its sentence can carry a failure reason the card lacks.
 */
fun ResultCard?.replacesBubble(): Boolean = this is ResultCard.Time || this is ResultCard.Date || this is ResultCard.Battery

/**
 * Second line for choices that share a label: two installed apps can both be called "Calculator". The package name tells them apart
 * in text. Choices with a unique label get no second line.
 */
fun List<Choice>.disambiguators(): List<String?> {
    val counts = groupingBy { it.label }.eachCount()
    return map { choice ->
        val app = choice.payload as? com.dochai.domain.model.ChoicePayload.LaunchApp
        if (app != null && (counts[choice.label] ?: 0) > 1) app.appId else null
    }
}

/**
 * Renders a typed [ResultCard]. [active] is true only for the newest assistant message: older choice cards are
 * shown but disabled, so a stale "Which one?" can't be answered out of order.
 */
@Composable
fun ReplyCard(
    card: ResultCard,
    active: Boolean,
    onChoice: (Choice) -> Unit,
    onConfirm: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (card) {
        is ResultCard.Time -> TimeCard(stringResource(R.string.card_time), card.display, modifier)
        is ResultCard.Date -> DateCard(card.label, card.weekday, card.display, modifier)
        is ResultCard.Battery -> BatteryCard(stringResource(R.string.card_battery), card.levelPercent, card.statusLine, card.charging, modifier)
        is ResultCard.AppLaunch -> AppLaunchCard(
            label = card.label,
            statusText = stringResource(if (card.state == LaunchState.LAUNCHED) R.string.card_launched else R.string.card_launch_failed),
            failed = card.state == LaunchState.FAILED,
            modifier = modifier,
        )
        is ResultCard.Clarification -> ClarificationCard(
            card.prompt, card.choices.map { it.label }, { onChoice(card.choices[it]) }, modifier, active, card.choices.disambiguators(),
        )
        is ResultCard.Confirmation -> ConfirmationCard(
            summary = card.summary,
            confirmLabel = stringResource(R.string.card_confirm),
            cancelLabel = stringResource(R.string.card_cancel),
            onConfirm = { onConfirm(true) },
            onCancel = { onConfirm(false) },
            modifier = modifier,
            enabled = active,
        )
        is ResultCard.Help -> HelpCard(card.intro, card.examples.map { it.label }, { onChoice(card.examples[it]) }, modifier, active)
        is ResultCard.OfflineLimit -> OfflineLimitCard(card.message, card.alternatives.map { it.label }, { onChoice(card.alternatives[it]) }, modifier, active)
        is ResultCard.Error -> ErrorCard(card.message, modifier)
    }
}
