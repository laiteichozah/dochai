# Prompt: expand Dochai's everyday commands

Paste this into Claude Code (or tell it to follow this file). Read `CLAUDE.md` first; its rules always apply.

---

You are extending Dochai AI with the everyday commands below. Work in small batches, one batch per commit, and stop for review after each batch.

## 0. Before writing any command
1. Read `CLAUDE.md`, `docs/MILESTONE_PHASE1.md`, `ARCHITECTURE.md` and `docs/adr/`.
2. Ask me to attach `Dochai_AI_Master_Prompt_v3.txt` if you do not have it. If it assigns any command below to a later phase, or contradicts anything here, the master prompt wins. List the conflicts and ask me before building those commands.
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
- Risk and confirmation: anything destructive or hard to undo uses `ConfirmMode.ALWAYS` or `WHEN_IRREVERSIBLE` through the existing confirmation path and `ConfirmationCard`.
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
| `date_math` | "days until Christmas", "how many days between 3 March and 20 June", "what day is 3 weeks from Friday", "what week of the year is it", "is 2028 a leap year", "how many days in February 2027" | Extend the existing date parser. Fixed-date holidays only when the locale file defines them; do not invent holidays. |
| `world_time` | "time in Tokyo", "what time is it in London", "time difference between Delhi and New York" | Currently routed to needs-internet. The device has time-zone data, so answer offline from `java.time` using a city-to-zone table in the locale file. Say plainly when a place is not in the table. Remove `WORLD_TIME` from the needs-internet fallback only after this passes. |
| `random_pick` | "flip a coin", "roll a die", "roll two dice", "pick a number from 1 to 10", "choose between pizza and pasta" | Inject a `Random` so tests are deterministic. |
| `device_info` | "how much storage is free", "how much memory", "what Android version", "what phone is this", "how long since my phone restarted" | Local reads only (`StatFs`, `ActivityManager`, `Build`). New port in domain, adapter in `:core:data`. |
| `small_talk` | "who are you", "what's your name", "tell me a joke", "good morning", "goodbye", "I'm bored" | Fixed lines from the locale file, with several variants. No claims about feelings or abilities Dochai lacks. |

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

### Batch C: lists and notes (on device, no permission)
Needs a new Room table set, so add a schema version 2, a migration, an exported schema and a migration test.
| Intent | Examples | Notes |
|---|---|---|
| `list_add` | "add milk to my shopping list", "add eggs and bread", "put call the bank on my to-do list" | Multiple items split on the locale's connector words. Default list name from the locale file. |
| `list_show` | "what's on my shopping list", "show my lists" | Card with the items. |
| `list_remove` / `list_done` | "remove milk", "mark bread done", "clear my shopping list" | "Clear" confirms when the list has items. |
| `note_add` / `note_find` | "note: the wifi code is on the fridge", "what notes do I have", "find my note about wifi" | Notes are plain text; the diacritic-safe LIKE search already used by History applies. |
Settings gets a "Delete lists and notes" row, "Delete all app data" covers them, export includes them, and `docs/PRIVACY.md` is updated.

### Batch D: hand off to other apps (no permission; always `HANDED_OFF`)
Android does not let Dochai toggle most system switches, so these open the right place and the reply says so.
| Intent | Examples | How |
|---|---|---|
| `open_system_settings` | "open wifi settings", "bluetooth settings", "display settings", "sound settings", "battery settings", "app settings for Camera" | `Settings.ACTION_*` intents; check the intent resolves first. |
| `web_search` | "search for pasta recipes", "open example.com" | Browser intent. Reply: "I'll hand that to your browser. I can't check it offline." |
| `navigate` | "navigate to the airport", "show Paris on the map" | `geo:` intent. |
| `dial` | "dial 555 0100" | `ACTION_DIAL` (no `CALL_PHONE`). |
| `compose_sms` / `compose_email` | "text 555 0100 I'm late", "email a@b.com about the report" | `ACTION_SENDTO`; the user taps Send. |
| `calendar_add` | "add dentist Tuesday 3pm to my calendar" | `ACTION_INSERT` event editor, prefilled using the date and time parser. |
| `camera_actions` | "take a photo", "record a video" | `ACTION_IMAGE_CAPTURE` / `ACTION_VIDEO_CAPTURE` open the camera app; no permission. |
| `show_alarms` | "show my alarms" | `ACTION_SHOW_ALARMS`. |

### Batch E: device controls
| Intent | Examples | Notes |
|---|---|---|
| `flashlight` | "turn on the flashlight", "torch off", "is the flashlight on" | `CameraManager.setTorchMode`, no permission. `VERIFIED` only after the torch callback confirms. Handle no flash, camera in use and API errors with truthful replies. |
| `volume` | "volume up", "set volume to 50", "mute", "what's the volume" | `AudioManager`, no permission. Read the level back to verify. Do not change ringer mode into silent (needs Do Not Disturb access); hand off to sound settings instead. |
| `brightness` | "make the screen brighter" | Needs `WRITE_SETTINGS`; do NOT request it. Hand off to display settings and say so. |

### Batch F: permissioned features (needs my explicit go-ahead first)
Propose each in a short plan and wait for me before writing code.
- **Timers and alarms** ("set a timer for 10 minutes", "wake me at 6:30"): `AlarmClock.ACTION_SET_TIMER` / `ACTION_SET_ALARM` need the `SET_ALARM` permission (normal). Label as handed off to the clock app.
- **Reminders** ("remind me to call mum at 5"): needs `POST_NOTIFICATIONS` and possibly exact-alarm permission; also needs WorkManager or AlarmManager, so write an ADR that replaces ADR-0006 for this case. Explanation screen first.
- **Call or text by name**: needs contacts access. Plan only.
- **Voice**: out of scope here (later phase).

### Explicitly not offline (reply with the existing needs-internet card and alternatives)
Currency rates, weather, news, sports, stock prices, definitions and translations. Do not guess.

## 3. Engineering checklist per batch
1. Registry and locale entries; `DataIntegrityTest` passes (every example resolves to its own intent, no alias collisions, all template placeholders known).
2. Handler with ports faked in `:core:testing`. Include failure paths: no app, intent does not resolve, torch unavailable, parse error, divide by zero, empty list.
3. Context follow-ups where natural ("and in kilometres?", "what about tomorrow?", "add one more").
4. Corpus rows (including typos, filler words, uppercase, number words, "please") and held-out rows. Report both accuracies and call out any command below 90% on the held-out set.
5. UI: new result cards in `:core:designsystem` (primitives only), mapped in `ReplyCards.kt`; cards carry their own text where they are questions; check 200% font and dark/light.
6. Tests: domain unit tests, ViewModel tests, Compose UI tests for new cards, Room migration test for Batch C.
7. Docs: update ARCHITECTURE, PERMISSIONS, PRIVACY, the Commands catalog text, CHANGELOG, and the milestone report.
8. `./gradlew check assembleDebug bundleRelease`, then commit and push to `claude/new-session-l5vzfx`. Stop and summarize: implemented, verified (with the command you ran), not verified, known issues, next.

Start with section 0, then Batch A. Do not start Batch F without my approval.
