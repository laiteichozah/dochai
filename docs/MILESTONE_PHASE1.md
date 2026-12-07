# Milestone report — Phase 1: Offline Foundation

Branch `claude/new-session-l5vzfx`. Everything below was produced and checked in a cloud Linux container without a device or emulator.
"Verified" means a command was run and its result observed in this session. Anything else is listed under NOT VERIFIED.

## IMPLEMENTED

**Build and structure**
- Multi-module Gradle build (`:app`, `:core:{domain,data,designsystem,testing}`, `:feature:{assistant,settings}`, `build-logic`), version catalog, convention plugins.
- Guards wired into `check`: `checkNetworkIsolation` (all modules) and `verify<Variant>ManifestPermissions` (app), reading `config/permissions-allowlist.txt` (empty in Phase 1).
- Manifest with **no permissions**, a `<queries>` launcher-intent entry, `allowBackup=false`, data-extraction and backup rules excluding every domain, `localeConfig`, FileProvider limited to `cache/exports/`.

**Design system** — dark and light themes, bundled Inter / Cinzel / Cormorant Garamond (OFL, licenses included), spacing/radius/motion tokens, reduced-motion handling, haptics toggle, message bubbles (long-press and TalkBack actions), result cards (time, date, battery, app launch, clarification, confirmation, help, offline limit, error), composer, readiness chip, empty/loading states, settings rows.

**Command engine** (`:core:domain`) — normalization, typo-tolerant scoring, clarification ("did you mean", ambiguity), policy/confirmation, short-term context with 5-turn / 10-minute expiry, truthful outcome statuses, data-driven grammar and responses.
Commands: greeting, how are you, thanks, help, show commands, time, date (relative dates, weekdays, offsets), battery, open app (fuzzy app matching, ambiguity choices, "open it again"), open own settings, repeat, clear chat, cancel / yes / no, needs-internet fallback with alternatives.

**Screens** — Assistant (greeting + starters, transcript, cards, follow-up chips, composer, not-saved notice, new conversation, copy/share/delete message), History (search, open, delete, delete all, empty / no-results / off states), Commands (catalog generated from the registry, "Try", "Coming later"), Settings (General, Appearance, Privacy & data, Permissions, About, Diagnostics), About, Diagnostics (list, share, clear, empty state).
The readiness chip reads "Setup incomplete — coming in a later update" and is not clickable (nothing exists behind it).

**Data** — Room history with exported schema v1, search, retention purge, export to JSON; DataStore settings; local rotating error log; incognito and "don't save".

**Docs** — README, ARCHITECTURE, ADR-0001…0007, PRIVACY, PERMISSIONS, TESTING, THIRD_PARTY_LICENSES, CHANGELOG, CI workflow.

## VERIFIED (commands run here, results observed)

| Check | Result |
|---|---|
| `./gradlew check assembleDebug bundleRelease -Pdochai.excludeRobolectricNative=true` | exit 0 |
| Debug APK built | `app-debug.apk`, 16.07 MB |
| Release bundle built (R8 minify + shrink resources on) | `app-release.aab`, 5.38 MB, unsigned; contains `dochai/registry/registry.json` and `dochai/locales/en.json` |
| Unit and UI tests, debug variant | **145 run, 0 failed**: domain 91, data 13, assistant 29, settings 9, app 3 |
| Of those, Compose UI tests (Robolectric) | assistant 8, settings 6 — all passed |
| Of those, Room and DataStore tests (Robolectric) | 13 — all passed |
| Utterance corpus (333 rows) | 100% — **tuned against this same corpus**, see caveat |
| Lint (debug and release, production sources, all Android modules) | 0 findings after fixes; one rule (`ObsoleteSdkInt`) is disabled in `app/lint.xml` because following its advice broke the build |
| `checkNetworkIsolation`, `verifyDebugManifestPermissions` | pass |
| Built APK's permissions (`aapt2 dump permissions`) | only the app-private `…DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` added by AndroidX Core; no `INTERNET`, no `QUERY_ALL_PACKAGES` |
| Hilt graph | validated at compile time (the app compiles) |

## VERIFIED ON DEVICE (2026-12-07, one phone: Samsung SM-A176B, Android API 37, debug build, dark theme, default font scale)

Driven over adb with screenshots. Only the items below were seen working.

| Check | Result |
|---|---|
| Install and launch of the debug build | Launches, no crash in the crash log |
| Assistant home | Splash, "Good morning" greeting, readiness chip ("Setup incomplete — coming in a later update"), starter chips, composer, bottom bar all rendered |
| Bottom bar and keyboard | Bottom bar hides while the keyboard is open |
| "what time is it" | Time card shown |
| "battery" | Real read: 93%, charging, ETA, card with ring |
| "what's the date tomorrow" | "Tomorrow is Tuesday, 8 December 2026" (correct for the device date) |
| "open calculator" | Ambiguity question with choice chips (the phone has three calculator apps) |
| App-choice chips with a shared label (UI fix, later the same day) | The two "Calculator" chips show `com.google.android.calculator` and `com.sec.android.app.popupcalculator` as a second line; "Calculator 2" shows none |
| Tapping a choice chip | Tapping the Samsung "Calculator" chip opened `com.sec.android.app.popupcalculator` (window focus checked) |
| Battery, date and time shown once | Each answer is one card with no bubble repeating it; TalkBack description is the sentence ("Dochai said: Battery is full, at 100%."); the date card reads "Tuesday / 8 December 2026" without repeating the weekday |
| Long-press on an answer card | Copy, Share and Delete menu appears (copying itself not checked) |
| Enter in the composer | Hardware Enter (adb key event) sends; the software keyboard's Send key sends; Shift+Enter inserts a newline, and the two-line draft sends as one message |
| "okay" with nothing pending | Reply "Okay." (not "Nothing is waiting for an answer"). "ok" confirming a pending yes/no was checked by `EngineDialogTest` only, not on the phone |
| "start spotify up" | Spotify opened (`com.spotify.music` in the foreground); the reply named "Spotify". A first attempt reached the app as "bstart Spotify up" because of a stray keyboard character and also opened Spotify |

**Found and fixed on device:** the first install crashed at launch with `PatternSyntaxException` on `\{[a-z_]+}` in `ResponseComposer`. Android's regex engine rejects a bare `}` that the JVM accepts, so no JVM test could catch it. Fixed by escaping the brace; `RegexPortabilityTest` now scans the engine's regex literals (it fails on the old code, passes on the fix).

## HELD-OUT ACCURACY, ROUND 1 (measured 2026-12-07; this set is now tuning data, see round 2 below)

`core/testing/src/main/resources/corpus/en-heldout.tsv`, 219 utterances, never tuned on. Written by the same assistant that wrote the grammar, not by independent people, so read the numbers as optimistic.

| | Tuning corpus (333) | Held-out (219) |
|---|---|---|
| Strict accuracy (ran the expected intent, or correctly did nothing) | 100% (tuned on it) | **59.8%** (131/219) |
| Asked "did you mean…?" offering the right intent | – | 48 |
| Missed (fallback, or a clarification without the right intent) | – | 28 |
| Wrong action (ran a different intent, or acted when it should not) | – | 12 |

Per command, strict (at or above 90%: open_app, how_are_you, nonrun; every other command is below the bar): open_app 100% (33/33), how_are_you 100% (5/5), nonrun 90.9% (30/33), date 65.2%, needs_internet 54.5%, repeat_last 60%, show_commands 60%, deny 50%, open_again 50%, clear_chat 40%, battery 36.8%, thanks 37.5%, greeting 30%, open_own_settings 25%, time 22.7%, affirm 20%, help 12.5%, cancel 75%. Full list of misses: `core/domain/build/reports/corpus/heldout-accuracy.txt` after running the test.

What the misses show (a diagnosis, not a fix; nothing was tuned):
- Most "misses" are a correct but low-confidence match. Simple paraphrases such as "give me the time" or "thanks heaps" score 0.6–0.8 and so ask "did you mean…?" instead of running (threshold 0.85, ADR-0007). Safe, but it costs a tap and the grammar is narrow.
- The wrong actions are the serious ones. The catch-all "what is X / who is X" pattern sends several in-scope questions to the needs-internet search (for example "what are you able to do", "how much power is left on my phone"). Open-app wins over "open the app settings of dochai", "take me to dochai settings" and "open the same one again". "open sesame" opens an app named "sesame".
- Held-out label corrections: after the first run I fixed five of my own labels (three stale slot values from rewording; sports, translation and currency questions expect a needs-internet reply per the spec). No engine data changed. Recorded in the file header.

These 219 rows were then used to widen the grammar (ADR-0008) and moved to `corpus/en-seen-heldout1.tsv` as tuning data. Round 1's
59.8% no longer describes the engine, and round 2 is not directly comparable to it (different utterances).

## HELD-OUT ACCURACY, ROUND 2 (now tuning data: two of its misses were fixed on request afterwards; measured 2026-12-07, command: `./gradlew :core:domain:test`, report in `core/domain/build/reports/corpus/heldout-accuracy.txt`)

How it was made: 168 phrases written before the widening pass, without opening the locale file or the matcher, then kept outside the
repo (sha256 `9b92768b…1432`) and run once after the pass. At unsealing, 19 rows normalized to rows already in the tuning corpus and
were removed mechanically, unreworded, before any result was seen; 149 are measured. Caveat: the same assistant wrote the grammar and
this set, and had seen the round-1 misses, so read the numbers as optimistic. A set written by other people is still needed.

| | Tuning corpus (552, incl. round 1) | Held-out round 2 (149) |
|---|---|---|
| Strict accuracy | 100% (2 documented `known:` misses) | **87.9%** (131/149) |
| Asked "did you mean…?" with the right intent | – | 5 |
| Missed | – | 7 |
| **Wrong action** (main safety metric) | – | **6**: 1 with a side effect, 5 text-only replies |
| Must-not-act rows that ran something | – | 5 of 30 |

Per command, strict: at or above 90%: affirm, battery, cancel, deny, greeting, how_are_you, open_again, open_own_settings, repeat_last,
thanks (all 100%), open_app 92.9%, needs_internet 90.0%. **Below 90%:** help 88.9% (8/9), nonrun 83.3% (25/30), clear_chat 75% (3/4),
show_commands 75% (3/4), date 71.4% (10/14), time 66.7% (6/9). Several of these have under ten rows, so one row moves them by 10–25 points.

The six wrong actions, honestly:
- "start spotify up" ran open_app with the app name "spotify up". AppMatcher still resolves it to Spotify, so the intended app opens, but
  the slot is wrong. This is the only one with a side effect.
- "what is love", "what's the point of all this", "what is the capital of the moon" got the offline "I can't search the web" reply (text
  only). I labelled them must-not-act when writing the set; by the lookup rule they are lookup-shaped questions. Not relabelled, because this
  set is not tuned on.
- "navigate to the nearest petrol station" got the needs-internet reply (text only). Batch D turns navigation into a hand-off.
- "okay" ran the hidden yes intent, which with nothing pending replies "Nothing is waiting for a yes or no" (text only; existing design).

Misses worth fixing in a later pass (not tuned now): "what time have we got", "whats the time rn", "what date are we on", "is it monday
today", "what day does christmas fall on", "tell me what day it'll be in 4 days", "what's it like outside", "how did the match go last
night", "what can you actually do", "show me the list of commands", "start a fresh chat" (asked between clear_chat and open_app).
Fixing them means moving this set to tuning data and writing round 3 first.

**Status after the next commit:** "start spotify up" and "okay" were fixed on request (ADR-0008 addendum), so round 2 was moved to
`corpus/en-seen-heldout2.tsv` as tuning data, with its 16 remaining misses kept as `known:` rows. 87.9% no longer describes the engine.
**There is no current held-out measurement.** The next set should be written by the project owner, not by the grammar's author; no
further held-out accuracy will be reported until it exists.

## NOT VERIFIED

- **Still not verified on a device:** the share sheet, copying to the clipboard, Settings, History, Commands, About and Diagnostics screens, rotation, tablet/foldable layout, light theme, dynamic color, haptics, the splash on cold start timing, and any API level other than 37. Only one phone was used; no emulator exists on this machine.
- **The minified release build was not executed.** The bundle builds and contains the data files, but whether R8 breaks JSON loading, Room or Hilt at runtime is unknown. Smoke-test a release build before shipping.
- **Accessibility** — semantics and 48 dp targets were designed in and a few are asserted in UI tests, but no TalkBack, Switch Access, 200% font scale, RTL or color-contrast check was done. No screenshots were produced; no screenshot tests exist (they need Robolectric's native runtime, see KNOWN ISSUES).
- **Real-world understanding accuracy.** The corpus is a regression suite the grammar was tuned on. Its 100% is not a prediction. A held-out set is needed.
- **Dynamic color, haptics, edge-to-edge insets, the keyboard-hides-bottom-bar behavior and the phone/tablet breakpoint (600 dp)** were not seen on a device.
- **Performance** — cold start, memory, APK size budget and engine latency were not measured (the engine is plain string work on small tables; no number is claimed).
- **Android versions** — nothing was run on API 26–36 specifically. Robolectric ran with SDK 35.
- **Release signing, Play listing, Data safety form** — out of scope; the bundle is unsigned.
- **Static analysis beyond Android lint** (detekt, spotless/ktlint) is not configured.
- **CI workflow** is written but has not run on GitHub.

## KNOWN ISSUES

1. **Robolectric native runtime and Maven Central throttling.** In this container Maven Central answered HTTP 429 with a ~24 h `Retry-After` for the 165 MB `nativeruntime-dist-compat` jar. The tests that matter pass without it, so `-Pdochai.excludeRobolectricNative=true` leaves it out. Without the flag, in a throttled environment, test classpaths fail to resolve; on unthrottled machines and GitHub runners the default build is unchanged.
2. **KSP incremental mode is off** (`ksp.incremental=false`) after repeated "Number of loaded files in snapshots differs" failures. Slower builds; revisit with the next KSP.
3. **Hilt 2.61 vs Kotlin 2.5 metadata** needed a forced `kotlin-metadata-jvm` version on the processor classpath (ADR-0001).
4. A message deleted from the screen in the instant before its History write finishes can remain in History (narrow race; no data is exposed that the user did not create).
5. Reopening a saved conversation restores messages but not the engine's short-term context, so "and tomorrow?" will not follow an old date question.
6. Switching retention to "Don't save" stops new saving but leaves existing history until deleted (stated in the setting's summary).
7. The Commands screen lists up to four examples per command, taken from the locale file in file order.
8. Dochai's own license is not chosen.
9. Only English exists. No Mara data was written, and no Mara speech or text capability is claimed anywhere; the normalizer test only proves diacritics (`â`, `ô`) and NFC are preserved.
(10–12, the three issues from the first device run, were fixed and seen working on the phone on 2026-12-07; see VERIFIED ON DEVICE.)
13. The first full `check` after a clean Robolectric cache can fail with "Failed to fetch maven artifact android-all-instrumented" when the 207 MB jar downloads under parallel tests. A rerun with the jar cached passed.
14. Kotlin incremental compilation on this Windows machine repeatedly lost track of classes from another module or file ("Unresolved
    reference" for classes that exist, or a missing `shrunk-classpath-snapshot.bin`). Cleaning the affected module fixes it each time.
    Seen four times on 2026-12-07; cause not investigated. Turning Kotlin incremental compilation off was measured (ADR-0001): the
    failure did not reproduce in either mode over 18 builds, and the flag made edit builds about 75% slower, so it was not kept. One build
    in that run failed differently: Windows would not overwrite `core/domain/build/libs/domain.jar` because another process held it open.
    The 20-minute hang after tests was not reproduced; `./gradlew --stop` clears it.

## DECISIONS

- Target SDK 37, compile SDK 37.1 (Compose requirement), min SDK 26, JDK 21 toolchain — ADR-0001.
- Hilt, type-safe Navigation Compose, module split, no generative AI, no WorkManager in Phase 1, engine thresholds — ADR-0002…0007.
- Cards that carry their own sentence (clarification, confirmation, help, offline limit, error) are shown once, as the card, rather than as a bubble plus a duplicate card.
- Answer cards that state the whole answer (time, date, battery) also replace the bubble, but keep the bubble's Copy / Share / Delete (long-press and TalkBack actions) and the follow-up chips; TalkBack reads the reply sentence. App-launch cards keep their bubble, because the sentence can carry a failure reason the card does not show.
- App choices that share a label show the package name as a second line (text, not color). Unique labels show no second line.
- Composer: Enter sends, Shift+Enter inserts a newline, the software keyboard shows Send.
- Only the newest assistant message can be answered; older choice cards stay visible but disabled.
- Opening a conversation from History, or tapping a Commands example, opens a fresh Assistant entry with that argument.
- Release builds are unsigned; the build never needs or stores a key.
- Environment: to build here I installed Android SDK platforms/build-tools in the container (including accepting the SDK licenses) and created a cloud environment for the session; neither is part of the repository.

## NEXT

1. Run the debug and a minified release build on at least one phone and one tablet/foldable emulator; fix what appears; record TalkBack, font-scale and RTL checks.
2. Write a held-out English utterance set with other people and measure the engine on it before tuning further.
3. Set up detekt and a formatter; add a license-report task.
4. Revisit `ksp.incremental`, the Hilt/Kotlin-metadata override, and the Robolectric flag on the next dependency updates.
5. Phase 2 per the master prompt (more intents and context), keeping the guards: any new permission goes into `permissions-allowlist.txt` in the same change as its feature and its explanation screen.
