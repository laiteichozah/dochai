# ADR-0005: No generative AI

**Status:** accepted · **Date:** 2026-12-06

## Context
Dochai is meant to be trusted with device actions, to run on modest hardware, and to work in languages with little training data.

## Decision
No generative or on-device language model is used for understanding or replying. Understanding is normalization + grammar + similarity
scoring over data files. Replies are templates with slots. The assistant never invents an answer: when it does not understand it says so
and offers the closest commands.

## Consequences
- Behavior is explainable and testable: the utterance corpus pins it down.
- Coverage grows only by adding grammar and vocabulary, by hand.
- Languages such as Mara can be supported by writing a locale file with real speaker review, without waiting for a model.
- Anything that cannot be answered offline (weather, news, search) gets an honest "I can't check that offline" with alternatives.
