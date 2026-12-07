# Testing

| Suite | Where | Runs on | What it covers |
|---|---|---|---|
| Engine and grammar | `core/domain/src/test` | JVM | normalizer (incl. Mara `â`/`ô`, NFC), pattern compiler, similarity, date parser, app matcher, engine dialogs, data-file integrity |
| Utterance corpus | `core/testing/.../corpus/en-phase1.tsv` run by `CorpusAccuracyTest` | JVM | 333 utterances must resolve to the expected intent, or must not execute anything |
| ViewModels | `feature/assistant/src/test` | JVM | conversation flow, saving, incognito, errors, restore after process death, deletion elsewhere |
| Compose UI | `feature/*/src/test/*UiTest.kt` | JVM via Robolectric | empty states, no dead actions, composer enablement, stale choice cards, delete confirmations, permissions wording |
| Room and DataStore | `core/data/src/test` | JVM via Robolectric | CRUD, search escaping, retention purge, settings round-trip, error log rotation |
| Retention, export | `app/src/test`, `feature/settings/src/test` | JVM | purge rules, exported JSON shape and diacritics |
| Build guards | `check` | Gradle | network isolation, manifest permissions, lint |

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
