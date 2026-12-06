package com.dochai.domain

import com.dochai.domain.model.DateOrder
import com.dochai.domain.registry.IntentRegistry
import com.dochai.domain.time.DateExpressionParser
import com.dochai.domain.time.Formatter
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DateExpressionParserTest {
    private val lexicon = IntentRegistry.load("en").locale.lexicon
    private val parser = DateExpressionParser(lexicon)
    private val wednesday = LocalDate.of(2026, 12, 9)

    private fun parse(text: String, today: LocalDate = wednesday, order: DateOrder = DateOrder.DAY_MONTH) =
        parser.parse(text, today, order)?.date

    @Test
    fun `relative days`() {
        assertEquals(wednesday, parse("today"))
        assertEquals(wednesday.plusDays(1), parse("tomorrow"))
        assertEquals(wednesday.minusDays(1), parse("yesterday"))
        assertEquals(wednesday.plusDays(2), parse("day after tomorrow"))
        assertEquals(wednesday.plusDays(2), parse("the day after tomorrow"))
        assertEquals(wednesday.minusDays(2), parse("day before yesterday"))
    }

    @Test
    fun `typo in a relative day word is tolerated`() {
        assertEquals(wednesday.plusDays(1), parse("tomorow"))
        assertEquals(wednesday.minusDays(1), parse("yesterdy"))
    }

    @Test
    fun `plain and this weekday means the first one on or after today`() {
        assertEquals(LocalDate.of(2026, 12, 11), parse("friday"))
        assertEquals(LocalDate.of(2026, 12, 11), parse("on friday"))
        assertEquals(LocalDate.of(2026, 12, 11), parse("this friday"))
        assertEquals(wednesday, parse("wednesday")) // today
        assertEquals(LocalDate.of(2026, 12, 14), parse("monday"))
    }

    @Test
    fun `next weekday is that day in next week and last weekday is strictly in the past`() {
        assertEquals(LocalDate.of(2026, 12, 18), parse("next friday"))
        assertEquals(LocalDate.of(2026, 12, 14), parse("next monday"))
        assertEquals(LocalDate.of(2026, 12, 4), parse("last friday"))
        assertEquals(LocalDate.of(2026, 12, 2), parse("last wednesday")) // not today
        // From a Sunday, "next friday" is five days away (next week starts tomorrow).
        assertEquals(LocalDate.of(2026, 12, 11), parse("next friday", LocalDate.of(2026, 12, 6)))
    }

    @Test
    fun `weekday abbreviations and typos`() {
        assertEquals(LocalDate.of(2026, 12, 11), parse("fri"))
        assertEquals(LocalDate.of(2026, 12, 10), parse("thurs"))
        assertEquals(LocalDate.of(2026, 12, 11), parse("firday"))
    }

    @Test
    fun `offsets in days weeks and months`() {
        assertEquals(wednesday.plusDays(3), parse("in 3 days"))
        assertEquals(wednesday.plusDays(1), parse("in 1 day"))
        assertEquals(wednesday.plusWeeks(2), parse("in 2 weeks"))
        assertEquals(wednesday.minusDays(5), parse("5 days ago"))
        assertEquals(wednesday.minusWeeks(1), parse("a week ago"))
        assertEquals(wednesday.plusMonths(1), parse("in 1 month"))
    }

    @Test
    fun `named month dates choose the next occurrence`() {
        assertEquals(LocalDate.of(2026, 12, 25), parse("dec 25"))
        assertEquals(LocalDate.of(2026, 12, 25), parse("december 25th"))
        assertEquals(LocalDate.of(2026, 12, 25), parse("25 december"))
        assertEquals(LocalDate.of(2026, 12, 25), parse("the 25th of december"))
        assertEquals(LocalDate.of(2027, 1, 1), parse("jan 1"))   // Jan 1 2026 has passed, so the next one is 2027
        assertEquals(LocalDate.of(2027, 12, 25), parse("december 25 2027"))
    }

    @Test
    fun `feb 29 finds the next leap year`() {
        assertEquals(LocalDate.of(2028, 2, 29), parse("feb 29"))
        assertNull(parse("feb 30"))
    }

    @Test
    fun `numeric dates follow the user's date order unless unambiguous`() {
        assertEquals(LocalDate.of(2026, 12, 25), parse("25/12"))
        assertEquals(LocalDate.of(2026, 12, 25), parse("12/25", order = DateOrder.MONTH_DAY))
        assertEquals(LocalDate.of(2027, 4, 3), parse("4/3", order = DateOrder.MONTH_DAY))  // April 3
        assertEquals(LocalDate.of(2027, 3, 4), parse("4/3", order = DateOrder.DAY_MONTH))  // 4 March
        assertEquals(LocalDate.of(2027, 3, 4), parse("3/4/2027", order = DateOrder.MONTH_DAY))
    }

    @Test
    fun `month end year end and leap day arithmetic`() {
        val jan31 = LocalDate.of(2027, 1, 31)
        assertEquals(LocalDate.of(2027, 2, 28), parse("in 1 month", jan31))
        assertEquals(LocalDate.of(2027, 2, 1), parse("tomorrow", jan31))
        assertEquals(LocalDate.of(2028, 1, 1), parse("tomorrow", LocalDate.of(2027, 12, 31)))
        assertEquals(LocalDate.of(2028, 2, 29), parse("tomorrow", LocalDate.of(2028, 2, 28)))
        assertEquals(LocalDate.of(2027, 3, 1), parse("tomorrow", LocalDate.of(2027, 2, 28)))
    }

    @Test
    fun `garbage is rejected not guessed`() {
        assertNull(parse("banana"))
        assertNull(parse("of birth of einstein"))
        assertNull(parse(""))
        assertNull(parse("it"))
    }

    @Test
    fun `labels name the request`() {
        assertEquals("Tomorrow", parser.parse("tomorrow", wednesday)?.label)
        assertEquals("Next Friday", parser.parse("next friday", wednesday)?.label)
        assertEquals("Friday", parser.parse("friday", wednesday)?.label)
        assertEquals("In 3 days", parser.parse("in 3 days", wednesday)?.label)
        assertEquals("December 25", parser.parse("dec 25", wednesday)?.label)
        assertNotNull(parser.parse("the day before yesterday", wednesday))
    }

    @Test
    fun `formatting uses the locale data, not device locale data`() {
        val f = Formatter(lexicon)
        assertEquals("7:42 PM", f.time(LocalTime.of(19, 42), use24Hour = false))
        assertEquals("19:42", f.time(LocalTime.of(19, 42), use24Hour = true))
        assertEquals("12:05 AM", f.time(LocalTime.of(0, 5), use24Hour = false))
        assertEquals("12:00 PM", f.time(LocalTime.of(12, 0), use24Hour = false))
        assertEquals("Sunday, 6 December 2026", f.date(LocalDate.of(2026, 12, 6), withWeekday = true))
        assertEquals("1 hour 5 minutes", f.duration(65))
        assertEquals("40 minutes", f.duration(40))
        assertEquals("1 minute", f.duration(1))
        assertEquals("2 hours", f.duration(120))
    }
}
