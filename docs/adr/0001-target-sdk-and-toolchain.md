# ADR-0001: Target SDK and toolchain

**Status:** accepted · **Date:** 2026-12-06

## Context
The project starts new, in December 2026. Google Play requires new apps to target a recent API level, and current AndroidX requires
recent compile APIs.

## Decision
- `targetSdk = 37` (current stable at the time of writing), `minSdk = 26` (Android 8.0: adaptive icons, notification channels,
  `java.time` without desugaring).
- `compileSdk = 37.1`. Compose 1.13 declares in its AAR metadata that it needs API 37.1 or later to compile; this is separate from
  `targetSdk`, which controls runtime behavior and stays at 37.
- AGP 9.5 with **built-in Kotlin** (no `kotlin-android` plugin), Kotlin 2.5, KSP 2.3, Gradle 9.9 wrapper, JDK 21 toolchain, bytecode target 17.
- Versions live in `gradle/libs.versions.toml` and were checked against Google Maven and Maven Central when chosen.
- `allWarningsAsErrors` for Kotlin.

## Consequences
- Developers need the 37.1 platform installed (README lists the command).
- Hilt 2.61 cannot read Kotlin 2.5 metadata on its own; the build forces `kotlin-metadata-jvm` to the compiler version for the annotation
  processor classpath (`alignKotlinMetadata`). Remove that when Hilt supports Kotlin 2.5 natively.
- KSP incremental mode is switched off (`ksp.incremental=false`) because it repeatedly failed with "Number of loaded files in snapshots
  differs" when sources changed. This costs build time and should be revisited on the next KSP release.
