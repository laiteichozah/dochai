package com.dochai.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.dochai.data.log.LocalErrorLog
import com.dochai.data.settings.DataStoreSettingsRepository
import com.dochai.domain.settings.AppSettings
import com.dochai.domain.settings.HistoryRetention
import com.dochai.domain.settings.ThemeChoice
import com.dochai.domain.time.SystemClockProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsAndLogTest {
    @get:Rule val folder = TemporaryFolder()

    private fun repo() = DataStoreSettingsRepository(
        PreferenceDataStoreFactory.create { folder.newFolder().resolve("s.preferences_pb") },
    )

    @Test
    fun `defaults are dark-agnostic system theme, no dynamic color, haptics on, keep forever`() = runBlocking {
        val s = repo().settings.first()
        assertEquals(AppSettings(), s)
        assertEquals(ThemeChoice.SYSTEM, s.theme)
        assertFalse(s.dynamicColor)
        assertTrue(s.haptics)
        assertTrue(s.historySaved)
    }

    @Test
    fun `settings persist and clear resets them`() = runBlocking {
        val r = repo()
        r.setTheme(ThemeChoice.LIGHT); r.setDynamicColor(true); r.setHaptics(false)
        r.setRetention(HistoryRetention.DAYS_30); r.setIncognito(true)
        val s = r.settings.first()
        assertEquals(AppSettings(ThemeChoice.LIGHT, true, false, HistoryRetention.DAYS_30, true), s)
        assertFalse(s.historySaved)
        r.clear()
        assertEquals(AppSettings(), r.settings.first())
    }

    @Test
    fun `dont save and incognito both stop history`() {
        assertFalse(AppSettings(retention = HistoryRetention.DONT_SAVE).historySaved)
        assertFalse(AppSettings(incognito = true).historySaved)
    }

    @Test
    fun `error log rotates and never stores messages`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val log = LocalErrorLog(context, SystemClockProvider, Dispatchers.IO, maxEntries = 3)
        log.clear()
        repeat(5) { log.record("engine", IllegalStateException("secret user text $it")) }
        val entries = log.entries()
        assertEquals(3, entries.size)
        assertTrue(entries.none { it.contains("secret") }, "exception messages may contain user content and must not be logged")
        assertTrue(entries.all { it.contains("IllegalStateException") && it.contains("engine") })
        log.clear()
        assertTrue(log.entries().isEmpty())
    }
}
