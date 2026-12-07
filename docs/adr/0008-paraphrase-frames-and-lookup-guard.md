# ADR-0008: Paraphrase frames and the lookup guard

**Status:** accepted · **Date:** 2026-12-07 · **Related:** ADR-0005 (no generative AI), ADR-0007 (thresholds, unchanged)

## Context
The first held-out measurement (219 utterances, never tuned on) scored 59.8% strict against 100% on the tuning corpus. Two failure classes
dominated:
1. **Paraphrases.** Matching knew exact aliases, grammar patterns, and fuzzy token overlap against alias strings. Any extra everyday word
   ("give me the time", "what time is it at the moment") dropped the fuzzy score to 0.6–0.8, so Dochai asked "did you mean…?" instead of
   answering.
2. **Hijacking by the catch-all.** The generic lookup patterns ("what is {topic}", "how many {topic}") claimed in-scope questions ("what
   are you able to do"), arithmetic ("what's 5 plus 5") and questions about the user or the assistant, and sent them to the
   needs-internet reply.

## Decision
- **Frames** (`intents.<id>.frames` in the locale file). A frame lists *core* words and *wrapper* words. An utterance matches when it
  contains at least one core and every other word is a wrapper: the frame's own, or the locale's shared `frameWrappers` (grammar words
  only). One typo is tolerated in a core of five or more letters, at a 0.03 discount. Frames score their declared confidence (default
  0.90). Any content word outside both sets ("what time does the movie start") stops the match, so frames widen recall without opening
  the door to unrelated sentences.
- **Lookup guard** (`lookupGuard` in the locale file). A generic lookup pattern only applies when its topic does not start with a number,
  contains no blocked word (operators, unit names), and does not start with a word about the user or assistant ("you", "my", "dochai").
  Otherwise the utterance falls through to the normal decision, usually "I didn't catch that".
- Specific patterns were added, in data, for failure classes the first measurement showed: own-settings phrasings, "open the same one
  again", help questions, repeat/clear/commands phrasings, and needs-internet phrasings.
- **Thresholds are unchanged** (ADR-0007). No threshold was lowered to raise accuracy.

All words live in `locales/en.json`. A Mara locale adds its own frames, wrappers and guard words; the mechanism has no English in it.

## Consequences
- A single typo in a core word of a read-only command now runs it ("batery" → battery) instead of asking. This is safe for read-only
  commands; the near-miss path is still covered by a typo in a non-core word.
- Frames of different intents must not share core words; `FrameAndGuardTest` enforces that, and that no shared wrapper is a core word.
- Measured on a fresh, frozen held-out set (round 2, 149 utterances, written before the pass and run once after it): 87.9% strict,
  6 wrong actions, of which 1 had a side effect (it opened the intended app with a mis-extracted name). Details in
  `docs/MILESTONE_PHASE1.md`. The same assistant wrote the grammar and both held-out sets, so this is an optimistic bound.

## Addendum (2026-12-07, after the round-2 measurement)
- **Launch particles.** "start spotify up" extracted the app name "spotify up". The open-app patterns in `en.json` now allow a trailing
  `[up|on]` after the app name, so the name is "spotify". This is grammar data, not Kotlin. ("now" and "please" were already trailing
  fillers.)
- **Acknowledgements.** A new hidden intent `acknowledge` ("ok", "okay", "alright", "got it", "thanks ok", ...) replies with a short
  acknowledgement from `en.json` instead of "Nothing is waiting for an answer". Its registry entry says
  `"answersConfirmationAs": "affirm"`, so while a yes/no confirmation is pending, "ok" still confirms. The engine reads that field; it has
  no list of words. "ok", "okay" and "alright" moved from the yes intent's aliases to this intent.
- Both fixes came from round-2 held-out misses, so round 2 is now tuning data (`en-seen-heldout2.tsv`, remaining misses marked
  `known:`). There is no current held-out set until a new one is written, preferably by someone other than the grammar's author.

