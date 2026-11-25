---
last_mapped_commit: 8f166358330a670586fcb32a073bb031d43a42db
last_mapped_at: 2026-11-25
---
# Codebase Concerns

**Analysis Date:** 2026-11-25

## Tech Debt

**Large presentation and UI modules:**
- Issue: Screen rendering, interaction wiring, and local presentation policy are concentrated in very large Kotlin files instead of smaller feature-focused composables and state adapters.
- Files: `app/src/main/java/dev/opentrack/app/ui/screen/TrackerBuilderScreen.kt`, `app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt`, `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt`, `app/src/main/java/dev/opentrack/app/presentation/TrackerBuilder.kt`, `app/src/main/java/dev/opentrack/app/ui/chart/SignalCharts.kt`.
- Impact: Changes to builder flows, dashboard projections, or charts have a broad review surface and a higher regression risk; the modules exceed 600 lines, with `TrackerBuilderScreen.kt` exceeding 1,000 lines.
- Fix approach: Extract independently testable renderer/model sections and action groups into narrowly scoped files, retaining `OpenTrackViewModel.kt` as the state coordinator and covering extracted behavior before structural changes.

**Repository reassembly duplicates whole-table flow work:**
- Issue: `RoomTrackerRepository.definitionFlow()` combines six full-table observable queries, while entry observation combines entry/value results with that definition flow for every relevant invalidation.
- Files: `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt`, `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDao.kt`.
- Impact: The current approach is straightforward and correct for small datasets, but every data update can re-query and reassemble broad collections, increasing CPU, allocation, and main-view model update work as historical entries grow.
- Fix approach: Introduce purpose-specific projections and ID-scoped joins/paging for history and detail views; benchmark with representative large local datasets before changing flow topology.

**Dependency resolution workaround:**
- Issue: The module forcibly pins three kotlinx-serialization artifacts because Room and SavedState constraints conflict.
- Files: `app/build.gradle.kts`.
- Impact: A global force can conceal incompatible transitive requirements and makes AndroidX/Room upgrades sensitive to dependency-resolution changes.
- Fix approach: Re-evaluate the forced versions whenever Room, SavedState, Kotlin, or Android Gradle Plugin versions change; remove the force when upstream constraints converge, with migration instrumentation tests as the acceptance gate.

## Known Bugs

**No confirmed runtime defects from static inspection:**
- Symptoms: Not applicable; static inspection alone cannot establish a user-visible defect.
- Files: `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt`, `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt`.
- Trigger: Not applicable.
- Workaround: Preserve the existing backup/export path and validate changes with unit, instrumentation, and UI tests.

## Security Considerations

**System backup includes the complete local dataset:**
- Risk: Application database, shared preferences, and DataStore contents are opted into cloud backup and device transfer. Tracker history may contain personal or sensitive information depending on how a user configures trackers.
- Files: `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml`, `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDatabase.kt`.
- Current mitigation: The app has no exported components beyond its launcher activity in `app/src/main/AndroidManifest.xml`; logical export is user initiated through `app/src/main/java/dev/opentrack/app/MainActivity.kt` and imported data is validated before replacement in `app/src/main/java/dev/opentrack/app/data/backup/LogicalBackupCodec.kt`.
- Recommendations: Make cloud-backup inclusion an explicit product/privacy decision; document it in-app and, if the product requires local-only data, exclude the database/preferences/DataStore domains or provide an opt-in setting. Do not add sensitive values to logs or error messages.

**Unencrypted database at rest:**
- Risk: `OpenTrackDatabase` is constructed with standard Room storage and no database encryption configuration is present. Device compromise or a separately accessible backup can expose plaintext tracker data.
- Files: `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDatabase.kt`, `app/src/main/AndroidManifest.xml`.
- Current mitigation: Android sandboxing applies; the manifest exposes only `MainActivity` as a launcher activity.
- Recommendations: Determine whether the data classification warrants at-rest encryption; if it does, design key lifecycle, migration, backup compatibility, and recovery before adopting an encrypted Room-compatible storage layer.

**Backup import attack surface is bounded, but limits are high for constrained devices:**
- Risk: Imported ZIP content can cause up to 64 MiB archive processing, 32 MiB snapshot allocation, strings up to 4 MiB, and collections up to 1,000,000 elements. The code verifies path, duplicate entry, entry size, archive size, checksum, version, and domain validity, so this is a resource-exhaustion risk rather than an unchecked archive-path issue.
- Files: `app/src/main/java/dev/opentrack/app/data/backup/LogicalBackupCodec.kt`, `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt`.
- Current mitigation: `LogicalBackupCodec.read()` enforces archive/entry limits, rejects unsafe ZIP paths, and validates the decoded snapshot; parsing runs on `Dispatchers.IO` from `OpenTrackViewModel.prepareImport()`.
- Recommendations: Set limits from measured mobile memory budgets, cap aggregate decoded objects as well as individual lists, and add tests at all limit boundaries. Keep parsing off the UI thread and preserve the existing validation order.

**Spreadsheet formula injection is deliberately mitigated:**
- Risk: User-authored tracker names, fields, and notes are exported to CSV and may be opened by spreadsheet software.
- Files: `app/src/main/java/dev/opentrack/app/data/export/TrackerCsvExporter.kt`, `app/src/test/java/dev/opentrack/app/data/export/TrackerCsvExporterTest.kt`.
- Current mitigation: The exporter test asserts spreadsheet-safe handling for formula-shaped user text while retaining negative numeric values.
- Recommendations: Retain this escaping behavior whenever export formatting changes; add cases for all spreadsheet formula prefixes and verify exported files in supported spreadsheet applications.

## Performance Bottlenecks

**History and dashboard state use full in-memory collections:**
- Problem: DAO observation exposes all entries and all entry values for general history/dashboard state; repository assembly materializes these into domain objects before UI mapping.
- Files: `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDao.kt`, `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt`, `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt`, `app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt`.
- Cause: Queries such as `observeEntries()` and `observeEntryValues()` have no page/window limit, and combined flows reassemble domain data across layers.
- Improvement path: Add range- and tracker-filtered projections for screens that need them, page history, and profile with real large datasets before introducing caches.

**Backup creation buffers a complete logical snapshot:**
- Problem: Backup creation serializes the whole snapshot to a `ByteArrayOutputStream` before ZIP writing and additionally constructs per-tracker CSV byte arrays.
- Files: `app/src/main/java/dev/opentrack/app/data/backup/LogicalBackupCodec.kt`, `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt`.
- Cause: `LogicalBackupCodec.write()` builds `snapshotBytes` and each CSV fully in memory; `RoomTrackerRepository.snapshot()` loads all stored rows in one transaction.
- Improvement path: Keep current bounded behavior for supported dataset sizes, then evaluate streaming serialization/CSV writing with an explicit compatibility format and tests if large backups become a product requirement.

## Fragile Areas

**Destructive restore transition:**
- Files: `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt`, `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt`, `app/src/main/java/dev/opentrack/app/OpenTrackApp.kt`.
- Why fragile: The UI correctly confirms that restore replaces all data, and `replaceAll()` performs clear-and-insert operations inside a Room transaction. Import state is retained only in the ViewModel field `pendingImportSnapshot`; lifecycle interruption before confirmation discards the preview, while a database/migration change must preserve transaction atomicity.
- Safe modification: Keep import parsing/validation separate from mutation, retain the explicit confirmation UI, and ensure any new restore steps remain inside a single database transaction with rollback tests.
- Test coverage: Logical format validation is covered in `app/src/test/java/dev/opentrack/app/data/backup/LogicalBackupCodecTest.kt` and repository replacement is covered in `app/src/androidTest/java/dev/opentrack/app/data/repository/RoomTrackerRepositoryTest.kt`; no UI automation covers the preview/cancel/confirm lifecycle.

**Manual database migrations and serialized backup versions:**
- Files: `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDatabase.kt`, `app/schemas/dev.opentrack.app.data.local.OpenTrackDatabase/1.json`, `app/schemas/dev.opentrack.app.data.local.OpenTrackDatabase/2.json`, `app/schemas/dev.opentrack.app.data.local.OpenTrackDatabase/3.json`, `app/src/main/java/dev/opentrack/app/data/backup/LogicalBackupCodec.kt`.
- Why fragile: Persistent schema version, SQL migrations, exported schemas, logical backup format version, reader compatibility branches, and domain validation must advance in lockstep.
- Safe modification: For each schema or domain-storage change, add the Room migration, export/update the schema artifact, add instrumentation migration coverage from every supported version, and create a backward-compatible logical backup fixture/test before raising the format version.
- Test coverage: Migrations `1→2` and `2→3` are instrumented in `app/src/androidTest/java/dev/opentrack/app/data/local/OpenTrackMigrationTest.kt`; there is no static evidence of automated release-upgrade testing from a signed installed predecessor.

## Scaling Limits

**Local history collection and analytics:**
- Current capacity: `LogicalBackupCodec` allows a 64 MiB archive, 32 MiB logical snapshot, 10,000 ZIP entries, 1,000,000 decoded collection elements, and 4 MiB strings.
- Limit: UI/repository paths in `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDao.kt` load broad tables without pagination, so practical capacity is device-memory and recomposition dependent rather than a tested product threshold.
- Scaling path: Define supported tracker/entry counts, introduce paged/range-based queries and aggregation queries, then validate storage, dashboard, history, and backup behavior at those thresholds.

## Dependencies at Risk

**AndroidX/Room serialization compatibility coupling:**
- Risk: A documented runtime serializer mismatch is resolved with forced dependency versions rather than a version catalog or upstream alignment.
- Impact: Upgrading any linked AndroidX/Room/Kotlin dependency can cause build resolution drift or runtime migration failures.
- Migration plan: Track compatibility in `app/build.gradle.kts`, run instrumentation migration tests after dependency changes, and replace the force with compatible declared versions when feasible.

## Missing Critical Features

**Automated UI-level regression coverage:**
- Problem: Compose UI test dependencies are declared, but static inspection finds no Compose/UI test source exercising navigation, destructive entry deletion, backup confirmation, form editing, or accessibility semantics.
- Blocks: Safe refactoring of `app/src/main/java/dev/opentrack/app/OpenTrackApp.kt` and `app/src/main/java/dev/opentrack/app/ui/screen/` relies on manual verification.

**Recovery option after replacing data:**
- Problem: Restore is deliberately replace-all and uses a confirmation dialog, but no automatic pre-restore snapshot or post-restore undo capability is implemented.
- Blocks: A user who confirms an unintended but valid backup replacement must rely on a separately exported backup.

## Test Coverage Gaps

**Compose screens and navigation:**
- What's not tested: Navigation destinations, screen event wiring, snackbar/undo behavior, import confirmation/cancellation, and destructive-delete confirmation.
- Files: `app/src/main/java/dev/opentrack/app/OpenTrackApp.kt`, `app/src/main/java/dev/opentrack/app/ui/screen/TrackerBuilderScreen.kt`, `app/src/main/java/dev/opentrack/app/ui/screen/QuickLogSheet.kt`, `app/src/main/java/dev/opentrack/app/ui/screen/SettingsScreen.kt`.
- Risk: UI state can be correctly computed in unit tests while user actions are disconnected, inaccessible, or incorrectly sequenced in the rendered application.
- Priority: High.

**ViewModel concurrency and lifecycle state:**
- What's not tested: Concurrent dashboard edits, state restoration around pending backup imports, transfer progress/error transitions, and cancellation/lifecycle interruption behavior.
- Files: `app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt`, `app/src/main/java/dev/opentrack/app/presentation/BackupTransfer.kt`.
- Risk: Asynchronous UI operations can regress without being covered by logic-only tests.
- Priority: High.

**Large-data performance and limit boundaries:**
- What's not tested: Repository/UI responsiveness with large entry/value tables and backup decoding exactly at archive, string, collection, and aggregate-memory limits.
- Files: `app/src/main/java/dev/opentrack/app/data/local/OpenTrackDao.kt`, `app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt`, `app/src/main/java/dev/opentrack/app/data/backup/LogicalBackupCodec.kt`.
- Risk: Valid, user-controlled historical data can cause slow views or memory pressure that unit-scale fixtures do not reveal.
- Priority: Medium.

---

*Concerns audit: 2026-11-25*
