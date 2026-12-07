package com.dochai.domain.registry

import com.dochai.domain.data.IntentDefinition
import com.dochai.domain.data.IntentLocale
import com.dochai.domain.data.LocaleData
import com.dochai.domain.data.RegistryData
import com.dochai.domain.text.CompiledPattern
import com.dochai.domain.text.Normalizer
import com.dochai.domain.text.PatternCompiler
import kotlinx.serialization.json.Json

/** A pattern compiled once at load time. */
class RegisteredPattern(
    val compiled: CompiledPattern,
    val confidence: Double,
    val requiresContext: Set<String>,
    val attrs: Map<String, String>,
    val generic: Boolean,
)

/** A [com.dochai.domain.data.FrameData] with its words normalized and merged with the locale's shared wrappers. */
class RegisteredFrame(
    val cores: Set<String>,
    val wrappers: Set<String>,
    val confidence: Double,
    val attrs: Map<String, String>,
    val maxTokens: Int,
)

/** One intent with its language-independent definition and the active locale's grammar. */
class RegisteredIntent(
    val definition: IntentDefinition,
    val locale: IntentLocale,
    /** Normalized aliases and example phrases (used for exact and fuzzy matching). */
    val aliases: List<List<String>>,
    val aliasTexts: Set<String>,
    val patterns: List<RegisteredPattern>,
    val examples: List<String>,
    val frames: List<RegisteredFrame> = emptyList(),
) {
    val id: String get() = definition.id
}

/**
 * The intent registry (Section 11.3). Everything language-specific comes from data files:
 * no alias, pattern, example or response template is hardcoded in Kotlin.
 */
class IntentRegistry(val registry: RegistryData, val locale: LocaleData) {
    val normalizer = Normalizer(locale)

    private fun words(list: List<String>): Set<String> =
        list.flatMap { normalizer.normalize(it).text.split(' ') }.filter { it.isNotEmpty() }.toSet()

    private val sharedWrappers: Set<String> = words(locale.frameWrappers)

    val intents: List<RegisteredIntent> = registry.intents.map { def ->
        val loc = locale.intents[def.id]
            ?: error("Locale '${locale.locale}' has no entry for intent '${def.id}'")
        // Only aliases match exactly: an example such as "Open Camera" must go through the pattern so its slot is filled.
        val aliasTexts = loc.aliases.map { normalizer.normalize(it).text }.filter { it.isNotEmpty() }.toSet()
        val fuzzyTexts = (aliasTexts + loc.examples.map { normalizer.normalize(it).text }).filter { it.isNotEmpty() }.toSet()
        RegisteredIntent(
            definition = def,
            locale = loc,
            aliases = fuzzyTexts.map { it.split(' ') },
            aliasTexts = aliasTexts,
            patterns = loc.patterns.map {
                RegisteredPattern(PatternCompiler.compile(it.pattern), it.confidence, it.requiresContext.toSet(), it.attrs, it.generic)
            },
            examples = loc.examples,
            frames = loc.frames.map {
                RegisteredFrame(words(it.cores), sharedWrappers + words(it.wrappers), it.confidence, it.attrs, it.maxTokens)
            },
        )
    }

    private val byId = intents.associateBy { it.id }

    fun get(id: String): RegisteredIntent? = byId[id]

    /** Every literal word used by any alias, pattern or example (for first-word typo correction). */
    val vocabulary: Set<String> by lazy {
        buildSet {
            intents.forEach { i ->
                i.aliases.forEach { addAll(it) }
                i.frames.forEach { addAll(it.cores); addAll(it.wrappers) }
                i.locale.patterns.forEach { p ->
                    p.pattern.split(' ', '(', ')', '[', ']', '|', '{', '}').filter { it.isNotBlank() }.forEach { add(it) }
                }
            }
        }
    }

    /** First words of patterns: the command verbs ("open", "launch", ...). */
    val commandVerbs: Set<String> by lazy {
        buildSet {
            intents.forEach { i ->
                i.locale.patterns.forEach { p ->
                    val head = p.pattern.trim().removePrefix("(").removePrefix("[").takeWhile { it != ' ' && it != ')' && it != ']' }
                    head.split('|').filter { it.isNotBlank() && !it.startsWith("{") }.forEach { add(it) }
                }
            }
        }
    }

    companion object {
        val json = Json { ignoreUnknownKeys = false; isLenient = false }

        fun load(localeTag: String = "en", loader: ClassLoader = IntentRegistry::class.java.classLoader): IntentRegistry {
            fun read(path: String): String =
                loader.getResourceAsStream(path)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("Missing data file: $path")
            val registry = json.decodeFromString(RegistryData.serializer(), read("dochai/registry/registry.json"))
            val locale = json.decodeFromString(LocaleData.serializer(), read("dochai/locales/$localeTag.json"))
            return IntentRegistry(registry, locale)
        }
    }
}
