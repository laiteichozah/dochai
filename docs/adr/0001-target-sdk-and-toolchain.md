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

## Build health: `kotlin.incremental=false` tried and not kept (2026-12-07)
Kotlin incremental compilation sometimes lost classes on this Windows machine (MILESTONE known issue 14). Turning it off was measured
with `assembleDebug --no-build-cache`, one run per scenario, a fresh daemon per mode, on the same machine:

| Scenario | Incremental on (default) | `-Pkotlin.incremental=false` |
|---|---|---|
| Clean build | 283 s | 342 s |
| No-op rebuild | 39 s | 28 s |
| Comment edit in `:core:domain` (two runs) | 54 s, 85 s | 86 s, 141 s |
| Add a public function in `:core:domain` | 55 s, failed\* | 171 s |
| Change that function's body | 47 s | 58 s |
| Delete that function | 47 s | 79 s |
| Comment edit in `:feature:assistant` (two runs) | 40 s, 39 s | 55 s, 52 s |
| Sum of the seven edit builds | 367 s | 642 s (+75%) |

\* `Could not create ZIP .../core/domain/build/libs/domain.jar`: Windows refused to overwrite a jar that another process held open
(the log also warned about several Kotlin daemon sessions). The Kotlin compile had succeeded; this is not the lost-class failure.

The lost-class failure did not occur in either mode in this sample, so there is no evidence the flag removes it, and it costs about
20% on a clean build and 75% on edit builds. **Decision: not kept.** `gradle.properties` is unchanged. The workaround stays: clean the
affected module (`./gradlew :core:domain:clean`), and `./gradlew --stop` if Gradle hangs. Revisit if the failure becomes frequent.

## Master prompt §4 platform facts, re-checked 2026-12-07
Checked against official Android Developers and Play Console Help pages (web search, 2026-12-07). Nothing here changes the decision above.

| Fact in §4 | Result |
|---|---|
| Play requires new apps and updates to target Android 16 (API 36) from 31 August 2026 | **Confirmed** (Play Console Help, "Target API level requirements"). An extension to 1 November 2026 could be requested. Play will require API 37 for new apps and updates by August 2027 (Android Developers Blog). Dochai targets 37. |
| Android 17 app memory limits based on device RAM | **Confirmed, applies to all apps**, not only API 37 targets. Measured as anonymous RSS plus swap; background processes get a tighter budget. Detectable through `ApplicationExitInfo` (`REASON_MEMORY_LIMITER` from API 37.2; on 37.0/37.1 it reports `REASON_OTHER` with a "MemoryLimiter:AnonSwap" description). Matters for speech packs (Phase 4). |
| Android 17 background audio hardening | **Confirmed, with detail §4 lacks.** Audio playback, focus and volume changes need a visible activity or a while-in-use foreground service (not `SHORT_SERVICE`). The while-in-use enforcement is gated by target SDK 37. Alarm audio is exempt when the app holds the exact-alarm permission and uses `USAGE_ALARM`. Relevant to Phase 2 volume and Phase 4 TTS. |
| API 37 targets cannot lock orientation or opt out of resizability on large screens | **Confirmed** for screens of sw600dp and up; `screenOrientation`, `resizeableActivity=false` and aspect-ratio limits are ignored there. Games are exempt. Dochai already uses adaptive layouts. |
| API 37 targets get certificate transparency by default | **Confirmed** (Network security configuration page). Apps can opt out globally or per domain. Matters for pack hosting in Phase 3. |
| 16 KB page sizes for native libraries | **Confirmed for apps targeting Android 15+ with native code.** The current Android Developers page says updates without 16 KB support cannot be released from **1 February 2027**; earlier 2025 blog posts gave 1 November 2025. Kotlin/Java-only apps already comply; Dochai has no native code today. AGP 8.5.1+ and NDK r28+ align by default. |
| Local network permission | **Not in §4.** Android 17 enforces a local network permission for API 37 targets. Dochai makes no network calls in Phase 1 or 2; consider it for Phase 3. |

Sources: developer.android.com/google/play/requirements/target-sdk; support.google.com/googleplay/android-developer/answer/11926878;
developer.android.com/about/versions/17/behavior-changes-17; developer.android.com/about/versions/17/behavior-changes-all;
developer.android.com/about/versions/17/changes/bg-audio; android-developers.googleblog.com/2026/02/prepare-your-app-for-resizability-and.html;
developer.android.com/privacy-and-security/security-config; developer.android.com/guide/practices/page-sizes.

