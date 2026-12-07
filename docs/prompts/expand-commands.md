# Prompt: expand Dochai's everyday commands

Paste this into Claude Code (or tell it to follow this file). Read `CLAUDE.md` first; its rules always apply.

---

You are extending Dochai AI with the everyday commands below. Work in small batches, one batch per commit, and stop for review after each batch.

## 0. Before writing any command
1. Read `CLAUDE.md`, `docs/MILESTONE_PHASE1.md`, `ARCHITECTURE.md` and `docs/adr/`.
2. Read the master prompt (`docs/Dochai AI Master Prompt v3.txt`) and `docs/adr/0009-command-scope-and-phase-alignment.md`. **The master prompt wins** over this file. The conflicts found on 2026-12-07 were decided by the owner in ADR-0009 and this file was edited to match; do not reopen them. If you find a new conflict, list it and ask before building that command.
3. If the on-device checks in `CLAUDE.md` ("First job on a real machine") have not been done, tell me, and do not mark anything VERIFIED that you have not seen run.
4. Do item (c) of CLAUDE.md first: write a held-out English utterance set, written separately from the tuning corpus, plus a test that reports accuracy on it. Never tune against it. Every batch below adds rows to the tuning corpus AND to the held-out set.

## 1. Rules for every command
- Deterministic only (ADR-0005): grammar, scoring and templates in data files. All English text is in `locales/en.json`; the registry holds ids, risk, slots, confirm mode and permissions.
- Language is data: number words, unit names, decimal and digit-grouping conventions, joke text, coin/dice words and list-command verbs live in the locale file, never in Kotlin. Mara must be addable later by writing a locale file. Never strip diacritics. Do not write any Mara data or claim Mara support.
- Truthful outcomes. Use `OutcomeStatus` honestly:
  - `ANSWERED` for things Dochai computed or read.
  - `VERIFIED` only if you read the state back (flashlight state, volume level).
  - `HANDED_OFF` when another app or system screen takes over. Never say "done" for those.
  - `OFFLINE_LIMIT` for things that need the internet.
- No new permission without: an entry in `config/permissions-allowlist.txt` in the same commit, an in-app explanation shown BEFORE the system prompt, the feature degrading gracefully when denied, and a note in `docs/PERMISSIONS.md`.
- No networking APIs (guard `checkNetworkIsolation`). Handing a URL to the browser is allowed; fetching it is not.
- Risk and confirmation follow master prompt §11.5, through the existing confirmation path and `ConfirmationCard`:
  - Tier 0 (read-only): no confirmation.
  - Tier 1 (benign, reversible, explicit: open app, flashlight, add to list, open a settings panel): no confirmation when explicit and unambiguous; Undo offered.
  - Tier 2 (scheduled or persistent: reminders, alarms, timers, volume, deleting): confirm **whenever any value was inferred or fuzzy-matched**, showing the exact values. Bulk deletes always confirm, then offer Undo; deleting one item gets Undo and no confirmation.
  - Tier 3 (sensitive: contacts, call and message hand-off, location): explicit permission where one applies, and a ConfirmationCard before **every** request.
- No dead UI: anything not built is hidden or labeled "Coming later".
- All UI strings in string resources. Prefer no new dependencies. Record any real decision as a new ADR.
- Each command ships with: registry entry, locale aliases/patterns/examples/responses, a handler, domain tests, rows in both corpora, a result card or plain reply, and a line in the Commands catalog (it is generated from the registry, so check it renders).
- Extend `SlotType` as needed (for example NUMBER, EXPRESSION, UNIT, PLACE, LIST_NAME, TEXT) rather than parsing inside handlers.
- Run `./gradlew check assembleDebug bundleRelease` before every push and report the real result. Update `docs/MILESTONE_*.md` honestly (VERIFIED / NOT VERIFIED / KNOWN ISSUES).

## 2. Batches (build in this order)

### Batch A: compute and answer (no permissions)
| Intent | Examples | Notes |
|---|---|---|
| `calculate` | "what's 15% of 240", "12 times 8 plus 5", "square root of 144", "what is 2 to the power of 10" | Write a small safe expression parser (no `eval`). Respect precedence and parentheses. Handle divide-by-zero and overflow with a clear reply. Number words ("twelve") come from the locale's number table. |
| `convert_unit` | "5 km in miles", "70 F in celsius", "how many cups in a litre", "2 kg to pounds" | Length, mass, volume, temperature, speed, area, data size. Unit names and plurals in locale data; factors in a language-independent table. Say when a conversion is not supported. |
| `split_bill` | "split 120 among 4", "split 120 with 10% tip between 3" | Rounds to 2 decimals; show per-person amount and total. |
| `date_math` | "days until Christmas", "what week of the year is it", "is 2028 a leap year", "how many days in February 2027" | **Only what the current date parser can do** (ADR-0009). Expressions it cannot parse ("what day is 3 weeks from Friday", "how many days between 3 March and 20 June") must fall back honestly to the closest commands, never give a wrong answer; add them to the tuning corpus as expected non-runs, to be relabelled when the Phase 2 time-expression parser (§11.4) lands. Fixed-date holidays only when the locale file defines them; do not invent holidays. |
| `world_time` | "time in Tokyo", "what time is it in London", "time difference between Delhi and New York" | Currently routed to needs-internet. The device has time-zone data, so answer offline from `java.time` using a city-to-zone table in the locale file. Say plainly when a place is not in the table. Remove `WORLD_TIME` from the needs-internet fallback only after this passes. |
| `random_pick` | "flip a coin", "roll a die", "roll two dice", "pick a number from 1 to 10", "choose between pizza and pasta" | Inject a `Random` so tests are deterministic. |
| `device_info` | "how much storage is free", "how much memory", "what Android version", "what phone is this", "how long since my phone restarted" | Local reads only (`StatFs`, `ActivityManager`, `Build`). Port in `:core:domain`, adapter in the new **`:service:device`** module (master prompt §10, ADR-0009). Move the battery adapter there too if the move is small and safe. |
| `small_talk` | "who are you", "what are you", "what's your name", "thanks", "goodbye" | **Identity, thanks and goodbyes only** (ADR-0009). No jokes, no "I'm bored". "who are you" / "what are you": a short identity reply ending in three capability chips. "tell me a joke": a friendly line about what Dochai can do, with capability chips. "good morning" and other greetings stay with the existing `greeting` intent; "help", "what can you do" and "list commands" stay with `help`. Add a registry test that fails if any alias, after normalization, belongs to more than one intent. No claims about feelings or abilities Dochai lacks. |

### Batch B: Dochai's own settings and history (no permissions)
These are in-app actions through `UiAction`/ports, with spoken-style replies.
| Intent | Examples | Notes |
|---|---|---|
| `set_theme` | "switch to dark mode", "use light theme", "follow the system theme" | VERIFIED once the setting reads back. |
| `set_haptics` | "turn off vibration feedback" | |
| `set_incognito` | "turn on incognito", "stop saving this conversation" | Confirm the state in the reply. |
| `set_retention` | "keep history for 30 days", "don't save history" | Say what happens to existing history. |
| `show_history` | "show my history", "search my history for battery" | Navigates; no data read out loud. |
| `export_history` | "export my history" | Starts the existing export. |
| `delete_history` | "delete my history", "delete all my data" | `ConfirmMode.ALWAYS`, high risk. Say exactly what will be removed. |
| `copy_last` / `share_last` | "copy that", "share that" | Clipboard and share sheet; no permission. |

> **Batches C–F are Phase 2** in the master prompt (§11.7, §19). They are built only after the owner approves a Phase 2 plan
> (ADR-0009). The rules below are fixed for that plan.

### Batch C (Phase 2): lists and notes (on device, no permission)
Needs new Room tables: a schema version 2, a migration, an exported schema and a migration test.
| Intent | Examples | Notes |
|---|---|---|
| `list_add` | "add milk to my shopping list", "add eggs and bread", "put call the bank on my to-do list" | Multiple items split on the locale's connector words. Default list names from the locale file. |
| `list_show` | "what's on my shopping list", "show my lists" | Card with the items. |
| `list_remove` / `list_done` | "remove milk", "mark bread done", "clear my shopping list" | One item: Undo snackbar, no confirmation. Bulk ("clear my shopping list"): confirm first, then offer Undo. |
| `note_add` / `note_find` | "note: the wifi code is on the fridge", "what notes do I have", "find my note about wifi" | Search with Room **FTS4**, `unicode61` tokenizer, `remove_diacritics=0` (verify Room passes the argument). Tests: "â" and "a" give different results; precomposed and decomposed input match; "Â" and "â" match. |
- **Screens** (master prompt §8): Today, Lists & Tasks and Notes in a new `:feature:tasks` module. The chat cards come in addition to the screens, not instead of them.
- "what's on today" and the Today screen.
- Settings gets a "Delete lists and notes" row, "Delete all app data" covers them, export includes them, and **JSON import** (schema validation and a preview) sits next to export. Update `docs/PRIVACY.md`.
- **Backup:** `allowBackup="false"` stays. The §16 opt-in backup toggle needs a custom BackupAgent; evaluate it in an ADR. If it is not reliable, drop the toggle, ship export plus import, and tell the owner.

### Batch D (Phase 2): hand off to other apps (always `HANDED_OFF`)
Android does not let Dochai toggle most system switches, so these open the right place and the reply says so. Every hand-off intent gets a
`<queries>` entry in the manifest when it lands, plus a test that each hand-off intent in the registry has a matching entry and resolves
on the emulator.
| Intent | Tier | Examples | How |
|---|---|---|---|
| `open_system_settings` | 1 | "open wifi settings", "mobile data", "nfc", "bluetooth settings", "display settings", "sound settings", "battery settings", "app settings for Camera" | Settings Panels on API 29+ (internet connectivity, Wi-Fi, NFC, volume); `Settings.ACTION_*` as the fallback and for screens without a panel. Check the intent resolves first. |
| `navigate` | 1 | "navigate to the airport", "show Paris on the map" | `geo:` intent. Reply: "Opened Maps with directions to …". |
| `camera_actions` | 1 | "take a photo", "record a video" | `ACTION_IMAGE_CAPTURE` / `ACTION_VIDEO_CAPTURE` open the camera in photo or video mode. |
| `calendar_add` | 2 | "add dentist Tuesday 3pm to my calendar" | Needs the §11.4 time parser. `ACTION_INSERT` new-event screen. Reply: "I've asked Calendar to …". |
| `dial` | 3 | "dial 555 0100", "call Mum" | `ACTION_DIAL` (no `CALL_PHONE`). **ConfirmationCard before every hand-off** with the name and number; the user presses Call in the dialer. |
| `compose_sms` / `compose_email` | 3 | "text 555 0100 I'm late", "email a@b.com about the report" | `ACTION_SENDTO`. **ConfirmationCard before every hand-off** with the recipient and the message text; the user presses Send. |
There is **no `web_search`**: web search is out of scope (master prompt §2). "search for …" and "look up …" get the needs-internet card.

### Batch E (Phase 2): device controls (in `:service:device`)
| Intent | Tier | Examples | Notes |
|---|---|---|---|
| `flashlight` | 1 | "turn on the flashlight", "torch off", "is the flashlight on", "dim the torch" | `CameraManager.setTorchMode`, no permission. `VERIFIED` only after the torch callback confirms. Undo offered. Brightness on API 33+. Handle no flash, camera in use and API errors with truthful replies. |
| `volume` | 2 | "volume up", "set volume to 50", "mute", "what's the volume" | `AudioManager`, no permission. Confirm whenever a value was inferred. Only from user-started actions while visible (Android 17 audio rules). Read the level back to verify. Respect Do Not Disturb; do not change ringer mode into silent, hand off to sound settings instead. |
| `brightness` | 1 | "make the screen brighter" | Needs `WRITE_SETTINGS`; do NOT request it. Hand off to display settings and say so. |

### Batch F (Phase 2, permissioned): plan first, then wait for the owner
- **Timers, alarms and `show_alarms`** ("set a timer for 10 minutes", "wake me at 6:30", "show my alarms"): `AlarmClock` intents; `SET_ALARM` is a normal permission. Check the AlarmClock docs for which actions need it. Tier 2; reply "I've asked Clock to …".
- **Reminders** ("remind me to call mum at 5"), master prompt §12 exactly: Room plus AlarmManager; notification actions Done / Snooze / Open; `POST_NOTIFICATIONS` on API 33+; `SCHEDULE_EXACT_ALARM` only, never `USE_EXACT_ALARM`, with honest inexact wording when it is not granted; reschedule on app start and on `BOOT_COMPLETED`, `TIME_SET` and `TIMEZONE_CHANGED`; missed reminders shown on the next launch; recurring reminders with edit, snooze and cancel; follow-ups ("move it to 8", "make that every day"). Explanation screen first.
- **No WorkManager in Phase 2** (ADR-0006, ADR-0009). Retention cleanup runs on app start and resume; reminders reconcile through the receivers above. WorkManager arrives in Phase 3.
- **Call or text by name:** needs contacts access (Tier 3). Plan only.
- Every action is tested with its permission granted, denied and permanently denied. `docs/PERMISSIONS.md` keeps the §12 capability table.
- **Voice:** later phase. **"Remember this?" aliases:** Phase 5.

### Explicitly not offline (reply with the existing needs-internet card and alternatives)
Currency rates, weather, news, sports, stock prices, definitions, translations, and web searches ("search for …", "look up …"). Do not guess.

## 3. Engineering checklist per batch
1. Registry and locale entries; `DataIntegrityTest` passes (every example resolves to its own intent, no alias collisions, all template placeholders known).
2. Handler with ports faked in `:core:testing`. Include failure paths: no app, intent does not resolve, torch unavailable, parse error, divide by zero, empty list.
3. Context follow-ups where natural ("and in kilometres?", "what about tomorrow?", "add one more").
4. Corpus rows (including typos, filler words, uppercase, number words, "please") and held-out rows. Report both accuracies and call out any command below 90% on the held-out set.
5. UI: new result cards in `:core:designsystem` (primitives only), mapped in `ReplyCards.kt`; cards carry their own text where they are questions; check 200% font and dark/light.
6. Tests: domain unit tests, ViewModel tests, Compose UI tests for new cards, Room migration test for Batch C.
7. Docs: update ARCHITECTURE, PERMISSIONS, PRIVACY, the Commands catalog text, CHANGELOG, and the milestone report.
8. `./gradlew check assembleDebug bundleRelease`, then commit and push to `claude/new-session-l5vzfx`. Stop and summarize: implemented, verified (with the command you ran), not verified, known issues, next.

Start with section 0, then Batches A and B. Batches C–F wait for an approved Phase 2 plan (ADR-0009).
