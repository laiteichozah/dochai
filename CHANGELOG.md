# Changelog

## Unreleased

### Added
- Held-out English utterance set and `HeldOutAccuracyTest` (reports per-command accuracy; never gates the build).
- `RegexPortabilityTest`: scans regex literals for constructs Android's regex engine rejects.

### Fixed
- App crashed at launch on Android: an unescaped `}` in a regex that the JVM accepts but Android rejects.

## 0.1.0 — Phase 1: Offline Foundation (unreleased)

### Added
- Deterministic command engine with normalization, scoring, clarification and short-term context.
- Commands: greeting, help, show commands, time, date, battery, open app, repeat/open again, open settings, clear chat, cancel/yes/no, needs-internet fallback.
- Assistant, History, Commands, Settings, About and Diagnostics screens; light and dark themes; adaptive bottom bar / rail.
- Local History with search, retention, incognito, export and delete-all.
- Build guards: network isolation and manifest permission allowlist.
- 145 automated test executions across 5 modules (see docs/MILESTONE_PHASE1.md for how that number is built).

### Not included
Voice, notifications, alarms, calls and messages, setup downloads, additional languages.
