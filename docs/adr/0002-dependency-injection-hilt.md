# ADR-0002: Dependency injection with Hilt

**Status:** accepted · **Date:** 2026-12-06

## Context
We need constructor injection for ViewModels, repositories and the engine, a replaceable graph for tests, and minimal hand-written glue.

## Decision
Use Hilt. `:core:domain` has no DI annotations (it takes constructor arguments), so it stays plain Kotlin. `:core:data` provides the
Android adapters (`DataModule`); `:app` provides the registry and engine (`EngineModule`). ViewModels use `@HiltViewModel` and receive
navigation arguments through `SavedStateHandle`.

## Alternatives
- **Manual DI** — fewer moving parts, but ViewModel factories and test wiring are repeated by hand.
- **Koin** — runtime resolution; errors surface at runtime instead of build time.

## Consequences
- Annotation processing adds build time and needs the Kotlin-metadata alignment described in ADR-0001.
- Unit tests do not use Hilt at all: they construct ViewModels with the in-memory fakes in `:core:testing`.
