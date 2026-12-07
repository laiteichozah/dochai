# ADR-0004: Module structure

**Status:** accepted · **Date:** 2026-12-06

## Decision
`:app`, `:core:{domain,data,designsystem,testing}`, `:feature:{assistant,settings}`, plus `build-logic` convention plugins.

- The engine is JVM-only so its tests run in seconds and cannot accidentally depend on Android.
- Features depend on `:core:domain` ports, not on `:core:data`; only `:app` sees both.
- The design system takes primitives only.
- A future `:service:setup` (Phase 3) will be the **only** module allowed to use networking APIs. `checkNetworkIsolation` already
  encodes that exception.
- Convention plugins (`dochai.android.library`, `.application`, `.compose`, `.hilt`, `dochai.kotlin.jvm`, `dochai.guards`) keep module
  build files to a few lines and apply the guards everywhere.

## Alternatives
A single module is faster to start and slower to enforce boundaries. Splitting into many small feature modules would be premature.

## Consequences
Adding a feature module means adding one `build.gradle.kts` with convention plugins and one `include` line.
