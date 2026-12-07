package com.dochai.domain

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Android's ICU regex engine rejects a bare `}` (and `]`-less oddities) that the JVM accepts, which crashed the app at launch
 * while every JVM test passed. The JVM cannot run ICU, so this scans the engine's regex literals for an unescaped `}` that does
 * not close a `{` quantifier earlier in the same literal.
 */
class RegexPortabilityTest {
    private val literal = Regex("""Regex\("((?:[^"\\]|\\.)*)"\)""")

    @Test
    fun `regex literals escape closing braces for Android`() {
        val root = File("src/main/kotlin")
        assertTrue(root.isDirectory, "Run from the module directory: ${root.absolutePath}")
        val offenders = mutableListOf<String>()
        root.walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            literal.findAll(file.readText()).forEach { m ->
                val pattern = m.groupValues[1].replace("\\\\", "\u0000") // "\\x" in source is the regex escape \x
                if (hasBareClosingBrace(pattern)) offenders += "${file.name}: ${m.groupValues[1]}"
            }
        }
        assertTrue(offenders.isEmpty(), "Unescaped '}' (fails on Android ICU): $offenders")
    }

    private fun hasBareClosingBrace(p: String): Boolean {
        var open = 0
        var i = 0
        while (i < p.length) {
            when (p[i]) {
                '\u0000' -> i += 1 // escape marker followed by the escaped char
                '{' -> open++
                '}' -> if (open > 0) open-- else return true
            }
            i++
        }
        return false
    }
}
