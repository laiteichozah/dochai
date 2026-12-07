# ADR-0003: Navigation Compose with type-safe routes

**Status:** accepted · **Date:** 2026-12-06

## Decision
Navigation Compose 2.10 with `@Serializable` route classes (`AssistantDestination(conversationId, command)`, `HistoryDestination`, …).
Route property names double as `SavedStateHandle` keys, which is how `AssistantViewModel` receives "open this conversation" and
"try this command" without a shared singleton.

Top-level destinations (Assistant, History, Commands) are shown in a bottom bar on phones and a rail from 600 dp. The bar hides while the
keyboard is open. Settings, About and Diagnostics are pushed screens with Back.

## Consequences
- Opening a saved conversation or trying a command replaces the Assistant entry, so it gets a fresh ViewModel with the right arguments.
- Back from a pushed screen returns to the screen the user came from; Assistant state is not saved across tab switches because the
  conversation is persisted in History and the draft in `SavedStateHandle`.
- No Compose Destinations or other navigation library is added.
