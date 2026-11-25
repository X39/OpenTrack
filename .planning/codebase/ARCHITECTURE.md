---
last_mapped_commit: 8f166358330a670586fcb32a073bb031d43a42db
last_mapped_at: 2026-11-25
---
<!-- refreshed: 2026-11-25 -->
# Architecture

**Analysis Date:** 2026-11-25

## System Overview

```text
┌───────────────────────────────────────────────────────────────────┐
│                    Android / Compose application                  │
│ `MainActivity.kt`, `OpenTrackApp.kt`, `ui/screen/`                 │
└───────────────────────────────┬───────────────────────────────────┘
                                │ user callbacks and immutable state
                                ▼
┌───────────────────────────────────────────────────────────────────┐
│                 Presentation and application state                 │
│ `presentation/OpenTrackViewModel.kt`, `presentation/UiModelMapper.kt`│
└───────┬────────────────────────────┬───────────────────────────────┘
        │                            │
        ▼                            ▼
┌───────────────────────┐   ┌──────────────────────────────────────┐
│ Domain and use cases  │   │ Persistence adapters                  │
│ `domain/`, `usecase/` │   │ `data/repository/`, `data/mapper/`    │
└───────────┬───────────┘   └──────────────────┬───────────────────┘
            │                                  │
            └──────────────────┬───────────────┘
                               ▼
┌───────────────────────────────────────────────────────────────────┐
│       Device-local state: Room SQLite and DataStore preferences    │
│ `data/local/`, `preferences/AppPreferences.kt`                     │
└───────────────────────────────────────────────────────────────────┘
```

## Component Responsibilities

| Component | Responsibility | File |
|-----------|----------------|------|
| Application composition root | Lazily constructs the database, repository, preferences, and use case container. | `app/src/main/java/dev/opentrack/app/OpenTrackApplication.kt` |
| Android activity | Creates the ViewModel, owns document-picker activity results, and starts the Compose tree. | `app/src/main/java/dev/opentrack/app/MainActivity.kt` |
| Compose root | Routes `AppUiState` to screens and maps UI events to ViewModel callbacks. | `app/src/main/java/dev/opentrack/app/OpenTrackApp.kt` |
| ViewModel | Combines repository and preference flows with transient interaction state; performs UI-initiated mutations. | `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt` |
| Presentation mappers | Converts domain snapshots into immutable display and form models. | `app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt`, `app/src/main/java/dev/opentrack/app/presentation/TrackerBuilder.kt`, `app/src/main/java/dev/opentrack/app/presentation/QuickLogLogic.kt` |
| Domain | Defines trackers, entries, dashboards, validation, templates, and analytics without Android persistence dependencies. | `app/src/main/java/dev/opentrack/app/domain/` |
| Repository port | Defines the operations and observable data consumed above the data layer. | `app/src/main/java/dev/opentrack/app/domain/repository/TrackerRepository.kt` |
| Repository adapter | Implements the repository port, orchestrates Room transactions, applies domain validation, and maps entities. | `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt` |
| Local data | Defines Room entities, DAO queries, converters, database migrations, and entity/domain mapping. | `app/src/main/java/dev/opentrack/app/data/local/`, `app/src/main/java/dev/opentrack/app/data/mapper/EntityMappers.kt` |

## Pattern Overview

**Overall:** Local-first layered MVVM with repository ports/adapters, unidirectional Compose state, and manual dependency composition.

**Key Characteristics:**
- Keep composables in `app/src/main/java/dev/opentrack/app/ui/` render-focused; they receive UI models and callbacks instead of repositories or DAOs.
- Keep `OpenTrackViewModel` as the presentation coordinator: it derives `AppUiState` by combining flows and sends writes through `TrackerRepository`, `TrackingActions`, and `AppPreferences`.
- Keep domain rules in `app/src/main/java/dev/opentrack/app/domain/` and use the `TrackerRepository` interface from `app/src/main/java/dev/opentrack/app/domain/repository/TrackerRepository.kt` at layer boundaries.
- Use entity mappings in `app/src/main/java/dev/opentrack/app/data/mapper/EntityMappers.kt`; do not expose Room entity types to presentation or UI code.

## Layers

**Application and composition:**
- Purpose: Establish Android lifecycle entry points and construct app dependencies.
- Location: `app/src/main/java/dev/opentrack/app/OpenTrackApplication.kt`, `app/src/main/java/dev/opentrack/app/MainActivity.kt`.
- Contains: `Application`, activity-result launchers, `OpenTrackContainer`, and ViewModel factory setup.
- Depends on: AndroidX activity/lifecycle, `OpenTrackDatabase`, `RoomTrackerRepository`, `AppPreferences`, and `TrackingActions`.
- Used by: Android framework through `app/src/main/AndroidManifest.xml`.

**UI:**
- Purpose: Render screens, reusable controls, charts, and Material theme from immutable UI state.
- Location: `app/src/main/java/dev/opentrack/app/OpenTrackApp.kt` and `app/src/main/java/dev/opentrack/app/ui/`.
- Contains: screen composables in `ui/screen/`, shared composables in `ui/component/`, chart renderers in `ui/chart/`, UI-only types in `ui/model/`, and theming in `ui/theme/`.
- Depends on: Compose, `OpenTrackViewModel`, `presentation/AppPresentation.kt`, and `ui/model/` only through UI-facing types.
- Used by: `MainActivity` through `OpenTrackApp`.

**Presentation:**
- Purpose: Own navigation/interactions, assemble reactive application state, and map domain data to display models.
- Location: `app/src/main/java/dev/opentrack/app/presentation/`.
- Contains: `OpenTrackViewModel`, state/destination types, UI mappers, builder/quick-log reducers, formatting, and backup-transfer bridge.
- Depends on: `domain/`, `preferences/`, `usecase/`, Kotlin coroutines/Flow, and UI-model/theme types.
- Used by: `OpenTrackApp.kt` and `MainActivity.kt`.

**Domain and use case:**
- Purpose: Represent tracker data, enforce data invariants, calculate analytics, supply starter templates, and implement quick-add behavior.
- Location: `app/src/main/java/dev/opentrack/app/domain/` and `app/src/main/java/dev/opentrack/app/usecase/`.
- Contains: domain data classes/enums in `domain/model/`, `DomainValidator`, `TrackerAnalytics`, `StarterTemplates`, repository interface, and `TrackingActions`.
- Depends on: Kotlin/JDK types; `TrackingActions` depends only on the repository port.
- Used by: presentation and data adapter layers.

**Data and preferences:**
- Purpose: Persist and observe local application data, import/export logical snapshots, and retain user preferences.
- Location: `app/src/main/java/dev/opentrack/app/data/` and `app/src/main/java/dev/opentrack/app/preferences/AppPreferences.kt`.
- Contains: Room schema/DAO/database, entity mappers, `RoomTrackerRepository`, CSV exporter, logical backup codec, and DataStore preferences.
- Depends on: Room, DataStore, and domain types.
- Used by: the application container and presentation layer through abstractions.

## Data Flow

### Primary Request Path

1. `MainActivity.onCreate` creates `OpenTrackViewModel` from the application container and calls `OpenTrackApp` (`app/src/main/java/dev/opentrack/app/MainActivity.kt:49`).
2. `OpenTrackApp` collects `viewModel.state` with lifecycle awareness and dispatches screen events to ViewModel methods (`app/src/main/java/dev/opentrack/app/OpenTrackApp.kt:65`).
3. `OpenTrackViewModel` combines repository flows, preference flow, and interaction state into `AppUiState` (`app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt:72`).
4. A mutation invokes `TrackingActions` or `TrackerRepository`; `RoomTrackerRepository` validates data and writes mapped entities in Room transactions (`app/src/main/java/dev/opentrack/app/usecase/TrackingActions.kt:29`, `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt:129`).
5. Room DAO flows feed the repository, which causes the ViewModel's combined state and Compose UI to refresh (`app/src/main/java/dev/opentrack/app/data/local/OpenTrackDao.kt`, `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt:72`).

### Backup and export Flow

1. `MainActivity` requests a user-selected document through Android activity-result contracts (`app/src/main/java/dev/opentrack/app/MainActivity.kt:20`).
2. `OpenTrackViewModel` reads a repository snapshot and delegates logical archive encoding/decoding through `BackupTransfer` (`app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt:461`, `app/src/main/java/dev/opentrack/app/presentation/BackupTransfer.kt`).
3. `LogicalBackupCodec` validates and reads/writes versioned ZIP snapshot content; restored data is replaced only via `TrackerRepository.replaceAll` (`app/src/main/java/dev/opentrack/app/data/backup/LogicalBackupCodec.kt`, `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt:190`).

**State Management:**
- Persistent application data is exposed as Room `Flow`s from `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDao.kt`.
- Preferences are exposed as a DataStore `Flow<UserPreferences>` by `app/src/main/java/dev/opentrack/app/preferences/AppPreferences.kt`.
- Presentation-local navigation, drafts, messages, and import state live in a private `MutableStateFlow<InteractionState>` in `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt`.
- The public source for Compose is a single `StateFlow<AppUiState>` derived with `combine(...).stateIn(...)` in `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt`.

## Key Abstractions

**TrackerRepository:**
- Purpose: Stable persistence boundary for tracker definitions, entries, dashboards, snapshots, and replacement operations.
- Examples: `app/src/main/java/dev/opentrack/app/domain/repository/TrackerRepository.kt`, `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt`.
- Pattern: Domain-defined interface with Room-backed adapter.

**Domain model and validation:**
- Purpose: Define the canonical business data shape and invariants independently of Room or Compose.
- Examples: `app/src/main/java/dev/opentrack/app/domain/model/Models.kt`, `app/src/main/java/dev/opentrack/app/domain/model/Validation.kt`.
- Pattern: Immutable Kotlin data/sealed types with centralized validator.

**UI model mapping:**
- Purpose: Prevent display formatting, navigation state, and editable UI drafts from leaking into domain models.
- Examples: `app/src/main/java/dev/opentrack/app/ui/model/UiModels.kt`, `app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt`, `app/src/main/java/dev/opentrack/app/presentation/AppPresentation.kt`.
- Pattern: Presentation mapping functions plus immutable UI state records.

## Entry Points

**Android application:**
- Location: `app/src/main/AndroidManifest.xml`.
- Triggers: Android process and launcher activity creation.
- Responsibilities: Declares `OpenTrackApplication` and `MainActivity`.

**Dependency composition:**
- Location: `app/src/main/java/dev/opentrack/app/OpenTrackApplication.kt`.
- Triggers: First access to `OpenTrackApplication.container`.
- Responsibilities: Creates the singleton Room database, repository adapter, DataStore wrapper, and `TrackingActions` instance.

**Compose application root:**
- Location: `app/src/main/java/dev/opentrack/app/OpenTrackApp.kt`.
- Triggers: `MainActivity.setContent`.
- Responsibilities: Selects onboarding/navigation destinations, renders dialogs/sheets, and connects callback actions.

## Architectural Constraints

- **Threading:** UI state and mutations run in `viewModelScope`; I/O-bound backup/import/export operations switch to `Dispatchers.IO` in `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt`.
- **Global state:** `OpenTrackDatabase` has a process-local, volatile singleton constructed by `OpenTrackDatabase.get` in `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDatabase.kt`; `OpenTrackApplication.container` is a lazy application-scoped container in `app/src/main/java/dev/opentrack/app/OpenTrackApplication.kt`.
- **Circular imports:** No circular production-package dependency is indicated by the static import graph; preserve the existing direction of UI → presentation → domain/repository interface and data → domain.
- **Persistence ownership:** Room entity schema changes require database version/migration updates in `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDatabase.kt` and exported schema updates in `app/schemas/`.
- **Local-first boundary:** The manifest has no network permission and user data is persisted device-locally through Room/DataStore (`app/src/main/AndroidManifest.xml`, `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDatabase.kt`).

## Anti-Patterns

### Bypassing the repository boundary

**What happens:** UI or presentation code accesses `OpenTrackDao`, Room entities, or `OpenTrackDatabase` directly.
**Why it's wrong:** It couples rendering/state orchestration to the database schema and bypasses mapping, validation, and transactions in `RoomTrackerRepository`.
**Do this instead:** Add an operation to `app/src/main/java/dev/opentrack/app/domain/repository/TrackerRepository.kt` and implement it in `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt` using `app/src/main/java/dev/opentrack/app/data/mapper/EntityMappers.kt`.

### Storing screen-specific state in domain records

**What happens:** Navigation, selection, editor drafts, messages, or screen formatting are added to `TrackerDefinition`, `TrackerEntry`, or other types in `domain/model/`.
**Why it's wrong:** It pollutes the canonical persistent model with transient UI concerns and makes validation/storage changes unnecessarily broad.
**Do this instead:** Put interaction state in `app/src/main/java/dev/opentrack/app/presentation/AppPresentation.kt` or `OpenTrackViewModel.kt`; put rendered shapes in `app/src/main/java/dev/opentrack/app/ui/model/UiModels.kt` and map in `UiModelMapper.kt`.

## Error Handling

**Strategy:** Validate before persistence, expose operation outcomes as ViewModel message state, and contain external document I/O failures at the activity/ViewModel boundary.

**Patterns:**
- `DomainValidator` rejects malformed trackers, entries, dashboards, and backup snapshots in `app/src/main/java/dev/opentrack/app/domain/model/Validation.kt`.
- Repository writes use `RoomDatabase.withTransaction` for multi-entity consistency in `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt`.
- Backup decoding wraps malformed archive failures as `BackupValidationException` in `app/src/main/java/dev/opentrack/app/data/backup/LogicalBackupCodec.kt`.
- `MainActivity` uses `runCatching` around document streams and reports failures through `OpenTrackViewModel.reportTransferError` (`app/src/main/java/dev/opentrack/app/MainActivity.kt`).

## Cross-Cutting Concerns

**Logging:** No dedicated application logging abstraction is present in `app/src/main/java/`.

**Validation:** Domain validation is centralized in `app/src/main/java/dev/opentrack/app/domain/model/Validation.kt`; backup parsing repeats bounds and integrity checks in `app/src/main/java/dev/opentrack/app/data/backup/LogicalBackupCodec.kt`.

**Authentication:** Not applicable; `app/src/main/AndroidManifest.xml` declares no account/authentication component and the app stores data locally.

---

*Architecture analysis: 2026-11-25*
