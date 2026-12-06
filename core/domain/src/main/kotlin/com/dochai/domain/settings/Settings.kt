package com.dochai.domain.settings

import kotlinx.coroutines.flow.Flow

enum class ThemeChoice { SYSTEM, DARK, LIGHT }

/** How long conversations are kept (Section 16). */
enum class HistoryRetention(val days: Int?) {
    FOREVER(null),
    DAYS_90(90),
    DAYS_30(30),
    DAYS_7(7),
    DONT_SAVE(0),
}

data class AppSettings(
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    /** Android 12+ wallpaper colors. Opt-in, off by default. */
    val dynamicColor: Boolean = false,
    val haptics: Boolean = true,
    val retention: HistoryRetention = HistoryRetention.FOREVER,
    /** While on, nothing is written to History regardless of retention. */
    val incognito: Boolean = false,
) {
    /** Whether new conversations are being written to local History. */
    val historySaved: Boolean get() = !incognito && retention != HistoryRetention.DONT_SAVE
}

interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun setTheme(value: ThemeChoice)
    suspend fun setDynamicColor(value: Boolean)
    suspend fun setHaptics(value: Boolean)
    suspend fun setRetention(value: HistoryRetention)
    suspend fun setIncognito(value: Boolean)

    /** Resets every setting to its default (used by "Delete all app data"). */
    suspend fun clear()
}
