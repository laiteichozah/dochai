# ADR-0007: Engine decision thresholds

**Status:** accepted · **Date:** 2026-12-06

## Decision
| Score | Action |
|---|---|
| ≥ 0.85 | run the command |
| 0.60 – 0.85 | ask "Did you mean …?" with tappable choices |
| < 0.60 | "I didn't catch that", with the three closest example commands |
| top two within 0.04 | treat as ambiguous and ask, even above 0.85 |

Exact alias match scores 1.0; grammar patterns score their declared confidence (default 0.92); fuzzy matches are capped at 0.92.

## Caveat (honest)
The thresholds, pattern confidences and the typo-correction rules were tuned against the 333-row corpus in
`core/testing/src/main/resources/corpus/en-phase1.tsv`, which also serves as the regression test, where the engine scores 100%. That is a
tuning result, **not** a measure of accuracy on real users. A separate held-out set, written by people who did not tune the grammar, is
needed before any accuracy claim is made.
