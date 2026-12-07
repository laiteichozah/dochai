# Architecture

## Principles

1. **Offline first.** Phase 1 has no network code and no `INTERNET` permission. Two Gradle guards enforce it.
2. **Deterministic.** Every reply comes from grammar, scoring and templates stored in data files. There is no generative model
   ([ADR-0005](docs/adr/0005-no-generative-ai.md)). The same input and context always give the same decision.
3. **Honest.** The assistant says what it did and only that: "Launched" means Android accepted the launch, not that the app
   finished opening. Unfinished features are hidden or labeled "Coming later".
4. **Language is data.** Aliases, patterns, examples, response templates, number words and date vocabulary live in
   `core/domain/src/main/resources/dochai/locales/<tag>.json`. Kotlin contains no user-facing English. Diacritics are letters
   and are never stripped (needed for Mara). The engine never labels a language it does not have.
5. **Private.** No analytics, no accounts, backups excluded, errors logged locally without user content.

## Modules

```
:app ──► :feature:assistant ──► :core:designsystem
  │  └──► :feature:settings ──► :core:domain
  └────► :core:data ──────────► :core:domain
:core:testing ───────────────► :core:domain          (test-only fakes and corpus)
```

- `:core:domain` is plain Kotlin/JVM and knows nothing about Android. Ports (interfaces) describe what the engine needs from the
  device: `InstalledAppsIndex`, `AppLauncher`, `BatteryInfoProvider`, `ClockProvider`, `ConversationRepository`,
  `SettingsRepository`, `DeviceFormats`, `AppInfoProvider`, `ErrorReporter`/`DiagnosticsLog`.
- `:core:data` implements those ports on Android (Room, DataStore, PackageManager, BatteryManager) and provides them with Hilt.
- `:core:designsystem` takes primitives (strings, numbers, lambdas), never domain types, so it can be reused and previewed alone.
- Feature modules own their screens, ViewModels and string resources. They depend on ports, never on `:core:data`.
- `:app` wires everything: `EngineModule` builds the registry and engine; navigation joins the features.

See [ADR-0004](docs/adr/0004-module-structure.md) and [ADR-0002](docs/adr/0002-dependency-injection-hilt.md).

## The command engine

`CommandEngine.handle(input, context, environment)` is a pure function of its arguments plus the ports. It returns an
`EngineTurn(reply, context)`; the caller keeps the new context.

```
text ─► Normalizer ─► Interpreter ─► decision ─► policy ─► handler ─► AssistantReply (+ typed ResultCard)
         NFC, locale     candidates     run /      confirm?    ports
         lowercase,      scored 0..1    clarify /
         contractions,                  fallback
         number words,
         fillers
```

**Matching** (`IntentMatcher`): exact alias = 1.0; a grammar pattern scores its own confidence (default 0.92); a **frame** (core words plus
allowed wrapper words, see [ADR-0008](docs/adr/0008-paraphrase-frames-and-lookup-guard.md)) scores its confidence (default 0.90) when every
word is a core or a wrapper; a typo-tolerant weighted-Dice similarity against aliases and examples is capped at 0.92 × similarity; generic
catch-all patterns only count when nothing specific reaches 0.60, and only for topics that pass the locale's **lookup guard** (not
arithmetic, units, or questions about the user or assistant); a misspelled leading verb is corrected against the verbs the grammar knows.

**Decision** ([ADR-0007](docs/adr/0007-engine-thresholds.md)): ≥ 0.85 run · 0.60–0.85 "did you mean…?" · < 0.60 "I didn't catch that" with
the three closest examples. If the top two candidates are within 0.04 the engine asks instead of guessing.

**Policy:** each intent has a `RiskTier` and a `ConfirmMode` (`NEVER`, `ALWAYS`, `WHEN_IRREVERSIBLE`). Phase 1 intents are `READ_ONLY` or
`BENIGN`; `clear_chat` is the one that can ask for confirmation (`WHEN_IRREVERSIBLE`, i.e. when nothing is being saved, so clearing the
screen cannot be undone from History). The confirmation path is tested and rendered (`ConfirmationCard`).

**Short-term context** (`ConversationContext`, serializable): last intent, remembered entities (last app, last date), the last reply and
one `Pending` question (clarification, missing slot, confirmation). Each memory expires after 5 turns or 10 minutes. This is what
makes "open Camera" … "open it again" and "what's the date?" … "and tomorrow?" work. The ViewModel stores the context in
`SavedStateHandle`, so a pending question survives process death.

**Handlers** (`Phase1Handlers`) return a `HandlerResult` with an `OutcomeStatus` (`ANSWERED`, `LAUNCHED`, `NEEDS_INPUT`,
`OFFLINE_LIMIT`, …) which drives the wording and the card.

## Data files

- `dochai/registry/registry.json` — language-independent: intent ids, risk, slots, confirm mode, hidden, phase.
- `dochai/locales/en.json` — per intent: title, description, category, aliases, grammar patterns, frames, examples, response variants
  and spoken forms; plus normalization tables, the date/time lexicon, shared frame wrappers and the lookup guard.

The pattern DSL is deliberately tiny: `(a|b)` alternatives, `[optional]`, `{slot}`. `DataIntegrityTest` checks that every intent has
locale data, every pattern compiles, and every example resolves to its own intent.

Adding a language means adding a locale file and listing it in `locales_config.xml`; it does not mean changing the engine.

## Presentation

Unidirectional data flow: a ViewModel exposes `StateFlow<UiState>` and one-shot events through a `Channel`; composables are stateless
and receive state plus lambdas. Navigation uses type-safe routes ([ADR-0003](docs/adr/0003-navigation-type-safe-routes.md)); the shell shows a
bottom bar on phones and a rail from 600 dp wide.

`AssistantViewModel` owns one conversation. It appends the user line immediately, runs the engine, appends the reply, and writes both
to History when saving is on. `draft`, conversation id, engine context and the one-shot "try this command" argument live in
`SavedStateHandle`.

## Storage

- **History** — Room (`dochai.db`), schema exported to `core/data/schemas`. Conversations and messages; a message stores its text and the
  typed reply JSON so cards re-render exactly as they were. Search is a `LIKE` with escaped wildcards.
- **Settings** — Preferences DataStore.
- **Retention** — `RetentionEnforcer` purges on start and whenever the setting changes ([ADR-0006](docs/adr/0006-defer-workmanager.md)).
- **Errors** — a rotating plain-text file of component + exception class + first frame. No user text.
- Nothing is backed up or transferred (`allowBackup=false`, data-extraction rules exclude every domain).

## Build guards

- `checkNetworkIsolation` (every module, part of `check`): fails if networking APIs (`HttpURLConnection`, `Socket`, `okhttp3`, `WebView`, …)
  appear in `src/main`. The only module allowed to hold them is the future `:service:setup`.
- `verify<Variant>ManifestPermissions` (app, part of `check`): fails if the merged manifest holds a permission not listed in
  `config/permissions-allowlist.txt`. Phase 1's list is empty.

## Extension points for later phases

Voice (Phase 4), the setup/download gateway (Phase 3), taught app aliases (Phase 5) and more intents plug in through the registry, the
ports and the locale files. Nothing in Phase 1 is a stub that pretends to work: the readiness chip says "Setup incomplete — coming in
a later update" and does nothing when tapped because there is nothing behind it yet.
