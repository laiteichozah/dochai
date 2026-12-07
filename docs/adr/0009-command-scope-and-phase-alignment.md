# ADR-0009: Command scope and alignment with the master prompt

**Status:** accepted · **Date:** 2026-12-07 · **Decided by:** project owner, after a conflict review of `docs/prompts/expand-commands.md`
against `docs/Dochai AI Master Prompt v3.txt` · **Related:** ADR-0005, ADR-0006, ADR-0007

## Rule
When `expand-commands.md` and the master prompt disagree, **the master prompt wins**. `expand-commands.md` has been edited to match, so
the conflicts below should not come up again. Do not reopen these decisions without the owner.

## Order of work
1. Finish Phase 1: CLAUDE.md items (a) and (b); detekt and ktlint (through Spotless) in CI; StrictMode and LeakCanary in debug builds
   only; screenshot tests of every Phase 1 screen (dark, light, 200% font, compact and expanded widths); an airplane-mode run of the core
   flows on an emulator. The physical-device airplane test is the owner's.
2. Batches A and B, with the limits below.
3. Re-check the Phase 1 exit criteria and send the milestone report.
4. A Phase 2 plan covering Batches C–F and the items no batch covers. Phase 2 starts only after the owner approves that plan.

## Decisions
1. **Scope.** Batches A and B now. Batches C–F belong to Phase 2 (master prompt §11.7 and §19) and go into the Phase 2 plan.
2. **No web search.** Web search stays out of scope (§2). "search for …" and "look up …" get the needs-internet card. There is no
   `web_search` intent.
3. **Dial, SMS, email** are Phase 2 and Tier 3 (§11.5). Before every hand-off, a ConfirmationCard shows the contact name, number or address
   and the message text. The user still presses Call or Send in the other app.
4. **date_math** is limited to what the current date parser can do. Expressions it cannot handle ("3 weeks from Friday", "days between …")
   fall back honestly to the closest commands and never give a wrong answer. They are in the tuning corpus as expected non-runs now, to be
   relabelled when the §11.4 time-expression parser exists. That parser is the first item of the Phase 2 plan.
5. **small_talk** covers identity, greetings, thanks and goodbyes only. No jokes, no "I'm bored". "tell me a joke" gets a friendly line
   about what Dochai can do, with capability chips.
   - "good morning" belongs to the greeting intent only.
   - "who are you" and "what are you" go to small_talk: a short identity reply ending in three capability chips.
   - "help", "what can you do" and "list commands" go to help.
   - A registry test fails if any alias, after normalization, belongs to more than one intent.
6. **`:service:device`** is created now. The `device_info` adapter lives there; its port stays in `:core:domain`. The battery adapter moves
   there if the move is small and safe. Flashlight and volume go there in Phase 2.

## Rules fixed for the Phase 2 plan (plan only)
- **Risk tiers** follow §11.5: Tier 2 confirms whenever a value was inferred or fuzzy-matched, not only when the action is irreversible.
- **No WorkManager in Phase 2.** Retention cleanup runs on app start and resume. Reminders are reconciled on app start and on
  `BOOT_COMPLETED`, `TIME_SET` and `TIMEZONE_CHANGED`. WorkManager arrives in Phase 3 as the downloader fallback; check then that
  `ACCESS_NETWORK_STATE` first appears in the merged manifest in Phase 3. (ADR-0006 updated.)
- **Notes search:** Room FTS4, `unicode61` tokenizer with `remove_diacritics=0` (verify Room passes tokenizer arguments). Tests: "â" and
  "a" give different results; precomposed and decomposed input match; "Â" and "â" match.
- **Backup:** `allowBackup="false"` stays. A runtime "Include in Android backup" toggle needs a custom BackupAgent; evaluate it in an ADR.
  If it is not reliable, drop the toggle, ship export plus import, and tell the owner so §16 can be amended.
- **Deleting:** one item gets an Undo snackbar and no confirmation. Bulk ("clear list", "delete all notes") confirms first, then offers Undo.
- **Import:** JSON import with schema validation and a preview, next to export.
- **Screens:** Today, Lists & Tasks and Notes in `:feature:tasks` (§8). Chat cards come in addition to the screens, not instead of them.
- **Hand-offs:** every hand-off intent gets a `<queries>` entry when it lands, plus a test that each hand-off intent in the registry has a
  matching entry and resolves on the emulator.
- **open_system_settings:** Settings Panels on API 29+ (internet, Wi-Fi, NFC, volume) with `Settings.ACTION_*` as the fallback; mobile
  data and NFC included.
- **show_alarms:** grouped with alarms; check the AlarmClock docs for its permission.
- **New hand-offs:** navigate (Tier 1, "Opened Maps with directions to …"), camera_actions (Tier 1, photo or video), calendar_add (Tier 2,
  needs the time parser, "I've asked Calendar to …").
- **Volume:** Tier 2, confirms when any value was inferred, only from user-started actions (Android 17 audio rules), verified by reading
  the level back.
- **Flashlight:** Tier 1 with Undo; brightness on API 33+.
- **Reminders** follow §12 exactly: notification actions Done / Snooze / Open, `SCHEDULE_EXACT_ALARM` only (never `USE_EXACT_ALARM`),
  rescheduling after restart and time or zone changes, missed reminders shown on the next launch.
- Also in the plan: "what's on today" and the Today screen; recurring reminders with edit, snooze and cancel; follow-ups ("move it to 8",
  "make that every day"); a test per action for permission granted, denied and permanently denied; the capability table in
  `PERMISSIONS.md`.
- "Remember this?" aliases stay in Phase 5.

## Consequences
- Batches C–F do not start until the Phase 2 plan is approved.
- The needs-internet card keeps "search for" and "look up" phrasings; no browser hand-off for searches is ever added without a new ADR.
