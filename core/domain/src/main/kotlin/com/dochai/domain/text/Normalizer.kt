package com.dochai.domain.text

import com.dochai.domain.data.LocaleData
import java.text.Normalizer as JavaNormalizer
import java.util.Locale

data class NormalizedInput(
    val original: String,
    val text: String,
    val tokens: List<String>,
    /** Leading politeness/wake phrases that were removed ("hey dochai", "can you"...). */
    val removedFillers: List<String>,
) {
    val isEmpty: Boolean get() = text.isEmpty()
}

/**
 * Per-locale normalization policy (Section 11.2). Order:
 * NFC -> locale lowercase -> contractions -> punctuation -> number words -> fillers.
 *
 * Diacritics are NEVER stripped: for Mara, a-circumflex is not a, o-circumflex is not o.
 */
class Normalizer(private val data: LocaleData) {
    private val locale: Locale = Locale.forLanguageTag(data.locale)
    private val norm = data.normalization

    // Longest filler first so "can you please" wins over "can you".
    private val leading = norm.leadingFillers.map { it.lowercase(locale) }.sortedByDescending { it.length }
    private val trailing = norm.trailingFillers.map { it.lowercase(locale) }.sortedByDescending { it.length }
    private val contractions = norm.contractions.mapKeys { it.key.lowercase(locale) }
    private val numberWords = norm.numberWords.mapKeys { it.key.lowercase(locale) }

    fun normalize(input: String): NormalizedInput {
        var s = JavaNormalizer.normalize(input, JavaNormalizer.Form.NFC)
        s = s.lowercase(locale)
        s = s.replace('’', '\'').replace('‘', '\'').replace('ʼ', '\'')
        if (data.policy.expandContractions) s = expandContractions(s)
        s = stripPunctuation(s)
        var tokens = s.split(' ').filter { it.isNotEmpty() }
        if (data.policy.convertNumberWords) tokens = convertNumbers(tokens)
        val (stripped, removed) = stripFillers(tokens)
        return NormalizedInput(input, stripped.joinToString(" "), stripped, removed)
    }

    private fun expandContractions(text: String): String {
        if (contractions.isEmpty()) return text
        return text.split(' ').joinToString(" ") { word ->
            val trimmed = word.trim { !it.isLetterOrDigit() && it != '\'' }
            contractions[trimmed]?.let { word.replace(trimmed, it) } ?: word
        }
    }

    /** Keeps letters, combining marks, digits; keeps ':' '.' '/' only between digits; drops apostrophes. */
    private fun stripPunctuation(text: String): String {
        val sb = StringBuilder(text.length)
        for (i in text.indices) {
            val c = text[i]
            when {
                c.isLetterOrDigit() || Character.getType(c) == Character.NON_SPACING_MARK.toInt() ||
                    Character.getType(c) == Character.COMBINING_SPACING_MARK.toInt() -> sb.append(c)
                c == '\'' -> Unit
                (c == ':' || c == '.' || c == '/') &&
                    i > 0 && text[i - 1].isDigit() && i < text.lastIndex && text[i + 1].isDigit() -> sb.append(c)
                else -> sb.append(' ')
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun stripFillers(tokens: List<String>): Pair<List<String>, List<String>> {
        var rest = tokens
        val removed = mutableListOf<String>()
        var changed = true
        while (changed && rest.isNotEmpty()) {
            changed = false
            for (f in leading) {
                val ft = f.split(' ')
                // Never strip a filler that would leave nothing: "hey dochai" alone is a greeting.
                if (rest.size > ft.size && rest.take(ft.size) == ft) {
                    removed += f
                    rest = rest.drop(ft.size)
                    changed = true
                    break
                }
            }
        }
        changed = true
        while (changed && rest.isNotEmpty()) {
            changed = false
            for (f in trailing) {
                val ft = f.split(' ')
                if (rest.size > ft.size && rest.takeLast(ft.size) == ft) {
                    removed += f
                    rest = rest.dropLast(ft.size)
                    changed = true
                    break
                }
            }
        }
        return rest to removed
    }

    // ---- number words ("twenty five" -> 25, "half past seven" -> 7:30) ----

    private fun convertNumbers(tokens: List<String>): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i < tokens.size) {
            val parsed = parseNumber(tokens, i)
            if (parsed == null) {
                out += tokens[i]
                i++
            } else {
                val (value, used) = parsed
                if (used == 1 && tokens[i] == "one" && !loneOneIsNumber(tokens, i)) {
                    out += tokens[i]
                } else {
                    out += value.toString()
                }
                i += used
            }
        }
        return applyTimeWords(out)
    }

    private fun loneOneIsNumber(tokens: List<String>, i: Int): Boolean {
        val tw = norm.timeWords
        val prev = tokens.getOrNull(i - 1)
        val next = tokens.getOrNull(i + 1)
        return (next != null && next in tw.loneOneUnits) || (prev != null && prev in tw.loneOnePrefixes)
    }

    /** Returns (value, tokensUsed) for a run of number words starting at [start], or null. */
    private fun parseNumber(tokens: List<String>, start: Int): Pair<Int, Int>? {
        val first = numberWords[tokens[start]] ?: return null
        var value = first
        var used = 1
        if (first in 20..90 && first % 10 == 0) {
            val unit = tokens.getOrNull(start + 1)?.let { numberWords[it] }
            if (unit != null && unit in 1..9) {
                value += unit
                used++
            }
        }
        val next = tokens.getOrNull(start + used)
        if (next != null && numberWords[next] == 100 && value in 1..9) {
            value *= 100
            used++
            val tail = parseNumber(tokens, start + used)
            if (tail != null && tail.first < 100) {
                value += tail.first
                used += tail.second
            }
        }
        return value to used
    }

    private fun applyTimeWords(tokens: List<String>): List<String> {
        val tw = norm.timeWords
        if (tw.halfPast.isEmpty() && tw.quarterPast.isEmpty() && tw.quarterTo.isEmpty() && tw.oclock.isEmpty()) return tokens
        val out = mutableListOf<String>()
        var i = 0
        fun phraseAt(words: List<String>): Int? = words.map { it.split(' ') }
            .firstOrNull { p -> i + p.size < tokens.size && tokens.subList(i, i + p.size) == p }?.size
        while (i < tokens.size) {
            val halfLen = phraseAt(tw.halfPast)
            val qPast = phraseAt(tw.quarterPast)
            val qTo = phraseAt(tw.quarterTo)
            when {
                halfLen != null && tokens.getOrNull(i + halfLen)?.toIntOrNull() != null -> {
                    out += "${tokens[i + halfLen]}:30"; i += halfLen + 1
                }
                qPast != null && tokens.getOrNull(i + qPast)?.toIntOrNull() != null -> {
                    out += "${tokens[i + qPast]}:15"; i += qPast + 1
                }
                qTo != null && tokens.getOrNull(i + qTo)?.toIntOrNull() != null -> {
                    val h = tokens[i + qTo].toInt()
                    out += "${if (h == 1) 12 else h - 1}:45"; i += qTo + 1
                }
                tokens[i].toIntOrNull() != null && tokens.getOrNull(i + 1) in tw.oclock -> {
                    out += "${tokens[i]}:00"; i += 2
                }
                else -> { out += tokens[i]; i++ }
            }
        }
        return out
    }
}
