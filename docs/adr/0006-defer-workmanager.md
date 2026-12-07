# ADR-0006: History retention without WorkManager

**Status:** accepted · **Date:** 2026-12-06

## Decision
Retention is applied by `RetentionEnforcer` when the app process starts and whenever the retention setting changes. WorkManager is not
used in Phase 1.

## Why
WorkManager's default initialization adds permissions (`RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, and foreground-service entries) to the
merged manifest, which conflicts with a Phase 1 allowlist of zero permissions. A purge when the app is opened is also enough: nothing is
read between launches, so an old conversation that lingers on disk until the next open is not visible to anyone.

## Consequences
Retention is enforced at next launch, not at the exact moment a conversation ages out.

## Update (2026-12-07, owner decision, ADR-0009)
The master prompt (§15) lists WorkManager for retention purge and reminder reconciliation, but WorkManager's library manifest brings
`ACCESS_NETWORK_STATE`, which §13.4 forbids before Phase 3. So:
- **Phase 2 does not use WorkManager.** Retention cleanup runs on app start and on resume. Reminders are reconciled on app start and by
  `BOOT_COMPLETED`, `TIME_SET` and `TIMEZONE_CHANGED` receivers (their permission, `RECEIVE_BOOT_COMPLETED`, goes into the allowlist in
  the same change as reminders).
- **WorkManager arrives in Phase 3**, as the downloader fallback below API 34. When it is added, check the merged release manifest and
  confirm that `ACCESS_NETWORK_STATE` first appears in Phase 3, together with the Network Gateway.
