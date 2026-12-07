# Testing

| Suite | Where | Runs on | What it covers |
|---|---|---|---|
| Engine and grammar | `core/domain/src/test` | JVM | normalizer (incl. Mara `â`/`ô`, NFC), pattern compiler, similarity, date parser, app matcher, engine dialogs, data-file integrity |
| Utterance corpus (tuning) | `core/testing/.../corpus/en-phase1.tsv`, `en-seen-heldout1.tsv` and `en-seen-heldout2.tsv` run by `CorpusAccuracyTest` | JVM | 712 utterances must resolve to the expected intent, or must not execute anything. `known:<intent>` rows are documented misses, reported but not failing |
| Held-out utterances | `core/testing/.../corpus/en-heldout.tsv` run by `HeldOutAccuracyTest` | JVM | **Currently absent**: rounds 1 and 2 are now tuning data (`en-seen-heldout1.tsv`, `en-seen-heldout2.tsv`). The test prints a notice and measures nothing until a new set is added. Also reports wrong actions split by side effect and the must-not-act rows that ran. Reports accuracy per command and flags any below 90% in `core/domain/build/reports/corpus/heldout-accuracy.txt`. **Does not fail on a miss, on purpose**; it fails only if the set is too small or shares an utterance with the tuning corpus. |
| ViewModels | `feature/assistant/src/test` | JVM | conversation flow, saving, incognito, errors, restore after process death, deletion elsewhere |
| Compose UI | `feature/*/src/test/*UiTest.kt` | JVM via Robolectric | empty states, no dead actions, composer enablement, stale choice cards, delete confirmations, permissions wording |
| Room and DataStore | `core/data/src/test` | JVM via Robolectric | CRUD, search escaping, retention purge, settings round-trip, error log rotation |
| Retention, export | `app/src/test`, `feature/settings/src/test` | JVM | purge rules, exported JSON shape and diacritics |
| Build guards | `check` | Gradle | network isolation, manifest permissions, lint |

**Held-out rule.** Never change grammar, aliases, thresholds or locale data to make a held-out row pass. Use the misses to understand
the engine, then write new tuning rows from the pattern of the failure (not the literal row) and add fresh held-out rows. Every new
command adds rows to both files. When a set has been measured and the grammar is then changed because of it, move it to the tuning files
(as `en-seen-heldout1.tsv` was) and write a fresh held-out set before the change, kept out of the repo until it is measured.

```bash
./gradlew :core:domain:test                          # engine, grammar, corpora (pure JVM, fastest loop)
./gradlew :core:domain:test --tests '*EngineDialogTest'   # one test class
./gradlew :feature:assistant:testDebugUnitTest       # one Android module's unit and Compose UI tests
./gradlew :core:data:testDebugUnitTest               # Room and DataStore tests
./gradlew check                                      # everything above plus lint and the guards
./gradlew check assembleDebug bundleRelease          # before every push
```

**Timing.** The full `check assembleDebug bundleRelease` takes about **15 minutes** on the development machine (measured between 6 and
15 minutes; 8 min 32 s on 2026-12-07). Run one module's tests while working and the full command before a push. A foreground shell with a
10-minute limit will cut the full run off, so run it in the background. If a build reports "Unresolved reference" for a class that exists,
run `./gradlew :<module>:clean` (MILESTONE known issue 14); if Gradle stops responding after tests, `./gradlew --stop`.

## Sandbox note
Robolectric's 165 MB native runtime (`nativeruntime-dist-compat`) can be refused by Maven Central (HTTP 429, quota-style limit) behind a shared
proxy. The suites above do not need it (verified: all Compose and Room tests pass without it). Use
`-Pdochai.excludeRobolectricNative=true` to leave it out. Screenshot tests would need native graphics and are therefore not part of Phase 1.

## Not covered by automated tests in Phase 1
Real devices and emulators, TalkBack and Switch Access, 200% font scale and RTL layouts, dynamic color on Android 12+, haptics, the share
sheet, the minified release build at runtime, startup time and memory. These need manual checks; see the milestone report.
