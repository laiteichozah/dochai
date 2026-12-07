package com.dochai.domain.engine

import com.dochai.domain.apps.AppEntry
import com.dochai.domain.apps.AppLauncher
import com.dochai.domain.apps.AppMatcher
import com.dochai.domain.apps.AppResolution
import com.dochai.domain.apps.InstalledAppsIndex
import com.dochai.domain.apps.LaunchResult
import com.dochai.domain.device.BatteryInfoProvider
import com.dochai.domain.model.AssistantReply
import com.dochai.domain.model.Choice
import com.dochai.domain.model.ChoicePayload
import com.dochai.domain.model.ClarificationReason
import com.dochai.domain.model.ConversationContext
import com.dochai.domain.model.DateRelation
import com.dochai.domain.model.EngineEnvironment
import com.dochai.domain.model.ErrorKind
import com.dochai.domain.model.LaunchState
import com.dochai.domain.model.OfflineLimitKind
import com.dochai.domain.model.OutcomeStatus
import com.dochai.domain.model.Pending
import com.dochai.domain.model.ResultCard
import com.dochai.domain.model.UiAction
import com.dochai.domain.registry.IntentRegistry
import com.dochai.domain.time.ClockProvider
import com.dochai.domain.time.DateExpressionParser
import com.dochai.domain.time.Formatter
import java.time.LocalDate

/** Everything a handler may need for one execution. */
class IntentCall(
    val intentId: String,
    val slots: Map<String, String>,
    val env: EngineEnvironment,
    /** Context with expired memory already dropped. */
    val context: ConversationContext,
    val confirmed: Boolean,
)

class HandlerResult(
    val reply: AssistantReply,
    /** Facts remembered for follow-ups ("open it again", "and tomorrow"). */
    val entities: Map<String, String> = emptyMap(),
    val pending: Pending? = null,
    /** False for replies that must not overwrite the memory (repeat, cancel, nothing-to-do). */
    val remember: Boolean = true,
    /** True when the pending state that triggered this call has been resolved or cancelled. */
    val clearPending: Boolean = true,
)

fun interface IntentHandler {
    suspend fun handle(call: IntentCall): HandlerResult
}

/** Shared helpers for building replies from the locale's templates. */
class ReplyFactory(val registry: IntentRegistry, val composer: ResponseComposer) {

    fun text(intentId: String?, key: String, args: Map<String, String> = emptyMap()): Pair<String, String> {
        val visual = composer.render(intentId, key, args)
        return visual to composer.renderSpoken(intentId, key, args, visual)
    }

    fun reply(
        intentId: String?,
        key: String,
        args: Map<String, String> = emptyMap(),
        status: OutcomeStatus = OutcomeStatus.ANSWERED,
        card: ResultCard? = null,
        suggestions: List<Choice> = emptyList(),
        uiAction: UiAction? = null,
    ): AssistantReply {
        val (visual, spoken) = text(intentId, key, args)
        return AssistantReply(visual, spoken, card, status, suggestions, uiAction)
    }

    /** Example phrases of the given intents, as tappable choices. */
    fun exampleChoices(intentIds: List<String>, perIntent: Int = 1): List<Choice> =
        intentIds.mapNotNull { registry.get(it) }.flatMap { intent ->
            intent.examples.take(perIntent).map { Choice(it, ChoicePayload.RunCommand(it)) }
        }
}

/** Builds the handler table for the Phase 1 command set. */
class Phase1Handlers(
    private val factory: ReplyFactory,
    private val clock: ClockProvider,
    private val apps: InstalledAppsIndex,
    private val launcher: AppLauncher,
    private val battery: BatteryInfoProvider,
) {
    private val registry = factory.registry
    private val lexicon = registry.locale.lexicon
    private val formatter = Formatter(lexicon)
    private val dateParser = DateExpressionParser(lexicon)
    private val appMatcher = AppMatcher(registry.normalizer)

    fun table(): Map<String, IntentHandler> = mapOf(
        "greeting" to IntentHandler { greeting(it) },
        "how_are_you" to simple("how_are_you"),
        "thanks" to simple("thanks"),
        "help" to IntentHandler { help() },
        "show_commands" to IntentHandler {
            HandlerResult(factory.reply(it.intentId, "reply", uiAction = UiAction.OpenCommands, status = OutcomeStatus.HANDED_OFF))
        },
        "time" to IntentHandler { time(it) },
        "date" to IntentHandler { date(it) },
        "battery" to IntentHandler { battery(it) },
        "open_app" to IntentHandler { openApp(it) },
        "open_again" to IntentHandler { openAgain(it) },
        "open_own_settings" to IntentHandler {
            HandlerResult(factory.reply(it.intentId, "reply", uiAction = UiAction.OpenSettings, status = OutcomeStatus.LAUNCHED))
        },
        "clear_chat" to IntentHandler { clearChat(it) },
        "repeat_last" to IntentHandler { repeatLast(it) },
        "cancel" to IntentHandler { cancel(it) },
        "affirm" to IntentHandler { nothingPending(it) },
        "deny" to IntentHandler { nothingPending(it) },
        "acknowledge" to simple("acknowledge"),
        "needs_internet" to IntentHandler { needsInternet(it) },
    )

    private fun simple(intentId: String) = IntentHandler { HandlerResult(factory.reply(intentId, "reply")) }

    private fun greeting(call: IntentCall): HandlerResult {
        val hour = clock.nowLocal().hour
        val part = lexicon.dayparts.entries.firstOrNull { (_, r) ->
            if (r.fromHour <= r.toHour) hour >= r.fromHour && hour < r.toHour else hour >= r.fromHour || hour < r.toHour
        }?.key
        val key = if (part != null && factory.composer.has("greeting", "reply_$part")) "reply_$part" else "reply"
        return HandlerResult(factory.reply("greeting", key))
    }

    private fun help(): HandlerResult {
        val examples = factory.exampleChoices(listOf("time", "date", "battery", "open_app", "needs_internet"))
            .filterNot { it.label.isBlank() }
        val reply = factory.reply("help", "reply", suggestions = examples)
        return HandlerResult(
            reply.copy(card = ResultCard.Help(factory.text("help", "intro").first, examples)),
        )
    }

    private fun time(call: IntentCall): HandlerResult {
        val now = clock.nowLocal().toLocalTime()
        val display = formatter.time(now, call.env.use24Hour)
        val reply = factory.reply("time", "reply", mapOf("time" to display), card = ResultCard.Time(display, now.hour, now.minute))
        return HandlerResult(reply, mapOf("time" to display))
    }

    private fun date(call: IntentCall): HandlerResult {
        val today = clock.nowLocal().toLocalDate()
        val whenText = call.slots["when"]
        val parsed = if (whenText == null) null else dateParser.parse(whenText, today, call.env.dateOrder)
        val date: LocalDate = parsed?.date ?: today
        val label = parsed?.label ?: lexicon.labels.today
        val relation = when {
            date == today -> DateRelation.TODAY
            date.isAfter(today) -> DateRelation.FUTURE
            else -> DateRelation.PAST
        }
        val weekday = formatter.weekday(date)
        val plain = formatter.date(date, withWeekday = false)
        val key = when {
            relation == DateRelation.TODAY -> "today"
            parsed?.kind == com.dochai.domain.time.DateKind.WEEKDAY ->
                if (relation == DateRelation.FUTURE) "future_weekday" else "past_weekday"
            relation == DateRelation.FUTURE -> "future"
            else -> "past"
        }
        val args = mapOf("label" to label, "weekday" to weekday, "date" to plain)
        // The card shows the weekday on its own line, so its date line uses the locale's no-weekday format (no "Tuesday ... Tuesday").
        val card = ResultCard.Date(label, weekday, formatter.date(date, false), date.toString(), relation)
        return HandlerResult(factory.reply("date", key, args, card = card), mapOf("date" to date.toString()))
    }

    private suspend fun battery(call: IntentCall): HandlerResult {
        val s = battery.read()
            ?: return HandlerResult(
                factory.reply(
                    "battery", "unavailable", status = OutcomeStatus.FAILED,
                    card = ResultCard.Error(ErrorKind.BATTERY_UNAVAILABLE, factory.text("battery", "unavailable").first),
                ),
                remember = false,
            )
        val key = when {
            s.full -> "full"
            s.charging && s.minutesToFull != null -> "charging_eta"
            s.charging -> "charging"
            else -> "level"
        }
        val args = mapOf(
            "level" to s.levelPercent.toString(),
            "eta" to (s.minutesToFull?.let { formatter.duration(it) } ?: ""),
        )
        val base = factory.text("battery", key, args)
        val text = if (s.powerSaver) base.first + " " + factory.text("battery", "saver_suffix").first else base.first
        val card = ResultCard.Battery(s.levelPercent, s.charging, s.full, s.minutesToFull, s.powerSaver, text)
        return HandlerResult(AssistantReply(text, base.second, card, OutcomeStatus.ANSWERED), mapOf("level" to s.levelPercent.toString()))
    }

    // ---- open app ----

    private suspend fun openApp(call: IntentCall): HandlerResult {
        val appId = call.slots["appId"]
        val installed = apps.apps()
        if (appId != null) {
            val entry = installed.firstOrNull { it.id == appId }
                ?: return notInstalled(call.slots["appLabel"] ?: appId)
            return launch(entry)
        }
        val query = call.slots["app"]?.trim().orEmpty()
        if (installed.isEmpty()) {
            return HandlerResult(
                factory.reply("open_app", "no_apps", status = OutcomeStatus.FAILED,
                    card = ResultCard.Error(ErrorKind.NO_APPS, factory.text("open_app", "no_apps").first)),
                remember = false,
            )
        }
        return when (val r = appMatcher.resolve(query, installed)) {
            is AppResolution.Single -> launch(r.app)
            is AppResolution.Ambiguous -> {
                val choices = r.candidates.map { Choice(it.app.label, ChoicePayload.LaunchApp(it.app.id, it.app.label)) }
                val prompt = factory.text("open_app", "ambiguous", mapOf("app" to query)).first
                HandlerResult(
                    factory.reply(
                        "open_app", "ambiguous", mapOf("app" to query), OutcomeStatus.NEEDS_INPUT,
                        ResultCard.Clarification(prompt, choices, ClarificationReason.AMBIGUOUS), choices,
                    ),
                    pending = Pending.Clarification(choices, "open_app"),
                    remember = false,
                    clearPending = false,
                )
            }
            is AppResolution.NotFound -> {
                val choices = r.suggestions.map { Choice(it.app.label, ChoicePayload.LaunchApp(it.app.id, it.app.label)) }
                val prompt = factory.text("open_app", "not_found", mapOf("app" to query)).first
                val card = if (choices.isEmpty()) {
                    ResultCard.Error(ErrorKind.APP_LAUNCH_FAILED, prompt)
                } else {
                    ResultCard.Clarification(prompt, choices, ClarificationReason.APP_NOT_FOUND)
                }
                HandlerResult(
                    factory.reply("open_app", "not_found", mapOf("app" to query), OutcomeStatus.FAILED, card, choices),
                    pending = if (choices.isEmpty()) null else Pending.Clarification(choices, "open_app"),
                    remember = false,
                    clearPending = choices.isEmpty(),
                )
            }
        }
    }

    private suspend fun launch(app: AppEntry): HandlerResult {
        return when (val result = launcher.launch(app.id)) {
            LaunchResult.Started -> HandlerResult(
                factory.reply(
                    "open_app", "opening", mapOf("app" to app.label), OutcomeStatus.LAUNCHED,
                    ResultCard.AppLaunch(app.id, app.label, LaunchState.LAUNCHED),
                ),
                entities = mapOf("appId" to app.id, "appLabel" to app.label),
            )
            LaunchResult.NotInstalled -> notInstalled(app.label)
            is LaunchResult.Failed -> {
                val text = factory.text("open_app", "failed", mapOf("app" to app.label)).first
                HandlerResult(
                    factory.reply(
                        "open_app", "failed", mapOf("app" to app.label), OutcomeStatus.FAILED,
                        ResultCard.Error(ErrorKind.APP_LAUNCH_FAILED, text),
                    ),
                    remember = false,
                )
            }
        }
    }

    private fun notInstalled(label: String): HandlerResult {
        val text = factory.text("open_app", "gone", mapOf("app" to label)).first
        return HandlerResult(
            factory.reply("open_app", "gone", mapOf("app" to label), OutcomeStatus.FAILED,
                ResultCard.Error(ErrorKind.APP_LAUNCH_FAILED, text)),
            remember = false,
        )
    }

    private suspend fun openAgain(call: IntentCall): HandlerResult {
        val id = call.context.entity("appId")
        val label = call.context.entity("appLabel")
        if (id == null || label == null) {
            return HandlerResult(
                factory.reply("open_again", "which", status = OutcomeStatus.NEEDS_INPUT),
                pending = Pending.SlotQuestion("open_app", "app"),
                remember = false,
                clearPending = false,
            )
        }
        return openApp(IntentCall("open_app", mapOf("appId" to id, "appLabel" to label), call.env, call.context, false))
    }

    // ---- conversation control ----

    private fun clearChat(call: IntentCall): HandlerResult {
        val discard = !call.env.historySaved
        val key = if (discard) "reply_discarded" else "reply"
        return HandlerResult(
            factory.reply("clear_chat", key, status = OutcomeStatus.VERIFIED, uiAction = UiAction.ClearChat(discard)),
            remember = false,
        )
    }

    private fun repeatLast(call: IntentCall): HandlerResult {
        val last = call.context.lastReply
            ?: return HandlerResult(factory.reply("repeat_last", "nothing"), remember = false)
        return HandlerResult(last.copy(uiAction = null), remember = false)
    }

    private fun cancel(call: IntentCall): HandlerResult {
        val hadPending = call.context.pending != null
        val key = if (hadPending) "reply" else "nothing"
        return HandlerResult(factory.reply("cancel", key, status = OutcomeStatus.CANCELLED), remember = false)
    }

    private fun nothingPending(call: IntentCall): HandlerResult =
        HandlerResult(factory.reply(call.intentId, "reply", suggestions = factory.exampleChoices(listOf("time", "date", "battery"))), remember = false)

    // ---- needs internet ----

    private fun needsInternet(call: IntentCall): HandlerResult {
        val kindName = call.slots["kind"] ?: "generic"
        val kind = OfflineLimitKind.entries.firstOrNull { it.name.equals(kindName, ignoreCase = true) } ?: OfflineLimitKind.GENERIC
        val key = if (factory.composer.has("needs_internet", kindName)) kindName else "generic"
        val args = mapOf("place" to call.slots["place"].orEmpty().ifEmpty { "there" })
        val text = factory.text("needs_internet", key, args)
        val alternatives = factory.exampleChoices(registry.get("needs_internet")?.locale?.alternatives.orEmpty())
        val card = ResultCard.OfflineLimit(kind, text.first, alternatives)
        return HandlerResult(
            AssistantReply(text.first, text.second, card, OutcomeStatus.OFFLINE_LIMIT, alternatives),
            remember = false,
        )
    }
}
