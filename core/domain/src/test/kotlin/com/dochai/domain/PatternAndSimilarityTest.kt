package com.dochai.domain

import com.dochai.domain.text.PatternCompiler
import com.dochai.domain.text.StringSimilarity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PatternAndSimilarityTest {
    @Test
    fun `literals alternatives and optionals`() {
        val p = PatternCompiler.compile("(open|launch) [the] {app} [app]")
        assertEquals(mapOf("app" to "camera"), p.match("open camera"))
        assertEquals(mapOf("app" to "camera"), p.match("open the camera"))
        assertEquals(mapOf("app" to "camera"), p.match("launch the camera app"))
        assertNull(p.match("close camera"))
        assertNull(p.match("open"))
    }

    @Test
    fun `optional leading atoms do not break spacing`() {
        val p = PatternCompiler.compile("[what is] [the] (weather|forecast) [like]")
        assertEquals(emptyMap(), p.match("weather"))
        assertEquals(emptyMap(), p.match("the weather"))
        assertEquals(emptyMap(), p.match("what is the forecast like"))
        assertNull(p.match("weather forecast"))
    }

    @Test
    fun `multi word alternatives and slots capture several words`() {
        val p = PatternCompiler.compile("(what day is|what date is) {when}")
        assertEquals(mapOf("when" to "next friday"), p.match("what day is next friday"))
    }

    @Test
    fun `patterns are anchored`() {
        val p = PatternCompiler.compile("what time is it")
        assertNull(p.match("what time is it in tokyo"))
        assertNull(p.match("so what time is it"))
    }

    @Test
    fun `damerau levenshtein counts transpositions as one edit`() {
        assertEquals(1, StringSimilarity.damerauLevenshtein("time", "tmie"))
        assertEquals(1, StringSimilarity.damerauLevenshtein("camera", "camra"))
        assertEquals(0, StringSimilarity.damerauLevenshtein("a", "a"))
        assertEquals(3, StringSimilarity.damerauLevenshtein("", "abc"))
    }

    @Test
    fun `token similarity is strict for short words and never folds diacritics`() {
        assertEquals(0.0, StringSimilarity.tokenSimilarity("at", "it"))
        assertTrue(StringSimilarity.tokenSimilarity("batery", "battery") > 0.8)
        assertEquals(0.0, StringSimilarity.tokenSimilarity("dog", "cat"))
        // a-circumflex is a different letter from a: one edit, not equal.
        assertTrue(StringSimilarity.tokenSimilarity("chhâ", "chha") < 1.0)
    }

    @Test
    fun `jaro winkler rewards shared prefixes`() {
        assertTrue(StringSimilarity.jaroWinkler("camera", "camra") > StringSimilarity.jaroWinkler("camera", "mcara"))
        assertEquals(1.0, StringSimilarity.jaroWinkler("x", "x"))
    }
}
