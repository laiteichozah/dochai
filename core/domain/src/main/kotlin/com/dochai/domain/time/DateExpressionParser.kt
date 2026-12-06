package com.dochai.domain.time

import com.dochai.domain.data.Lexicon
import com.dochai.domain.model.DateOrder
import com.dochai.domain.text.StringSimilarity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

enum class DateKind { RELATIVE, WEEKDAY, ABSOLUTE }

data class ParsedDate(val date: LocalDate, val label: String, val kind: DateKind)

/**
 * Parses a date expression from already-normalized text using only the locale lexicon.
 *
 * Rules (documented in docs/adr and tested):
 *  - "friday", "on friday", "this friday": the first Friday on or after today.
 *  - "next friday": the Friday of next week (weeks start on Monday).
 *  - "last friday": the most recent Friday strictly before today.
 *  - "dec 25", "25 december", "25/12": the next occurrence on or after today; "25/12/2027" is exact.
 *  - Numeric d/m vs m/d follows [DateOrder] unless one number is greater than 12.
 */
class DateExpressionParser(private val lexicon: Lexicon) {
    private val weekdays = lexicon.weekdays.map { it.lowercase() }
    private val months = lexicon.months.map { it.lowercase() }
    private val words = lexicon.dateWords
    private val relative = lexicon.relativeDays.mapKeys { it.key.lowercase() }
    private val labels = lexicon.labels

    fun parse(text: String, today: LocalDate, order: DateOrder = DateOrder.DAY_MONTH): ParsedDate? {
        val tokens = text.split(' ').filter { it.isNotEmpty() }.toMutableList()
        while (tokens.firstOrNull() in words.articles) tokens.removeFirst()
        if (tokens.isEmpty()) return null
        val joined = tokens.joinToString(" ")

        relative.entries.firstOrNull { it.key == joined }?.let { (phrase, offset) ->
            return ParsedDate(today.plusDays(offset.toLong()), relativeLabel(phrase, offset), DateKind.RELATIVE)
        }
        fuzzyRelative(joined)?.let { (phrase, offset) ->
            return ParsedDate(today.plusDays(offset.toLong()), relativeLabel(phrase, offset), DateKind.RELATIVE)
        }
        parseOffset(tokens, today)?.let { return it }
        parseWeekday(tokens, today)?.let { return it }
        parseNumeric(joined, today, order)?.let { return it }
        parseNamedMonth(tokens, today)?.let { return it }
        return null
    }

    private fun relativeLabel(phrase: String, offset: Int): String = when (offset) {
        0 -> labels.today
        1 -> labels.tomorrow
        -1 -> labels.yesterday
        2 -> if ("after" in phrase) labels.dayAfterTomorrow else offsetLabel(offset)
        -2 -> if ("before" in phrase) labels.dayBeforeYesterday else offsetLabel(offset)
        else -> offsetLabel(offset)
    }

    private fun offsetLabel(offset: Int): String = when {
        offset == 1 -> labels.inDaysOne
        offset > 1 -> labels.inDays.replace("{n}", offset.toString())
        offset == -1 -> labels.daysAgoOne
        else -> labels.daysAgo.replace("{n}", (-offset).toString())
    }

    private fun fuzzyRelative(joined: String): Pair<String, Int>? {
        if (joined.length < 5 || joined.contains(' ')) return null
        return relative.entries
            .filter { !it.key.contains(' ') && it.key.length >= 5 }
            .map { it to StringSimilarity.tokenSimilarity(joined, it.key) }
            .filter { it.second > 0.0 }
            .maxByOrNull { it.second }?.first?.toPair()
    }

    /** "in 3 days", "3 days ago", "in 2 weeks", "a week ago". */
    private fun parseOffset(tokens: List<String>, today: LocalDate): ParsedDate? {
        val t = tokens.toMutableList()
        val future = t.firstOrNull() in words.`in`
        if (future) t.removeFirst()
        val past = t.lastOrNull() in words.ago
        if (past) t.removeLast()
        if (!future && !past) return null
        if (t.size != 2) return null
        val n = t[0].toIntOrNull() ?: if (t[0] in words.single) 1 else return null
        val days = when (t[1]) {
            in words.day -> n.toLong()
            in words.week -> n * 7L
            in words.month -> {
                val shifted = if (future) today.plusMonths(n.toLong()) else today.minusMonths(n.toLong())
                val offset = java.time.temporal.ChronoUnit.DAYS.between(today, shifted).toInt()
                return ParsedDate(shifted, offsetLabel(offset), DateKind.RELATIVE)
            }
            else -> return null
        }
        val offset = (if (future) days else -days).toInt()
        return ParsedDate(today.plusDays(offset.toLong()), offsetLabel(offset), DateKind.RELATIVE)
    }

    private fun matchWeekday(token: String): Int? {
        weekdays.indexOf(token).takeIf { it >= 0 }?.let { return it }
        // Common abbreviations: "fri", "tues", "thur".
        if (token.length >= 3) {
            val prefixed = weekdays.withIndex().filter { it.value.startsWith(token) }
            if (prefixed.size == 1) return prefixed.single().index
        }
        if (token.length >= 5) {
            return weekdays.withIndex()
                .map { it.index to StringSimilarity.tokenSimilarity(token, it.value) }
                .filter { it.second > 0.0 }
                .maxByOrNull { it.second }?.first
        }
        return null
    }

    private fun parseWeekday(tokens: List<String>, today: LocalDate): ParsedDate? {
        val t = tokens.toMutableList()
        var mode = Mode.PLAIN
        if (t.firstOrNull() in words.on) t.removeFirst()
        when (t.firstOrNull()) {
            in words.next -> { mode = Mode.NEXT; t.removeFirst() }
            in words.last -> { mode = Mode.LAST; t.removeFirst() }
            in words.`this` -> { mode = Mode.THIS; t.removeFirst() }
        }
        if (t.size != 1) return null
        val index = matchWeekday(t[0]) ?: return null
        val target = DayOfWeek.of(index + 1) // lexicon is Monday-first
        val weekdayName = lexicon.weekdays[index]
        val date = when (mode) {
            Mode.PLAIN, Mode.THIS -> today.plusDays(((target.value - today.dayOfWeek.value + 7) % 7).toLong())
            Mode.NEXT -> today.with(DayOfWeek.MONDAY).plusWeeks(1).plusDays((target.value - 1).toLong())
            Mode.LAST -> {
                val back = (today.dayOfWeek.value - target.value + 7) % 7
                today.minusDays(if (back == 0) 7L else back.toLong())
            }
        }
        val label = when (mode) {
            Mode.NEXT -> labels.next
            Mode.LAST -> labels.last
            else -> labels.weekday
        }.replace("{weekday}", weekdayName)
        return ParsedDate(date, label, DateKind.WEEKDAY)
    }

    private fun parseNumeric(text: String, today: LocalDate, order: DateOrder): ParsedDate? {
        val m = NUMERIC.matchEntire(text) ?: return null
        val a = m.groupValues[1].toInt()
        val b = m.groupValues[2].toInt()
        val year = m.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()?.let { if (it < 100) 2000 + it else it }
        val (day, month) = when {
            a > 12 && b <= 12 -> a to b
            b > 12 && a <= 12 -> b to a
            order == DateOrder.DAY_MONTH -> a to b
            else -> b to a
        }
        return buildAbsolute(day, month, year, today)
    }

    private fun parseNamedMonth(tokens: List<String>, today: LocalDate): ParsedDate? {
        val t = tokens.filter { it !in words.articles && it !in words.connectors && it !in words.on }.toMutableList()
        if (t.size !in 2..3) return null
        val monthIndex = t.indexOfFirst { matchMonth(it) != null }
        if (monthIndex < 0) return null
        val month = matchMonth(t[monthIndex])!! + 1
        val rest = t.filterIndexed { i, _ -> i != monthIndex }
        val numbers = rest.map { ORDINAL.matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() ?: return null }
        val day = numbers[0]
        val year = numbers.getOrNull(1)
        return buildAbsolute(day, month, year, today)
    }

    private fun matchMonth(token: String): Int? {
        months.indexOf(token).takeIf { it >= 0 }?.let { return it }
        if (token == "sept") return months.indexOfFirst { it.startsWith("sep") }.takeIf { it >= 0 }
        if (token.length == 3) return months.indexOfFirst { it.startsWith(token) }.takeIf { it >= 0 }
        if (token.length >= 5) {
            return months.withIndex()
                .map { it.index to StringSimilarity.tokenSimilarity(token, it.value) }
                .filter { it.second > 0.0 }
                .maxByOrNull { it.second }?.first
        }
        return null
    }

    private fun buildAbsolute(day: Int, month: Int, year: Int?, today: LocalDate): ParsedDate? {
        if (month !in 1..12 || day < 1) return null
        fun valid(y: Int) = day <= YearMonth.of(y, month).lengthOfMonth()
        val resolvedYear = when {
            year != null -> year
            else -> listOf(today.year, today.year + 1, today.year + 2, today.year + 3, today.year + 4)
                .firstOrNull { valid(it) && !LocalDate.of(it, month, day).isBefore(today) } ?: return null
        }
        if (!valid(resolvedYear)) return null
        val label = labels.absolute
            .replace("{month}", lexicon.months[month - 1])
            .replace("{day}", day.toString())
        return ParsedDate(LocalDate.of(resolvedYear, month, day), label, DateKind.ABSOLUTE)
    }

    private enum class Mode { PLAIN, THIS, NEXT, LAST }

    private companion object {
        val NUMERIC = Regex("(\\d{1,2})[/.](\\d{1,2})(?:[/.](\\d{2,4}))?")
        val ORDINAL = Regex("(\\d{1,4})(?:st|nd|rd|th)?")
    }
}
