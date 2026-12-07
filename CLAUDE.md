# CLAUDE.md — Dochai AI

Dochai AI (package `com.dochai.ai`) is an offline-first, privacy-first Android task assistant. It understands commands with a
deterministic rule engine (no generative AI) and has no internet permission. The long-term goal is a Mara-ready assistant.

**Phase 1 (Offline Foundation) is done and pushed.** Read these first, in order:
1. `docs/MILESTONE_PHASE1.md` — what is implemented, verified, NOT verified, known issues, next steps
2. `ARCHITECTURE.md` — modules, engine pipeline, data files, storage, build guards
3. `README.md` — build and run steps
4. `docs/adr/` — decisions (SDK/toolchain, Hilt, navigation, modules, no generative AI, WorkManager, thresholds)

The master prompt is the spec for all phases. The owner keeps it at `docs/Dochai AI Master Prompt v3.txt` (not committed); if it is
missing, ask for it. It wins over `docs/prompts/expand-commands.md`. **ADR-0009** records the owner's scope decisions and the order of
work (finish Phase 1, then Batches A and B, then a Phase 2 plan that needs approval); do not reopen them.

## Setup
- Branch: `claude/new-session-l5vzfx`. Commit and push to that branch only. Do not open a PR unless the user asks.
- JDK 21, Android SDK platform 37.1, build-tools 37.0.0. Set `sdk.dir` in `local.properties` (never committed) or `ANDROID_HOME`.
- Build debug APK: `./gradlew :app:assembleDebug` · install: `./gradlew :app:installDebug` (app id `com.dochai.ai.debug`)
- Everything before a push: `./gradlew check assembleDebug bundleRelease`
- Fast engine loop: `./gradlew :core:domain:test`
- If Maven Central throttles the 165 MB Robolectric native jar (HTTP 429), add `-Pdochai.excludeRobolectricNative=true`. The tests
  do not need that jar. On a normal machine, try without the flag first.

## First job on a real machine (not yet verified)
Nothing has run on a device or emulator yet. Before adding features:
1. Run the debug app on an emulator and a phone: launch, splash, greeting, starter chips, typing, bottom bar hiding with the keyboard.
2. Walk through History, Commands, Settings (theme, dynamic color, haptics, retention, incognito, export share sheet, delete all data),
   About, Diagnostics. Settings > Permissions must say there is no internet access.
3. Check rotation, tablet/foldable rail (600 dp and wider), 200% font scale, RTL, TalkBack.
4. Build and RUN a minified release (`:app:assembleRelease` with a local test key). Confirm R8 did not break registry JSON loading, Room,
   Hilt or serialization; fix `app/proguard-rules.pro` if it did.
5. Fix what breaks, add a test per fix, and move items from NOT VERIFIED to VERIFIED in the milestone report only after seeing them work.

## Then, in this order
a. Configure detekt and a formatter (a detekt version is in the catalog but not applied); add a dependency license-report task.
b. Revisit three workarounds and remove any no longer needed: `ksp.incremental=false`, the forced `kotlin-metadata-jvm`
   (`alignKotlinMetadata`, ADR-0001), the Robolectric native flag.
c. (DONE, see docs/MILESTONE_PHASE1.md) Write a held-out English utterance set, separate from `core/testing/src/main/resources/corpus/en-phase1.tsv`, and a test that reports
   accuracy on it. The existing corpus was used for tuning, so its 100% is not a real accuracy measure. Do not tune against the held-out set.
d. Only then plan Phase 2.

## Project rules (always apply)
- **Never fabricate results.** If something was not run, say "not verified". Keep the milestone report's VERIFIED / NOT VERIFIED /
  KNOWN ISSUES split honest.
- **No dead UI.** Unfinished features are hidden or labeled "Coming later". The readiness chip reads "Setup incomplete — coming in a
  later update" and is not clickable.
- **No network.** No `INTERNET` permission, and no networking APIs outside the future `:service:setup` module. Two guards in `check`
  enforce this (`checkNetworkIsolation`, `verify<Variant>ManifestPermissions`). Any new permission goes into
  `config/permissions-allowlist.txt` in the same change as its feature, with an in-app explanation shown first.
- **No analytics or telemetry.** Errors are logged locally, with no user content.
- **No generative AI** for understanding or replies (ADR-0005). Behavior comes from grammar, scoring and templates in data files.
- **Language is data.** Aliases, patterns, examples, responses and date vocabulary live in `core/domain/src/main/resources/dochai/locales/<tag>.json`.
  No user-facing text in engine code. All UI text goes in string resources. Prefer few dependencies.
- **Mara.** Mara is its own language. Never strip diacritics (letters like `â` and `ô` carry meaning; text is kept in NFC). Do not claim Mara
  text or speech support that does not exist. Only English data exists today; no Mara data has been written. Mara grammar and vocabulary need
  review by Mara speakers before they ship.
- **Record decisions** as a new ADR in `docs/adr/`.
- **Commits:** end messages with the trailers the session setup requires. Do not put the user's email or personal details in any file,
  commit or external request.
- **Before every push**, run `./gradlew check` and report the real result.

## Code map
```
app/                 Application, MainActivity, navigation, Hilt engine wiring, manifest, backup rules
core/domain/         Pure Kotlin: engine, grammar, ports, data files
core/data/           Room history, DataStore settings, battery/apps/launcher adapters, error log
core/designsystem/   Theme, fonts, tokens, reusable Compose components
core/testing/        Fakes, in-memory repositories, utterance corpus
feature/assistant/   Assistant, History, Commands screens and ViewModels
feature/settings/    Settings, About, Diagnostics
build-logic/         Convention plugins and the two build guards
config/              permissions-allowlist.txt
```
