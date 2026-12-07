package com.dochai.ai

import com.dochai.domain.history.MessageRole
import com.dochai.domain.settings.HistoryRetention
import com.dochai.testing.FakeClockProvider
import com.dochai.testing.InMemoryConversations
import com.dochai.testing.InMemorySettings
import com.dochai.testing.RecordingDiagnostics
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class RetentionEnforcerTest {
    private val clock = FakeClockProvider()
    private val day = TimeUnit.DAYS.toMillis(1)

    private suspend fun InMemoryConversations.add(ageDays: Long) {
        val at = clock.now().toEpochMilli() - ageDays * day
        val id = createConversation(at)
        addMessage(id, MessageRole.USER, "hello", null, at)
    }

    @Test
    fun `conversations older than the period are purged and newer ones stay`() = runTest {
        val history = InMemoryConversations().apply { add(40); add(5) }
        val settings = InMemorySettings().also { it.setRetention(HistoryRetention.DAYS_30) }
        val dispatcher = StandardTestDispatcher(testScheduler)
        RetentionEnforcer(settings, history, clock, RecordingDiagnostics(), dispatcher).start()
        advanceUntilIdle()
        assertEquals(1, history.conversationCount)
    }

    @Test
    fun `forever and dont save delete nothing`() = runTest {
        for (retention in listOf(HistoryRetention.FOREVER, HistoryRetention.DONT_SAVE)) {
            val history = InMemoryConversations().apply { add(400) }
            val settings = InMemorySettings().also { it.setRetention(retention) }
            RetentionEnforcer(settings, history, clock, RecordingDiagnostics(), StandardTestDispatcher(testScheduler)).start()
            advanceUntilIdle()
            assertEquals(1, history.conversationCount, "retention $retention must not purge")
        }
    }

    @Test
    fun `changing the setting later purges at that moment`() = runTest {
        val history = InMemoryConversations().apply { add(10) }
        val settings = InMemorySettings()
        RetentionEnforcer(settings, history, clock, RecordingDiagnostics(), StandardTestDispatcher(testScheduler)).start()
        advanceUntilIdle()
        assertEquals(1, history.conversationCount)
        settings.setRetention(HistoryRetention.DAYS_7)
        advanceUntilIdle()
        assertEquals(0, history.conversationCount)
    }
}
