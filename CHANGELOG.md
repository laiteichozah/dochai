# Changelog

## Unreleased

### Added
- Held-out English utterance set and `HeldOutAccuracyTest` (reports per-command accuracy; never gates the build).
- `RegexPortabilityTest`: scans regex literals for constructs Android's regex engine rejects.
- Paraphrase frames and a lookup guard in the matcher (ADR-0008), with all words in `locales/en.json`, plus new patterns for
  own-settings, open-again, help, repeat, clear, commands and needs-internet phrasings. Held-out accuracy (fresh set) 87.9% strict.
- `FrameAndGuardTest`; corpus `known:` marker for documented misses.

### Changed
- "ok", "okay", "alright", "got it" with nothing pending get a short acknowledgement instead of "Nothing is waiting for an answer"; they
  still confirm a pending yes/no question (new hidden `acknowledge` intent, ADR-0008 addendum).
- "start spotify up": a trailing "up"/"on" after the app name is no longer part of the name.
- Round-2 held-out rows moved into the tuning corpus (`en-seen-heldout2.tsv`) after two of their misses were fixed; 16 remaining misses
  are `known:` rows. No held-out set is current until a new one is written.
- A single typo in a core word of a read-only command now runs it instead of asking "did you mean…?".
- Round-1 held-out rows moved into the tuning corpus (`en-seen-heldout1.tsv`); a new round-2 held-out set replaces them.
- Relabelled: "what's the meaning of life" now expects the needs-internet reply (a knowledge topic).

### Fixed
- App-choice chips that share a label ("Calculator", "Calculator") show the package name as a second line.
- Battery, date and time answers were shown twice (bubble plus card); now once, as the card, keeping Copy / Share / Delete and follow-ups.
- The date card no longer repeats the weekday ("Tuesday … Tuesday, 8 December").
- Enter in the composer sends; Shift+Enter inserts a newline.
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
