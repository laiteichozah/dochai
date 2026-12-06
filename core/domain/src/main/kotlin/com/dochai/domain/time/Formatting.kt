package com.dochai.domain.time

import com.dochai.domain.data.Lexicon
import java.time.LocalDate
import java.time.LocalTime

/**
 * Locale-data-driven formatting. It deliberately does not use java.text/DateTimeFormatter locale data,
 * because device locale data for Mara (mrh) may be missing (Section 17): names and patterns come from the data file.
 */
class Formatter(private val lexicon: Lexicon) {

    fun time(t: LocalTime, use24Hour: Boolean): String =
        if (use24Hour) {
            "%02d:%02d".format(t.hour, t.minute)
        } else {
            val h12 = ((t.hour + 11) % 12) + 1
            "%d:%02d %s".format(h12, t.minute, if (t.hour < 12) lexicon.am else lexicon.pm)
        }

    fun weekday(date: LocalDate): String = lexicon.weekdays[date.dayOfWeek.value - 1]

    fun date(date: LocalDate, withWeekday: Boolean): String =
        (if (withWeekday) lexicon.dateFormat else lexicon.dateFormatNoWeekday)
            .replace("{weekday}", weekday(date))
            .replace("{day}", date.dayOfMonth.toString())
            .replace("{month}", lexicon.months[date.monthValue - 1])
            .replace("{year}", date.year.toString())

    /** "1 hour 5 minutes" / "40 minutes" using the locale's unit words. */
    fun duration(totalMinutes: Int): String {
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        val parts = buildList {
            if (hours > 0) add("$hours ${unit("hour", hours)}")
            if (minutes > 0 || hours == 0) add("$minutes ${unit("minute", minutes)}")
        }
        return parts.joinToString(" ")
    }

    private fun unit(name: String, n: Int): String {
        val forms = lexicon.units[name] ?: return name
        return if (n == 1) forms.first() else forms.getOrElse(1) { forms.first() }
    }
}
