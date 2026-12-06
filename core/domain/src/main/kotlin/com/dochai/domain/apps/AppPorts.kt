package com.dochai.domain.apps

/** An app the user can launch. [id] is opaque to the domain (a package name on Android). */
data class AppEntry(
    val id: String,
    val label: String,
    /** User-taught alias phrases for this app, already normalized. Empty until Phase 5 adds the alias screen. */
    val aliases: List<String> = emptyList(),
)

/** Index of launchable apps (Section 12: launcher activities via <queries>, never QUERY_ALL_PACKAGES). */
interface InstalledAppsIndex {
    suspend fun apps(): List<AppEntry>
}

sealed interface LaunchResult {
    data object Started : LaunchResult
    data object NotInstalled : LaunchResult
    data class Failed(val reason: String) : LaunchResult
}

interface AppLauncher {
    suspend fun launch(appId: String): LaunchResult
}
