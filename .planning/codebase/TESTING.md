---
last_mapped_commit: 8f166358330a670586fcb32a073bb031d43a42db
last_mapped_at: 2026-11-25
---
# Testing Patterns

**Analysis Date:** 2026-11-25

## Test Framework

**Runner:**
- JUnit 4.13.2 for JVM unit tests, configured in `app/build.gradle.kts`; tests live in `app/src/test/java/`.
- AndroidX JUnit runner 1.3.0 for instrumentation tests, with `AndroidJUnit4` in `app/src/androidTest/java/`.
- Android instrumentation runner: `androidx.test.runner.AndroidJUnitRunner` in `app/build.gradle.kts`.

**Assertion Library:**
- Google Truth 1.4.4 is the standard fluent assertion library in both test source sets. Use `com.google.common.truth.Truth.assertThat`, as in `app/src/test/java/dev/opentrack/app/domain/model/DomainValidatorTest.kt`.
- Use JUnit `assertThrows` for exception contracts and then Truth for message/type assertions, as in `app/src/test/java/dev/opentrack/app/data/backup/LogicalBackupCodecTest.kt`.

**Run Commands:**
```powershell
.\gradlew.bat :app:testDebugUnitTest          # Run JVM unit tests
.\gradlew.bat :app:connectedDebugAndroidTest  # Run device/emulator instrumentation tests
.\gradlew.bat :app:lintDebug                  # Run Android lint
```

The documented commands are in `README.md`. CI runs `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` and separately runs `:app:connectedDebugAndroidTest` in `.github/workflows/android.yml`. Watch mode and coverage commands are not configured.

## Test File Organization

**Location:**
- Keep JVM unit tests in a package-mirroring tree below `app/src/test/java/dev/opentrack/app/`, co-located by package rather than beside source files.
- Keep Android/device/database integration tests below `app/src/androidTest/java/dev/opentrack/app/`, also mirroring production packages.

**Naming:**
- Use `<Subject>Test.kt`, for example `app/src/test/java/dev/opentrack/app/presentation/TrackerBuilderLogicTest.kt` and `app/src/androidTest/java/dev/opentrack/app/data/repository/RoomTrackerRepositoryTest.kt`.

**Structure:**
```text
app/src/
├── main/java/dev/opentrack/app/<production package>/<Subject>.kt
├── test/java/dev/opentrack/app/<same package>/<Subject>Test.kt
└── androidTest/java/dev/opentrack/app/<same package>/<Subject>Test.kt
```

## Test Structure

**Suite Organization:**
```kotlin
class TrackingActionsTest {
    private val clock = Clock.fixed(Instant.parse("2026-08-19T08:30:00Z"), ZoneOffset.UTC)

    @Test
    fun timestampQuickAddRecordsImmediately() = runTest {
        val tracker = TrackerDefinition(name = "Coffee", kind = TrackerKind.TIMESTAMP)
        val repository = FakeRepository(listOf(tracker))

        val result = TrackingActions(repository, clock).quickAdd(tracker.id)

        assertThat(result).isInstanceOf(QuickAddResult.Recorded::class.java)
        assertThat(repository.entries.value).hasSize(1)
    }
}
```
This is the established pattern in `app/src/test/java/dev/opentrack/app/usecase/TrackingActionsTest.kt`.

**Patterns:**
- Arrange domain fixtures explicitly in each test; use fixed `Clock`/`Instant` values for deterministic time behavior, as in `app/src/test/java/dev/opentrack/app/presentation/QuickLogLogicTest.kt`.
- Make the action under test visually distinct from setup, then assert outcomes with Truth.
- For coroutine unit tests, use `kotlinx.coroutines.test.runTest`; it is used in `app/src/test/java/dev/opentrack/app/usecase/TrackingActionsTest.kt`.
- For Android resource/database setup, use JUnit `@Before`/`@After` to create and close state, as in `app/src/androidTest/java/dev/opentrack/app/data/repository/RoomTrackerRepositoryTest.kt`.

## Mocking

**Framework:** No mocking framework is configured or used.

**Patterns:**
```kotlin
private class FakeRepository(initialTrackers: List<TrackerDefinition>) : TrackerRepository {
    private val trackers = MutableStateFlow(initialTrackers)
    val entries = MutableStateFlow<List<TrackerEntry>>(emptyList())
    // Implement only behavior required by this suite.
}
```
Use a small handwritten fake behind `TrackerRepository` for use-case tests; the example is in `app/src/test/java/dev/opentrack/app/usecase/TrackingActionsTest.kt`.

**What to Mock:**
- Prefer fakes for repository boundaries and fixed `Clock` values for time.
- Use real in-memory Room for repository persistence behavior via `OpenTrackDatabase.inMemory` in `app/src/androidTest/java/dev/opentrack/app/data/repository/RoomTrackerRepositoryTest.kt`.

**What NOT to Mock:**
- Do not mock pure domain, presentation-reducer, mapper, CSV, or backup codec logic; construct real model fixtures and test their observable results, as in `app/src/test/java/dev/opentrack/app/data/export/TrackerCsvExporterTest.kt` and `app/src/test/java/dev/opentrack/app/data/backup/LogicalBackupCodecTest.kt`.

## Fixtures and Factories

**Test Data:**
```kotlin
val field = TrackerField(id = "weight-field", label = "Weight", kind = FieldKind.VALUE, unit = "kg")
val tracker = TrackerDefinition(id = "weight", name = "Weight", kind = TrackerKind.VALUE, fields = listOf(field))
val entry = TrackerEntry(trackerId = tracker.id, recordedAt = RecordedAt.Day(LocalDate.of(2026, 8, 19)))
```
Build compact, explicit domain fixtures inline, including stable IDs and dates. This pattern appears in `app/src/androidTest/java/dev/opentrack/app/data/repository/RoomTrackerRepositoryTest.kt`.

**Location:**
- No shared fixture/factory directory is present. Keep narrowly scoped fakes and helpers private in the test file, such as `FakeRepository` in `app/src/test/java/dev/opentrack/app/usecase/TrackingActionsTest.kt` and ZIP helper functions in `app/src/test/java/dev/opentrack/app/data/backup/LogicalBackupCodecTest.kt`.
- Use `StarterTemplates` from `app/src/main/java/dev/opentrack/app/domain/template/StarterTemplates.kt` when a complete valid tracker fixture reduces irrelevant setup.

## Coverage

**Requirements:** No coverage threshold or reporting plugin is configured in `app/build.gradle.kts` or `.github/workflows/android.yml`.

**View Coverage:**
```bash
# Not configured in this repository.
```

## Test Types

**Unit Tests:**
- JVM tests cover domain validation/analytics, presentation logic/mapping, use cases, CSV export, and logical-backup codec behavior in `app/src/test/java/dev/opentrack/app/`.
- Test behavior and boundary conditions, including validation failures and hostile backup input, rather than implementation details; see `app/src/test/java/dev/opentrack/app/data/backup/LogicalBackupCodecTest.kt`.

**Integration Tests:**
- Android instrumentation tests validate Room repository round trips and database migrations in `app/src/androidTest/java/dev/opentrack/app/data/repository/RoomTrackerRepositoryTest.kt` and `app/src/androidTest/java/dev/opentrack/app/data/local/OpenTrackMigrationTest.kt`.
- Run migration tests using `MigrationTestHelper`, explicitly seed the prior schema with SQL, call `runMigrationsAndValidate`, then query/assert persisted defaults.

**E2E Tests:**
- Not used. Compose UI test dependencies are declared in `app/build.gradle.kts`, but no Compose UI test source or Espresso interactions are present in `app/src/androidTest/java/`.

## Common Patterns

**Async Testing:**
```kotlin
@Test
fun counterQuickAddUsesConfiguredDelta() = runTest {
    val result = TrackingActions(repository, clock).quickAdd(tracker.id)
    assertThat(result).isInstanceOf(QuickAddResult.Recorded::class.java)
}
```
Use `runTest` for coroutine code on the JVM, as in `app/src/test/java/dev/opentrack/app/usecase/TrackingActionsTest.kt`. Existing instrumentation tests use `runBlocking` inside `@Test` methods in `app/src/androidTest/java/dev/opentrack/app/data/repository/RoomTrackerRepositoryTest.kt`.

**Error Testing:**
```kotlin
val error = assertThrows(BackupValidationException::class.java) {
    LogicalBackupCodec.read(ByteArrayInputStream(tampered))
}
assertThat(error).hasMessageThat().contains("checksum")
```
Assert both the exception category and meaningful message where the contract exposes it; this pattern is established in `app/src/test/java/dev/opentrack/app/data/backup/LogicalBackupCodecTest.kt`.

---

*Testing analysis: 2026-11-25*
