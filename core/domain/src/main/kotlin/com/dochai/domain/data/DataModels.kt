package com.dochai.domain.data

import com.dochai.domain.model.ConfirmMode
import com.dochai.domain.model.RiskTier
import kotlinx.serialization.Serializable

/** Language-independent part of the intent registry (dochai/registry/registry.json). */
@Serializable
data class RegistryData(val intents: List<IntentDefinition>)

@Serializable
data class IntentDefinition(
    val id: String,
    val risk: RiskTier,
    val permissions: List<String> = emptyList(),
    val slots: List<SlotSchema> = emptyList(),
    val confirm: ConfirmMode = ConfirmMode.NEVER,
    /** Hidden intents are internal (yes/no, cancel) and never offered as suggestions or catalog entries. */
    val hidden: Boolean = false,
    val phase: Int = 1,
    /**
     * While a yes/no confirmation is pending, this intent counts as that answer ("ok" confirms). Without a pending confirmation the intent
     * runs its own handler ("ok" alone gets a small acknowledgement, not "nothing is waiting for an answer").
     */
    val answersConfirmationAs: String? = null,
)

@Serializable
data class SlotSchema(
    val name: String,
    val type: SlotType,
    val required: Boolean = false,
    /** Response key used to ask for the slot when it is missing. */
    val promptKey: String? = null,
)

@Serializable
enum class SlotType { TEXT, APP, DATE }

/** One locale's grammar, vocabulary and response templates (dochai/locales/<tag>.json). */
@Serializable
data class LocaleData(
    val locale: String,
    val displayName: String,
    val policy: LocalePolicyData = LocalePolicyData(),
    val normalization: NormalizationData = NormalizationData(),
    val lexicon: Lexicon,
    val stopwords: List<String> = emptyList(),
    val intents: Map<String, IntentLocale>,
    val common: Map<String, List<String>> = emptyMap(),
    /**
     * Request-wrapper words shared by every frame ("what", "is", "the", "tell", "me", "please", ...). A frame matches when every word of
     * the utterance is one of its cores or wrappers. Keep this list to grammar words, never content words.
     */
    val frameWrappers: List<String> = emptyList(),
    /** Stops the catch-all lookup grammar ("what is {topic}") from claiming things that are not lookups. */
    val lookupGuard: LookupGuard = LookupGuard(),
)

@Serializable
data class LookupGuard(
    /** A topic containing any of these words is not a lookup ("plus", "percent", unit names). */
    val blockedTokens: List<String> = emptyList(),
    /** A topic starting with one of these words is about the assistant or the user, not the world ("you", "my"). */
    val blockedLeadTokens: List<String> = emptyList(),
)

@Serializable
data class LocalePolicyData(
    val expandContractions: Boolean = false,
    val convertNumberWords: Boolean = false,
    /** Mara and every other language: diacritics are letters, never noise. Must stay false. */
    val stripDiacritics: Boolean = false,
)

@Serializable
data class NormalizationData(
    val contractions: Map<String, String> = emptyMap(),
    val leadingFillers: List<String> = emptyList(),
    val trailingFillers: List<String> = emptyList(),
    val numberWords: Map<String, Int> = emptyMap(),
    val timeWords: TimeWords = TimeWords(),
)

@Serializable
data class TimeWords(
    val halfPast: List<String> = emptyList(),
    val quarterPast: List<String> = emptyList(),
    val quarterTo: List<String> = emptyList(),
    val oclock: List<String> = emptyList(),
    /** Words after which a lone "one" is a number ("in one hour"). */
    val loneOneUnits: List<String> = emptyList(),
    val loneOnePrefixes: List<String> = emptyList(),
)

@Serializable
data class Lexicon(
    val weekdays: List<String>,
    val months: List<String>,
    val am: String = "AM",
    val pm: String = "PM",
    val dateFormat: String = "{weekday}, {day} {month} {year}",
    val dateFormatNoWeekday: String = "{day} {month} {year}",
    /** Spoken/normalized phrase -> day offset from today. Longest phrase wins. */
    val relativeDays: Map<String, Int> = emptyMap(),
    val dateWords: DateWords = DateWords(),
    val labels: DateLabels = DateLabels(),
    val units: Map<String, List<String>> = emptyMap(),
    val dayparts: Map<String, DaypartData> = emptyMap(),
)

@Serializable
data class DateWords(
    val next: List<String> = emptyList(),
    val last: List<String> = emptyList(),
    val `this`: List<String> = emptyList(),
    val on: List<String> = emptyList(),
    val `in`: List<String> = emptyList(),
    val ago: List<String> = emptyList(),
    val day: List<String> = emptyList(),
    val week: List<String> = emptyList(),
    val month: List<String> = emptyList(),
    val articles: List<String> = emptyList(),
    /** Words meaning "one" in "a week ago". */
    val single: List<String> = emptyList(),
    val connectors: List<String> = emptyList(),
)

@Serializable
data class DateLabels(
    val today: String = "Today",
    val tomorrow: String = "Tomorrow",
    val yesterday: String = "Yesterday",
    val dayAfterTomorrow: String = "The day after tomorrow",
    val dayBeforeYesterday: String = "The day before yesterday",
    val next: String = "Next {weekday}",
    val last: String = "Last {weekday}",
    val weekday: String = "{weekday}",
    val inDays: String = "In {n} days",
    val inDaysOne: String = "In 1 day",
    val daysAgo: String = "{n} days ago",
    val daysAgoOne: String = "1 day ago",
    val absolute: String = "{month} {day}",
)

@Serializable
data class DaypartData(val fromHour: Int, val toHour: Int)

@Serializable
data class IntentLocale(
    val title: String? = null,
    val description: String? = null,
    val category: String? = null,
    val aliases: List<String> = emptyList(),
    val patterns: List<PatternData> = emptyList(),
    val examples: List<String> = emptyList(),
    val responses: Map<String, List<String>> = emptyMap(),
    val alternatives: List<String> = emptyList(),
    /** Paraphrase-tolerant matching: see [FrameData]. */
    val frames: List<FrameData> = emptyList(),
)

/**
 * A "frame" recognises everyday paraphrases without listing each one: the utterance matches when it contains at least one core word
 * and every other word is a wrapper (this frame's or the locale's shared [LocaleData.frameWrappers]). "give me the time",
 * "any idea what the time is" and "what time is it at the moment" all reduce to the core "time" plus wrappers.
 * Anything with a content word outside both sets ("what time does the movie start") does not match.
 * Cores of at least five letters also match with one typo, at a small confidence discount.
 */
@Serializable
data class FrameData(
    val cores: List<String>,
    val wrappers: List<String> = emptyList(),
    val confidence: Double = 0.9,
    /** Constant slot values attached when the frame matches (e.g. kind=weather). */
    val attrs: Map<String, String> = emptyMap(),
    /** Longer utterances are rambling, not a plain request. */
    val maxTokens: Int = 9,
)

@Serializable
data class PatternData(
    val pattern: String,
    val confidence: Double = 0.92,
    /** Only applies when the previous turn's intent is one of these (and the memory is still valid). */
    val requiresContext: List<String> = emptyList(),
    /** Constant slot values attached when this pattern matches (e.g. kind=weather). */
    val attrs: Map<String, String> = emptyMap(),
    /**
     * Catch-all grammar ("what is {topic}"): only used when no specific candidate reaches the clarify threshold,
     * so it can never outrank a typo-tolerant match for a real command.
     */
    val generic: Boolean = false,
)
