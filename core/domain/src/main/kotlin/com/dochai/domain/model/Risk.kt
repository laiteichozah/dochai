package com.dochai.domain.model

import kotlinx.serialization.Serializable

/** Risk tiers from the master prompt, Section 11.5. */
@Serializable
enum class RiskTier(val level: Int) {
    /** Read-only: time, date, battery. No confirmation. */
    READ_ONLY(0),

    /** Benign, reversible, explicit: open app, open own settings. No confirmation when unambiguous. */
    BENIGN(1),

    /** Scheduled or persistent: reminders, alarms, deleting data. Confirm when anything was inferred. */
    PERSISTENT(2),

    /** Sensitive: contacts, calls, location. Always permission + per-request confirmation. */
    SENSITIVE(3),
}

/** When an intent must ask the user before executing, regardless of how sure the match is. */
@Serializable
enum class ConfirmMode {
    NEVER,
    ALWAYS,

    /** Only when the effect cannot be recovered (e.g. clearing a chat that is not saved to History). */
    WHEN_IRREVERSIBLE,
}
