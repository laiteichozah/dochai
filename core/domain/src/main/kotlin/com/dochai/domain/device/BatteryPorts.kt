package com.dochai.domain.device

data class BatteryStatus(
    val levelPercent: Int,
    val charging: Boolean,
    val full: Boolean,
    /** Minutes until full, when Android reports it (API 28+) and the device is charging. */
    val minutesToFull: Int?,
    val powerSaver: Boolean,
)

interface BatteryInfoProvider {
    /** Null when the battery state is unavailable (e.g. no battery, broadcast not delivered). */
    suspend fun read(): BatteryStatus?
}
