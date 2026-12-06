package com.dochai.domain

import com.dochai.domain.engine.Interpretation
import com.dochai.domain.engine.Interpreter
import com.dochai.domain.model.AssistantReply
import com.dochai.domain.model.Choice
import com.dochai.domain.model.ChoicePayload
import com.dochai.domain.model.ClarificationReason
import com.dochai.domain.model.ConversationContext
import com.dochai.domain.model.DateOrder
import com.dochai.domain.model.OutcomeStatus
import com.dochai.domain.model.Pending
import com.dochai.domain.model.Remembered
import com.dochai.domain.model.ResultCard
import com.dochai.domain.model.UiAction
import com.dochai.domain.registry.IntentRegistry
import com.dochai.domain.registry.MatchContext
import com.dochai.domain.text.PatternCompiler
import kotlinx.serialization.json.Json
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DataIntegrityTest {
    private val registry = IntentRegistry.load("en")
    private val interpreter = Interpreter(registry)
    private val ctx = MatchContext(null, LocalDate.of(2026, 12, 6), DateOrder.DAY_MONTH)

    @Test
    fun `every intent in the registry has locale data and every locale intent is registered`() {
        assertEquals(registry.registry.intents.map { it.id }.toSet(), registry.locale.intents.keys)
    }

    @Test
    fun `every pattern compiles`() {
        registry.locale.intents.values.flatMap { it.patterns }.forEach { PatternCompiler.compile(it.pattern) }
    }

    @Test
    fun `every example phrase resolves to its own intent`() {
        registry.intents.filter { it.examples.isNotEmpty() }.forEach { intent ->
            intent.examples.forEach { example ->
                val result = interpreter.interpret(interpreter.normalizer.normalize(example), ctx)
                val run = result as? Interpretation.Run
                assertTrue(run != null && run.candidate.intent.id == intent.id, "Example '$example' of ${intent.id} resolved to $result")
            }
        }
    }

    @Test
    fun `every visible command appears in the catalog with a title and examples`() {
        registry.intents.filter { !it.definition.hidden && it.locale.title != null }.forEach {
            assertTrue(it.examples.isNotEmpty(), "${it.id} has a title but no examples")
            assertTrue(!it.locale.description.isNullOrBlank(), "${it.id} has no description")
        }
    }

    @Test
    fun `no two aliases of different intents are the same phrase`() {
        val seen = HashMap<String, String>()
        registry.intents.forEach { intent ->
            intent.aliasTexts.forEach { alias ->
                val other = seen.put(alias, intent.id)
                assertTrue(other == null || other == intent.id, "Alias '$alias' belongs to both $other and ${intent.id}")
            }
        }
    }

    @Test
    fun `every response template placeholder is a known name`() {
        val known = setOf("time", "date", "weekday", "label", "level", "eta", "app", "place")
        val all = registry.locale.intents.values.flatMap { it.responses.values.flatten() } + registry.locale.common.values.flatten()
        all.forEach { template ->
            Regex("\\{([a-z_]+)}").findAll(template).forEach {
                assertTrue(it.groupValues[1] in known, "Unknown placeholder {${it.groupValues[1]}} in '$template'")
            }
        }
    }

    @Test
    fun `high risk tiers are not reachable in phase 1`() {
        assertTrue(registry.registry.intents.all { it.risk.level <= 1 })
        assertTrue(registry.registry.intents.all { it.permissions.isEmpty() }, "Phase 1 intents must not need permissions")
    }

    @Test
    fun `context and replies survive a serialization round trip`() {
        val json = Json { encodeDefaults = true }
        val choice = Choice("Camera", ChoicePayload.LaunchApp("pkg.camera", "Camera"))
        val reply = AssistantReply(
            "Which one?", card = ResultCard.Clarification("Which one?", listOf(choice), ClarificationReason.AMBIGUOUS),
            status = OutcomeStatus.NEEDS_INPUT, suggestions = listOf(choice), uiAction = UiAction.ClearChat(true),
        )
        val context = ConversationContext(
            lastIntentId = "open_app", entities = mapOf("appId" to Remembered("pkg.camera", 5L)), lastReply = reply,
            recordedAtMillis = 5L, pending = Pending.Confirmation("clear_chat", mapOf("a" to "b")), pendingSinceMillis = 7L,
        )
        val text = json.encodeToString(ConversationContext.serializer(), context)
        assertEquals(context, json.decodeFromString(ConversationContext.serializer(), text))
    }
}
