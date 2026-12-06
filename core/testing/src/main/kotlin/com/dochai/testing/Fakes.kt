package com.dochai.testing

import com.dochai.domain.apps.AppEntry
import com.dochai.domain.apps.AppLauncher
import com.dochai.domain.apps.InstalledAppsIndex
import com.dochai.domain.apps.LaunchResult
import com.dochai.domain.device.BatteryInfoProvider
import com.dochai.domain.device.BatteryStatus
import com.dochai.domain.engine.DefaultCommandEngine
import com.dochai.domain.engine.VariantPicker
import com.dochai.domain.registry.IntentRegistry
import com.dochai.domain.time.ClockProvider
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** A clock that only moves when the test says so. */
class FakeClockProvider(
    start: ZonedDateTime = ZonedDateTime.of(2026, 12, 6, 19, 42, 0, 0, ZoneId.of("UTC")),
) : ClockProvider {
    private var current: Instant = start.toInstant()
    private var zone: ZoneId = start.zone

    override fun now(): Instant = current
    override fun zone(): ZoneId = zone

    fun advanceMinutes(minutes: Long) { current = current.plusSeconds(minutes * 60) }
    fun set(time: ZonedDateTime) { current = time.toInstant(); zone = time.zone }
}

class FakeBattery(var status: BatteryStatus? = BatteryStatus(82, charging = false, full = false, minutesToFull = null, powerSaver = false)) :
    BatteryInfoProvider {
    override suspend fun read(): BatteryStatus? = status
}

open class FakeAppsIndex(var apps: List<AppEntry> = DEFAULT_APPS) : InstalledAppsIndex {
    override suspend fun apps(): List<AppEntry> = apps

    companion object {
        val DEFAULT_APPS = listOf(
            "Camera", "CamScanner", "Calculator", "Calendar", "Chrome", "Clock", "Contacts", "Dochai AI", "Files",
            "Gallery", "Gmail", "Google Maps", "Messages", "Phone", "Photos", "Play Store", "Settings", "Spotify",
            "WhatsApp", "YouTube", "Wi-Fi Analyzer", "Banking",
        ).map { AppEntry(id = "pkg." + it.lowercase().replace(Regex("[^a-z0-9]"), ""), label = it) }
    }
}

class FakeAppLauncher(var result: LaunchResult = LaunchResult.Started) : AppLauncher {
    val launched = mutableListOf<String>()

    override suspend fun launch(appId: String): LaunchResult {
        launched += appId
        return result
    }
}

/** Everything a test needs to run the real engine against fakes. */
class TestRig(
    val clock: FakeClockProvider = FakeClockProvider(),
    val battery: FakeBattery = FakeBattery(),
    val apps: FakeAppsIndex = FakeAppsIndex(),
    val launcher: FakeAppLauncher = FakeAppLauncher(),
    val registry: IntentRegistry = IntentRegistry.load("en"),
    /** Fixed by default so tests do not depend on phrasing rotation. */
    picker: VariantPicker = VariantPicker { _, _ -> 0 },
) {
    val engine = DefaultCommandEngine(registry, clock, apps, launcher, battery, picker = picker)
}
