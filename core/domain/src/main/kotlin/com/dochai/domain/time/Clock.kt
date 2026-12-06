package com.dochai.domain.time

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** Injected clock so every time-dependent behaviour is testable across zones, DST and month ends. */
interface ClockProvider {
    fun now(): Instant
    fun zone(): ZoneId

    fun nowLocal(): ZonedDateTime = now().atZone(zone())
}

object SystemClockProvider : ClockProvider {
    override fun now(): Instant = Instant.now()
    override fun zone(): ZoneId = ZoneId.systemDefault()
}
