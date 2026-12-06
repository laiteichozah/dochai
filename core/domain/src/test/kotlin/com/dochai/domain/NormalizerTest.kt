package com.dochai.domain

import com.dochai.domain.data.Lexicon
import com.dochai.domain.data.LocaleData
import com.dochai.domain.data.LocalePolicyData
import com.dochai.domain.registry.IntentRegistry
import com.dochai.domain.text.Normalizer
import java.text.Normalizer as JavaNormalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class NormalizerTest {
    private val en = IntentRegistry.load("en").normalizer

    private fun n(s: String) = en.normalize(s).text

    @Test
    fun `lowercases trims and collapses whitespace`() {
        assertEquals("what time is it", n("  What   TIME is it  "))
    }

    @Test
    fun `strips meaningless punctuation but keeps times between digits`() {
        assertEquals("what time is it", n("What time is it?!"))
        assertEquals("alarm at 6:30", n("alarm at 6:30."))
        assertEquals("date 25/12", n("date 25/12"))
    }

    @Test
    fun `expands contractions`() {
        assertEquals("what is the time", n("What's the time"))
        assertEquals("what is the time", n("whats the time"))
        assertEquals("what is the time", n("what’s the time")) // curly apostrophe from a phone keyboard
        assertEquals("do not do that", n("don't do that"))
    }

    @Test
    fun `removes leading politeness and trailing filler`() {
        assertEquals("open camera", n("Hey Dochai, could you please open camera for me"))
        assertEquals("what time is it", n("ok what time is it right now"))
    }

    @Test
    fun `never strips a filler that would leave nothing`() {
        assertEquals("dochai", n("hey dochai"))
        assertEquals("ok", n("ok"))
        assertEquals("please", n("please"))
    }

    @Test
    fun `converts number words to digits`() {
        assertEquals("in 20 minutes", n("in twenty minutes"))
        assertEquals("in 25 minutes", n("in twenty five minutes"))
        assertEquals("in 25 minutes", n("in twenty-five minutes"))
        assertEquals("in 120 minutes", n("in one hundred twenty minutes"))
    }

    @Test
    fun `half past and quarter to become clock times`() {
        assertEquals("at 7:30", n("at half past seven"))
        assertEquals("at 7:15", n("at quarter past seven"))
        assertEquals("at 6:45", n("at quarter to seven"))
        assertEquals("at 12:45", n("at quarter to one"))
        assertEquals("at 7:00", n("at seven o'clock"))
    }

    @Test
    fun `a lone one stays a word unless it is clearly a number`() {
        assertEquals("which one", n("which one"))
        assertEquals("the first one", n("the first one"))
        assertEquals("in 1 hour", n("in one hour"))
        assertEquals("at 1", n("at one"))
    }

    // ---- Mara orthography (Section 11.2 / 17): diacritics are letters, never noise ----

    private val maraData = LocaleData(
        locale = "mrh",
        displayName = "Mara",
        policy = LocalePolicyData(expandContractions = false, convertNumberWords = false, stripDiacritics = false),
        lexicon = Lexicon(weekdays = List(7) { "d$it" }, months = List(12) { "m$it" }),
        intents = emptyMap(),
    )
    private val mrh = Normalizer(maraData)

    @Test
    fun `mara normalization preserves circumflex vowels`() {
        val out = mrh.normalize("Chhâ Chhô ÂÔ").text
        assertEquals("chhâ chhô âô", out)
        assertTrue('â' in out && 'ô' in out)
        assertNotEquals(mrh.normalize("â").text, mrh.normalize("a").text)
        assertNotEquals(mrh.normalize("ô").text, mrh.normalize("o").text)
    }

    @Test
    fun `mara precomposed and decomposed forms normalize to the same text`() {
        val precomposed = "â" // â
        val decomposed = "â" // a + combining circumflex
        assertNotEquals(precomposed, decomposed)
        assertEquals(mrh.normalize(precomposed).text, mrh.normalize(decomposed).text)
        assertEquals(JavaNormalizer.normalize(decomposed, JavaNormalizer.Form.NFC), mrh.normalize(decomposed).text)
    }

    @Test
    fun `mara normalization does not apply english number words or contractions`() {
        assertEquals("twenty", mrh.normalize("twenty").text)
        assertEquals("whats", mrh.normalize("what's").text)
    }

    @Test
    fun `no locale data file enables diacritic stripping`() {
        assertEquals(false, IntentRegistry.load("en").locale.policy.stripDiacritics)
    }
}
