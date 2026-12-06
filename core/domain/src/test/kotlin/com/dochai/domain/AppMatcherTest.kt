package com.dochai.domain

import com.dochai.domain.apps.AppEntry
import com.dochai.domain.apps.AppMatcher
import com.dochai.domain.apps.AppResolution
import com.dochai.domain.registry.IntentRegistry
import com.dochai.testing.FakeAppsIndex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AppMatcherTest {
    private val matcher = AppMatcher(IntentRegistry.load("en").normalizer)
    private val apps = FakeAppsIndex.DEFAULT_APPS

    private fun single(query: String): String =
        assertIs<AppResolution.Single>(matcher.resolve(query, apps), "query '$query'").app.label

    @Test
    fun `exact and case-insensitive names`() {
        assertEquals("Camera", single("camera"))
        assertEquals("Camera", single("CAMERA"))
        assertEquals("Settings", single("settings"))
    }

    @Test
    fun `partial names resolve when only one app fits`() {
        assertEquals("Calculator", single("calc"))
        assertEquals("Google Maps", single("maps"))
        assertEquals("Play Store", single("play"))
    }

    @Test
    fun `spacing and hyphen differences are ignored`() {
        assertEquals("YouTube", single("you tube"))
        assertEquals("Wi-Fi Analyzer", single("wifi analyzer"))
        assertEquals("Wi-Fi Analyzer", single("wi fi analyzer"))
    }

    @Test
    fun `typos resolve to the intended app`() {
        assertEquals("Camera", single("camra"))
        assertEquals("Calculator", single("calculater"))
        assertEquals("WhatsApp", single("whatsap"))
    }

    @Test
    fun `close candidates are never guessed between`() {
        val r = assertIs<AppResolution.Ambiguous>(matcher.resolve("cam", apps))
        assertEquals(setOf("Camera", "CamScanner"), r.candidates.map { it.app.label }.toSet())
    }

    @Test
    fun `an exact name beats longer names that start with it`() {
        val list = listOf(AppEntry("a", "Clock"), AppEntry("b", "Clock Widgets"))
        assertEquals("Clock", assertIs<AppResolution.Single>(matcher.resolve("clock", list)).app.label)
    }

    @Test
    fun `unknown apps are not found and nothing is guessed`() {
        val r = assertIs<AppResolution.NotFound>(matcher.resolve("nonexistentapp", apps))
        assertTrue(r.suggestions.isEmpty())
    }

    @Test
    fun `user aliases resolve like names`() {
        val list = apps + AppEntry("pkg.bank", "Acme Bank", aliases = listOf("the bank app"))
        assertEquals("Acme Bank", assertIs<AppResolution.Single>(matcher.resolve("the bank app", list)).app.label)
    }

    @Test
    fun `empty app list and empty query are not found`() {
        assertIs<AppResolution.NotFound>(matcher.resolve("camera", emptyList()))
        assertIs<AppResolution.NotFound>(matcher.resolve("  ", apps))
    }
}
