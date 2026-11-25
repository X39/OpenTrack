---
last_mapped_commit: 8f166358330a670586fcb32a073bb031d43a42db
last_mapped_at: 2026-11-25
---
# Coding Conventions

**Analysis Date:** 2026-11-25

## Naming Patterns

**Files:**
- Use PascalCase Kotlin filenames named for their primary responsibility, for example `app/src/main/java/dev/opentrack/app/presentation/QuickLogLogic.kt`, `app/src/main/java/dev/opentrack/app/ui/screen/DashboardScreen.kt`, and `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDatabase.kt`.
- Name test files after the production subject with a `Test` suffix, for example `app/src/test/java/dev/opentrack/app/presentation/QuickLogLogicTest.kt` and `app/src/androidTest/java/dev/opentrack/app/data/local/OpenTrackMigrationTest.kt`.

**Functions:**
- Use lower camelCase for functions and properties. Give public operations verb-first names such as `saveTracker`, `observeEntries`, `prepareImport`, and `toggleWeekStart` in `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt`.
- Use Kotlin backticked sentence-style test names that express the behavior and condition, for example ``fun `tampered logical snapshot is rejected by checksum validation`()`` in `app/src/test/java/dev/opentrack/app/data/backup/LogicalBackupCodecTest.kt`.
- Keep file-local Compose helpers and mapping helpers `private`; examples include `private fun MainNavigationBar` in `app/src/main/java/dev/opentrack/app/OpenTrackApp.kt` and private extension mappers in `app/src/main/java/dev/opentrack/app/presentation/TrackerBuilder.kt`.

**Variables:**
- Use lower camelCase, meaningful domain names, and immutable `val` by default. Use `var` only for intentionally mutable local or Compose state, as in `app/src/main/java/dev/opentrack/app/OpenTrackApp.kt`.
- Use `UPPER_SNAKE_CASE` only for `const val`, including format and size limits in `app/src/main/java/dev/opentrack/app/data/backup/LogicalBackupCodec.kt`.

**Types:**
- Use PascalCase for classes, interfaces, objects, data classes, enums, and sealed interfaces. Model finite domain states with `enum class` or `sealed interface` in `app/src/main/java/dev/opentrack/app/domain/model/Models.kt`.
- Prefer immutable `data class` domain and UI state models. Mark Compose-facing state immutable where appropriate, as in `app/src/main/java/dev/opentrack/app/presentation/AppPresentation.kt`.

## Code Style

**Formatting:**
- No checked-in formatter configuration (`.editorconfig`, ktlint, or detekt configuration) is present. Match the existing Kotlin style in `app/src/main/java/`: four-space indentation, trailing commas in multiline argument/declaration lists, one import per line, and expression bodies for concise functions.
- Use multiline calls for domain construction and named arguments when several fields are supplied; see `TrackerDefinition` and `TrackerEntry` construction in `app/src/test/java/dev/opentrack/app/usecase/TrackingActionsTest.kt`.

**Linting:**
- Android lint is the configured static check. Run `:app:lintDebug`; the CI workflow `.github/workflows/android.yml` runs it with JVM tests and a debug build.
- No repository-local custom lint rules are detected. Do not assume ktlint, detekt, or a formatter task exists.

## Import Organization

**Order:**
1. Android and AndroidX imports.
2. Third-party imports such as `com.google.common.truth`.
3. Project imports under `dev.opentrack.app`.
4. Java/Kotlin standard-library imports.
5. Coroutine imports.
6. JUnit imports.

Use the closest established file as the tie-breaker: imports are grouped by blank lines, but strict alphabetization is not consistently enforced. See `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt` and `app/src/test/java/dev/opentrack/app/usecase/TrackingActionsTest.kt`.

**Path Aliases:**
- Not applicable. Kotlin code uses fully qualified package imports; no import aliases are detected in `app/src/main/java/` or test source sets.

## Error Handling

**Patterns:**
- Enforce invalid domain input with `require`, domain validators, and specific exceptions such as `DomainValidationException` in `app/src/main/java/dev/opentrack/app/domain/model/Validation.kt`.
- Use `runCatching { ... }.onSuccess { ... }.onFailure { ... }` around ViewModel coroutine work, translating failures to user-facing state/messages in `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt`.
- Return nullable values for expected absence (for example repository lookups in `app/src/main/java/dev/opentrack/app/domain/repository/TrackerRepository.kt`); do not use exceptions for ordinary missing records.

## Logging

**Framework:** No application logging framework or `android.util.Log` usage is detected in `app/src/main/java/`.

**Patterns:**
- Do not add routine console/log output as a convention. Surface actionable operation errors through ViewModel UI state, as in `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt`.

## Comments

**When to Comment:**
- Comment non-obvious compatibility, security, data-format, or platform constraints rather than restating code. Examples include the dependency-resolution comment in `app/build.gradle.kts` and CSV formula-injection comment in `app/src/main/java/dev/opentrack/app/data/export/Csv.kt`.

**JSDoc/TSDoc:**
- Not applicable. Kotlin KDoc is used sparingly for contracts and important implementation details, for example the backup format documentation in `app/src/main/java/dev/opentrack/app/data/backup/LogicalBackupCodec.kt`. Use KDoc for public behavior that is not clear from the type and name; avoid boilerplate documentation.

## Function Design

**Size:**
- Extract reusable transformations into private functions or extension functions, as in `app/src/main/java/dev/opentrack/app/presentation/QuickLogLogic.kt` and `app/src/main/java/dev/opentrack/app/data/mapper/EntityMappers.kt`.
- Compose screen files can contain a public screen and several private rendering helpers; follow the pattern in `app/src/main/java/dev/opentrack/app/ui/screen/QuickLogSheet.kt`.

**Parameters:**
- Prefer typed domain/UI models and callbacks over unstructured maps. Use named/default parameters for optional configuration, as in `app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt`.
- Inject time as `Clock` into time-dependent domain/presentation logic, enabling deterministic behavior; see `app/src/main/java/dev/opentrack/app/usecase/TrackingActions.kt`.

**Return Values:**
- Return immutable values, domain results, or `Flow` streams from lower layers. Use sealed result types for mutually exclusive outcomes, such as `QuickAddResult` in `app/src/main/java/dev/opentrack/app/usecase/TrackingActions.kt`.

## Module Design

**Exports:**
- Keep feature-facing classes/functions public only when another package needs them. Use `internal object` for presentation mapping utilities, as in `app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt`, and `private` for file-only helpers.
- Keep the repository interface in `app/src/main/java/dev/opentrack/app/domain/repository/TrackerRepository.kt` and its Room implementation in `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt`.

**Barrel Files:**
- Not used. Import directly from the defining Kotlin file/package; do not add barrel modules.

---

*Convention analysis: 2026-11-25*
