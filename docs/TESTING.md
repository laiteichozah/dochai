# Testing

| Suite | Where | Runs on | What it covers |
|---|---|---|---|
| Engine and grammar | `core/domain/src/test` | JVM | normalizer (incl. Mara `â`/`ô`, NFC), pattern compiler, similarity, date parser, app matcher, engine dialogs, data-file integrity |
| Utterance corpus | `core/testing/.../corpus/en-phase1.tsv` run by `CorpusAccuracyTest` | JVM | 333 utterances must resolve to the expected intent, or must not execute anything |
| Held-out utterances | `core/testing/.../corpus/en-heldout.tsv` run by `HeldOutAccuracyTest` | JVM | 219 utterances the grammar was NOT tuned on. Reports accuracy per command and flags any below 90% in `core/domain/build/reports/corpus/heldout-accuracy.txt`. **Does not fail on a miss, on purpose**; it fails only if the set is too small or shares an utterance with the tuning corpus. |
| ViewModels | `feature/assistant/src/test` | JVM | conversation flow, saving, incognito, errors, restore after process death, deletion elsewhere |
| Compose UI | `feature/*/src/test/*UiTest.kt` | JVM via Robolectric | empty states, no dead actions, composer enablement, stale choice cards, delete confirmations, permissions wording |
| Room and DataStore | `core/data/src/test` | JVM via Robolectric | CRUD, search escaping, retention purge, settings round-trip, error log rotation |
| Retention, export | `app/src/test`, `feature/settings/src/test` | JVM | purge rules, exported JSON shape and diacritics |
| Build guards | `check` | Gradle | network isolation, manifest permissions, lint |

**Held-out rule.** Never change grammar, aliases, thresholds or locale data to make a held-out row pass. Use the misses to understand
the engine, then write new tuning rows from the pattern of the failure (not the literal row) and add fresh held-out rows. Every new
command adds rows to both files.

```bash
./gradlew check                       # everything above plus lint
./gradlew :core:domain:test           # fastest loop for engine work
```

## Sandbox note
Robolectric's 165 MB native runtime (`nativeruntime-dist-compat`) can be refused by Maven Central (HTTP 429, quota-style limit) behind a shared
proxy. The suites above do not need it (verified: all Compose and Room tests pass without it). Use
`-Pdochai.excludeRobolectricNative=true` to leave it out. Screenshot tests would need native graphics and are therefore not part of Phase 1.

## Not covered by automated tests in Phase 1
Real devices and emulators, TalkBack and Switch Access, 200% font scale and RTL layouts, dynamic color on Android 12+, haptics, the share
sheet, the minified release build at runtime, startup time and memory. These need manual checks; see the milestone report.
