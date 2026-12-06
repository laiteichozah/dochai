package com.dochai.domain.log

/**
 * Records that something failed, without any user content: a component name and the exception only.
 * The Android implementation writes to a local rotating file (Diagnostics); nothing is ever sent anywhere.
 */
interface ErrorReporter {
    suspend fun record(component: String, error: Throwable)
}

/** Read side of the local error log, for the Diagnostics screen. */
interface DiagnosticsLog : ErrorReporter {
    /** Newest first. Each line is "<timestamp> <component> <exception> at <frame>". */
    suspend fun entries(): List<String>

    suspend fun clear()
}
