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
Retention is enforced at next launch, not at the exact moment a conversation ages out. Revisit in Phase 3 when background work and its
permissions are introduced for downloads.
