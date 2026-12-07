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

