---
last_mapped_commit: 8f166358330a670586fcb32a073bb031d43a42db
last_mapped_at: 2026-11-25
---
# Codebase Structure

**Analysis Date:** 2026-11-25

## Directory Layout

```text
OpenTrack/
├── .github/workflows/             # GitHub Actions verification and release pipeline
├── .planning/codebase/            # Generated codebase mapping documents
├── app/                           # Single Android application module
│   ├── schemas/                   # Versioned exported Room database schemas
│   └── src/
│       ├── androidTest/           # Device/emulator integration tests
│       ├── main/
│       │   ├── java/dev/opentrack/app/  # Kotlin production source
│       │   └── res/               # Android resources, icons, theme values, backup XML
│       └── test/                  # JVM unit tests
├── artifacts/                     # Local release artifact output (generated)
├── gradle/wrapper/                # Gradle wrapper configuration and JAR
├── build.gradle.kts               # Root plugin declarations
├── settings.gradle.kts            # Single-module Gradle project settings
└── app/build.gradle.kts           # Android module configuration and dependencies
```

## Directory Purposes

**`app/src/main/java/dev/opentrack/app/`:**
- Purpose: Android application root and production Kotlin package tree.
- Contains: `OpenTrackApplication.kt`, `MainActivity.kt`, `OpenTrackApp.kt`, and layered application packages.
- Key files: `app/src/main/java/dev/opentrack/app/OpenTrackApplication.kt`, `app/src/main/java/dev/opentrack/app/MainActivity.kt`, `app/src/main/java/dev/opentrack/app/OpenTrackApp.kt`.

**`app/src/main/java/dev/opentrack/app/domain/`:**
- Purpose: Business model, validation, analytics, templates, and repository port.
- Contains: `model/`, `analytics/`, `template/`, and `repository/` packages.
- Key files: `app/src/main/java/dev/opentrack/app/domain/model/Models.kt`, `app/src/main/java/dev/opentrack/app/domain/model/Validation.kt`, `app/src/main/java/dev/opentrack/app/domain/repository/TrackerRepository.kt`.

**`app/src/main/java/dev/opentrack/app/data/`:**
- Purpose: Room persistence adapter, database schema definitions, entity/domain mapping, and file transfer codecs.
- Contains: `local/`, `mapper/`, `repository/`, `backup/`, and `export/` packages.
- Key files: `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDatabase.kt`, `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDao.kt`, `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt`.

**`app/src/main/java/dev/opentrack/app/presentation/`:**
- Purpose: ViewModel, navigation/app state, UI mapping, form logic, formatting, and presentation-side backup bridge.
- Contains: State records and pure mapping/reducer logic alongside `OpenTrackViewModel.kt`.
- Key files: `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt`, `app/src/main/java/dev/opentrack/app/presentation/AppPresentation.kt`, `app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt`.

**`app/src/main/java/dev/opentrack/app/ui/`:**
- Purpose: Compose rendering layer and UI-only types.
- Contains: `screen/`, `component/`, `chart/`, `model/`, and `theme/` packages.
- Key files: `app/src/main/java/dev/opentrack/app/ui/screen/DashboardScreen.kt`, `app/src/main/java/dev/opentrack/app/ui/component/SignalComponents.kt`, `app/src/main/java/dev/opentrack/app/ui/model/UiModels.kt`, `app/src/main/java/dev/opentrack/app/ui/theme/SignalTheme.kt`.

**`app/src/main/java/dev/opentrack/app/preferences/`:**
- Purpose: DataStore-backed user settings and their typed application representation.
- Contains: `AppPreferences.kt`.
- Key files: `app/src/main/java/dev/opentrack/app/preferences/AppPreferences.kt`.

**`app/src/main/java/dev/opentrack/app/usecase/`:**
- Purpose: Application behavior that coordinates a domain operation through the repository port.
- Contains: `TrackingActions.kt`.
- Key files: `app/src/main/java/dev/opentrack/app/usecase/TrackingActions.kt`.

**`app/src/main/res/`:**
- Purpose: Android resource bundle.
- Contains: drawable/mipmap launcher assets, values resources, and backup/data-extraction XML.
- Key files: `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/res/xml/backup_rules.xml`.

**`app/src/test/java/dev/opentrack/app/`:**
- Purpose: Fast JVM tests for domain, presentation logic, use cases, backup, and CSV export.
- Contains: package-mirrored test classes.
- Key files: `app/src/test/java/dev/opentrack/app/usecase/TrackingActionsTest.kt`, `app/src/test/java/dev/opentrack/app/presentation/UiModelMapperTest.kt`.

**`app/src/androidTest/java/dev/opentrack/app/`:**
- Purpose: Instrumented Room repository and migration tests.
- Contains: Android-device test classes.
- Key files: `app/src/androidTest/java/dev/opentrack/app/data/local/OpenTrackMigrationTest.kt`, `app/src/androidTest/java/dev/opentrack/app/data/repository/RoomTrackerRepositoryTest.kt`.

**`app/schemas/`:**
- Purpose: Room's committed, versioned schema exports for migration verification.
- Contains: database-version JSON files.
- Key files: `app/schemas/dev.opentrack.app.data.local.OpenTrackDatabase/3.json`.

## Key File Locations

**Entry Points:**
- `app/src/main/AndroidManifest.xml`: Declares the application class and launcher activity.
- `app/src/main/java/dev/opentrack/app/OpenTrackApplication.kt`: Constructs long-lived app dependencies.
- `app/src/main/java/dev/opentrack/app/MainActivity.kt`: Starts the activity and Compose content.
- `app/src/main/java/dev/opentrack/app/OpenTrackApp.kt`: Root composable and destination switch.

**Configuration:**
- `settings.gradle.kts`: Names the Gradle root project and includes `:app`.
- `build.gradle.kts`: Declares Android, Kotlin Compose, and KSP plugin versions.
- `app/build.gradle.kts`: Configures Android SDK levels, build variants, Room schema export, and dependencies.
- `gradle/wrapper/gradle-wrapper.properties`: Pins Gradle wrapper distribution.
- `.github/workflows/android.yml`: Runs Android CI, signed-release verification, and release publishing.

**Core Logic:**
- `app/src/main/java/dev/opentrack/app/domain/model/Models.kt`: Canonical domain records and enums.
- `app/src/main/java/dev/opentrack/app/domain/model/Validation.kt`: Domain invariants.
- `app/src/main/java/dev/opentrack/app/domain/analytics/TrackerAnalytics.kt`: Statistics and time-series computation.
- `app/src/main/java/dev/opentrack/app/usecase/TrackingActions.kt`: Quick-log/record/undo behavior.
- `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt`: Persistent data operations.
- `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt`: Application state coordination.

**Testing:**
- `app/src/test/java/dev/opentrack/app/`: JVM test source root.
- `app/src/androidTest/java/dev/opentrack/app/`: Instrumented test source root.
- `app/schemas/dev.opentrack.app.data.local.OpenTrackDatabase/`: Migration schema fixtures.

## Naming Conventions

**Files:**
- Use PascalCase Kotlin filenames matching their primary public type or cohesive top-level role: `OpenTrackViewModel.kt`, `RoomTrackerRepository.kt`, `TrackerAnalytics.kt`.
- Name Compose screen files with a `Screen` suffix in `app/src/main/java/dev/opentrack/app/ui/screen/`, for example `TrackerDetailScreen.kt` and `SettingsScreen.kt`.
- Name Compose reusable-control files by their visual family in `app/src/main/java/dev/opentrack/app/ui/component/`, for example `SignalComponents.kt` and `TrackerWidgetCard.kt`.
- Name Room-specific persistence files around their role: `Entities.kt`, `OpenTrackDao.kt`, `OpenTrackDatabase.kt`, and `OpenTrackConverters.kt` under `app/src/main/java/dev/opentrack/app/data/local/`.

**Directories:**
- Use lowercase, responsibility-oriented packages beneath `app/src/main/java/dev/opentrack/app/`: `data`, `domain`, `presentation`, `preferences`, `ui`, and `usecase`.
- Split a layer into lowercase technical subpackages only when it holds a distinct type of concern, as in `data/backup/`, `data/export/`, and `ui/chart/`.
- Mirror production packages under `app/src/test/java/dev/opentrack/app/` and `app/src/androidTest/java/dev/opentrack/app/`.

## Where to Add New Code

**New Feature:**
- Primary domain types/invariants: `app/src/main/java/dev/opentrack/app/domain/model/`.
- Persistence port: `app/src/main/java/dev/opentrack/app/domain/repository/TrackerRepository.kt`.
- Room implementation, mappings, DAO/schema: `app/src/main/java/dev/opentrack/app/data/repository/`, `app/src/main/java/dev/opentrack/app/data/mapper/`, and `app/src/main/java/dev/opentrack/app/data/local/`.
- State coordination: `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt` with UI mapping in `app/src/main/java/dev/opentrack/app/presentation/`.
- Visible Compose screen: `app/src/main/java/dev/opentrack/app/ui/screen/`, wired in `app/src/main/java/dev/opentrack/app/OpenTrackApp.kt`.
- Tests: matching package under `app/src/test/java/dev/opentrack/app/`; use `app/src/androidTest/java/dev/opentrack/app/` for Room/migration behavior.

**New Component/Module:**
- Reusable Compose component: `app/src/main/java/dev/opentrack/app/ui/component/`.
- Full destination/page: `app/src/main/java/dev/opentrack/app/ui/screen/`, a destination/state update in `app/src/main/java/dev/opentrack/app/presentation/AppPresentation.kt`, and routing in `app/src/main/java/dev/opentrack/app/OpenTrackApp.kt`.
- Visualization: `app/src/main/java/dev/opentrack/app/ui/chart/` with its display data shaped by `app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt`.

**Utilities:**
- Domain-generic computations: `app/src/main/java/dev/opentrack/app/domain/analytics/` or another focused domain package.
- Presentation formatting/reducers: `app/src/main/java/dev/opentrack/app/presentation/`.
- Persistence conversion helpers: `app/src/main/java/dev/opentrack/app/data/mapper/`.
- Export/import codecs: `app/src/main/java/dev/opentrack/app/data/export/` or `app/src/main/java/dev/opentrack/app/data/backup/`.
- Do not create a broad catch-all utility package; place helpers beside the layer they serve.

## Special Directories

**`app/build/`:**
- Purpose: Android Gradle Plugin generated outputs, intermediates, reports, and APKs.
- Generated: Yes.
- Committed: No.

**`artifacts/`:**
- Purpose: Local release-script output location.
- Generated: Yes.
- Committed: No.

**`app/schemas/`:**
- Purpose: Room schema history used by migration tests.
- Generated: Yes, by Room/KSP during schema export.
- Committed: Yes.

**`.gradle/` and `.kotlin/`:**
- Purpose: Local Gradle and Kotlin build caches.
- Generated: Yes.
- Committed: No.

**`.planning/codebase/`:**
- Purpose: Generated repository analysis used by planning and execution workflows.
- Generated: Yes.
- Committed: Repository policy determines this; preserve existing planning artifacts when updating a map.

---

*Structure analysis: 2026-11-25*
