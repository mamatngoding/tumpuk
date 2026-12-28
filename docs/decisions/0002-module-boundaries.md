# ADR 0002 — Module boundaries and data flow

**Status:** accepted · **Date:** 2026-12-27

## Context

AGENT.md section 4 requires a layered architecture where domain code never sees Compose, Android
framework classes, or SQL/Room entities — while also warning against premature module proliferation.

## Decision

Three Gradle modules, which is the minimum the AGP 9 toolchain forces plus one boundary that earns
its keep:

```text
androidApp/   Application, MainActivity, share-intent intake, DataStore, attachment IO, ZIP backup IO
ui/           Compose Multiplatform: design system, screens, view models, navigation, AppContainer
core/         Pure Kotlin: models, use cases, repository interfaces + Room implementations, backup logic
```

* `core` depends on Room and kotlinx.serialization only, never on Compose or the Android SDK. That is
  what lets `:core:jvmTest` run the real DAOs against an in-memory SQLite database.
* The Android application plugin cannot be combined with the KMP plugin under AGP 9, so the
  Android host had to be its own module regardless of architecture preference.
* `ui` holds every screen and view model; it reaches `core` through `AppContainer`, which is
  constructed once in `TumpukApplication`.
* Platform capabilities (opening URLs, sharing, clipboard, picking files) are `PlatformActions`
  lambdas provided through a `CompositionLocal`, so `ui` compiles for any target.

Data flow is unidirectional: Compose renders a `UiState` → emits events to a view model → calls a
use case (`CaptureItem`, `ItemActions`, `BulkActions`, `ItemLists`) → calls a repository interface →
`RoomItemRepository` → DAO. Screens never touch a DAO or a `SQLiteDatabase`.

## Consequences

* A new screen is a view model + a composable; no DI wiring beyond a `viewModelFactory`.
* Adding iOS means adding a new host module that builds an `AppContainer` — `ui` and `core` are
  already target-agnostic.
* `ui` cannot be unit-tested yet: it has no test source set (Compose UI tests need a device or
  Robolectric and the KMP-Compose test artifact). Behaviour is tested in `core` instead.
