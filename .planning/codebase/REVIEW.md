---
status: resolved
scope: repository
reviewed_commit: 0245c53847c39b84ebd8750dd19147314ca18dd9
source_commit: 8f166358330a670586fcb32a073bb031d43a42db
reviewed: 2026-12-03
depth: deep
files_reviewed: 79
findings:
  critical: 5
  warning: 18
  info: 1
  total: 24
  resolved: 24
---

# OpenTrack code review

The original review found 24 issues. All 50 JVM tests present at the reviewed revision passed. The findings below describe that revision.

## Fixes in the working tree

| Findings | Behavior after the fix |
| --- | --- |
| CR-01, CR-05 | The editor and preset builder use the field or choice unit. Editing a note preserves duration to the stored millisecond. Stepping from an hours-and-minutes value or partial input is safe. |
| CR-02, WR-03 | Editing an existing entry retains archived answers and selections. Editing a tracker preserves preset identities, sibling presets, notes and timestamp modes. |
| CR-03, CR-04 | Undo applies only to the recording named by its snackbar. A tracker draft retains its identity across retries and accepts one Save at a time. |
| WR-01, WR-02 | Backup export enforces the restore limits while writing. CSV duration payloads label the exported seconds correctly. |
| WR-04–WR-08, WR-11 | History checks date bounds once per row. Finite periods end today. Counter bars use the closing balance, calendars count all displayed days, and workout statistics omit aggregates across different exercises. The Entries tab includes the full tracker history. |
| WR-09, WR-10, WR-12 | Pinning reuses saved widgets. An empty dashboard stays empty after opting out or renaming the tracker. System and toolbar Back both preserve drafts through earlier steps. |
| WR-13–WR-16 | Counter inputs validate the visible text. Optional group answers can be cleared. Compact calendars fit seven weekdays per row. Detail charts support keyboard and accessibility actions to select and announce points. |
| WR-17, WR-18, IN-01 | Partial signing-key restores stop the release build. Tagged builds check published version codes and queue publication. About opens the license on the default branch. |

### Verification after the fixes

All 77 JVM tests passed with zero skipped. All 24 instrumented tests passed on Android 15 (API 35), including an end-to-end edit of an eight-hour Sleep entry and a Room round trip that preserves an archived group answer. Both debug APKs built. Android lint reported zero errors, 17 warnings and one hint. [Sleep edit test](../../app/src/androidTest/java/dev/opentrack/app/ui/screen/SleepHistoryEditTest.kt) · [Room tests](../../app/src/androidTest/java/dev/opentrack/app/data/repository/RoomTrackerRepositoryTest.kt) · [ViewModel regression tests](../../app/src/androidTest/java/dev/opentrack/app/presentation/OpenTrackViewModelRegressionTest.kt)

The release regression scripts passed all four signing-file configurations and six version-code scenarios using local fixtures. [Signing tests](../../scripts/Test-ManagedSigning.Tests.ps1) · [Version-code tests](../../scripts/test-release-version-code.sh)

## High priority

### CR-01 · Editing a duration changes the recorded amount

A note-only edit on the Sleep template displayed `480 hours` for an eight-hour entry. The save path accepted it and returned `PT480H`. Quick Log always formats stored durations in minutes, then parses them using the configured field or choice unit. The preset editor also converts to whole minutes. Format and parse using the same unit and preserve sub-minute precision. [QuickLogLogic.kt L445](../../app/src/main/java/dev/opentrack/app/presentation/QuickLogLogic.kt#L445) · [TrackerBuilder.kt L635](../../app/src/main/java/dev/opentrack/app/presentation/TrackerBuilder.kt#L635)

### CR-02 · Editing an old group entry erases archived answers

After a group field is removed, Room keeps it for history. Editing only the note on an older entry produced a valid save map with one of its two original answers. Room deletes all previous values before inserting that map, permanently dropping the archived answer from future exports. Merge archived answers from the original entry when updating it. Preserve an archived selection on an active choice field as well. [QuickLogLogic.kt L223](../../app/src/main/java/dev/opentrack/app/presentation/QuickLogLogic.kt#L223) · [RoomTrackerRepository.kt L161](../../app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt#L161)

### CR-03 · Undo on a deletion message can delete a second entry

One-tap log entry A, switch to History before dismissing its snackbar, then delete entry B. Navigation clears the message and retains A’s undo ID. The “Entry deleted” message inherits that ID, so pressing Undo deletes A and leaves B deleted. Store the action and target with the message that created them and discard them together. [OpenTrackViewModel.kt L287](../../app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt#L287) · [OpenTrackApp.kt L87](../../app/src/main/java/dev/opentrack/app/OpenTrackApp.kt#L87) · [OpenTrackViewModel.kt L293](../../app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt#L293)

### CR-04 · Saving a new group twice can leave a tracker with no fields

Save remains enabled during the Room write. Two submissions of the same draft produced different tracker IDs and identical field IDs. Room upserts fields by their global ID and updates their owning tracker. The second save can take all the fields from the first group, which then fails backup validation. Guard submission synchronously and keep a stable tracker ID for retries. [OpenTrackViewModel.kt L570](../../app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt#L570) · [TrackerBuilder.kt L278](../../app/src/main/java/dev/opentrack/app/presentation/TrackerBuilder.kt#L278) · [RoomTrackerRepository.kt L123](../../app/src/main/java/dev/opentrack/app/data/repository/RoomTrackerRepository.kt#L123)

### CR-05 · A valid duration crashes the stepper

With hours as the unit, entering `0:01` enables Save. Pressing `+` threw `ArithmeticException` while converting one minute into hours using exact decimal division. The input handler also lets parse errors escape when the user presses a step button on a partial duration. Handle incomplete input and round explicitly when converting units. [QuickLogLogic.kt L418](../../app/src/main/java/dev/opentrack/app/presentation/QuickLogLogic.kt#L418) · [QuickLogLogic.kt L433](../../app/src/main/java/dev/opentrack/app/presentation/QuickLogLogic.kt#L433) · [OpenTrackViewModel.kt L263](../../app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt#L263)

## Medium priority

### WR-01 · Backup export can succeed for an archive that restore rejects

Export caps the logical snapshot at 32 MiB. Restore also caps the total uncompressed ZIP at 64 MiB and the number of ZIP members at 10,000. Repeating a long choice label in many CSV rows increases the archive total independently of the snapshot size. A backup with 9,999 trackers also exceeds the member limit after adding the manifest and snapshot. Enforce the reader’s limits during export or change how optional CSV content counts toward them. [LogicalBackupCodec.kt L91](../../app/src/main/java/dev/opentrack/app/data/backup/LogicalBackupCodec.kt#L91) · [LogicalBackupCodec.kt L112](../../app/src/main/java/dev/opentrack/app/data/backup/LogicalBackupCodec.kt#L112) · [LogicalBackupCodec.kt L122](../../app/src/main/java/dev/opentrack/app/data/backup/LogicalBackupCodec.kt#L122)

### WR-02 · CSV duration payloads use the wrong unit

A two-hour choice payload exported as `7200,hours`. The numeric column always contains seconds, while the adjacent column copies the option’s display unit. This affects both the individual CSV and the CSV bundled in a backup. Convert to the named unit or export seconds with a seconds label. [TrackerCsvExporter.kt L67](../../app/src/main/java/dev/opentrack/app/data/export/TrackerCsvExporter.kt#L67) · [TrackerCsvExporter.kt L93](../../app/src/main/java/dev/opentrack/app/data/export/TrackerCsvExporter.kt#L93)

### WR-03 · Editing a tracker rebuilds and discards existing presets

The builder reads a single default value and constructs at most one new preset ID. Renaming a tracker restored from a valid backup containing several presets therefore removes the others and loses preset notes or timestamp modes. A dashboard series pointing to the former ID then fails snapshot validation on export. Preserve the existing preset collection and identities when the user edits unrelated properties. [TrackerBuilder.kt L362](../../app/src/main/java/dev/opentrack/app/presentation/TrackerBuilder.kt#L362) · [TrackerBuilder.kt L404](../../app/src/main/java/dev/opentrack/app/presentation/TrackerBuilder.kt#L404) · [Validation.kt L112](../../app/src/main/java/dev/opentrack/app/domain/model/Validation.kt#L112)

### WR-04 · A date filter makes history refresh quadratic on the UI thread

The History mapper rebuilds the range-filtered list inside each row’s predicate, then searches it. A counting list measured 10,302 source reads for 101 entries and 41,006 for 202 entries. Those counts exclude searches through the intermediate lists. The ViewModel remaps history on interaction changes, including typing. Compute the date boundaries once and test each row directly. [UiModelMapper.kt L101](../../app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt#L101) · [OpenTrackViewModel.kt L78](../../app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt#L78)

### WR-05 · Running-total bars add the same counter entries multiple times

Two `+1` Water entries on one day produced a dashboard headline of `2` and a bar of `3`. The chart first accumulates the deltas into `1, 2` and then sums both points in the daily bucket. Use the last cumulative value in each bucket or accumulate after grouping the raw deltas. [UiModelMapper.kt L394](../../app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt#L394) · [UiModelMapper.kt L399](../../app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt#L399)

### WR-06 · Date ranges include entries after today

The date picker accepts future dates, and the shared filter checks only the start date. An entry dated next month can appear as the latest result in Last 7 Days and affect the week’s averages. Apply both inclusive date bounds to each finite range. [UiModelMapper.kt L878](../../app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt#L878) · [OpenTrackApp.kt L300](../../app/src/main/java/dev/opentrack/app/OpenTrackApp.kt#L300)

### WR-07 · Long dashboard calendars show recorded days as empty

New widgets use a 30-day data range, but timestamp calendars can display six or twelve weeks. A calendar with a recent entry and another from 45 days ago draws the older visible day as empty. If the older entry is the only one, the chart disappears. Load calendar counts for the dates actually drawn and apply the summary range separately. [UiModelMapper.kt L259](../../app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt#L259) · [UiModelMapper.kt L382](../../app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt#L382) · [OpenTrackViewModel.kt L659](../../app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt#L659)

### WR-08 · Workout insights average incompatible measurements

The detail overview combines numeric payloads across every exercise. Logging an 80 kg bench press and 20 push-ups gives an average of `50` and a range of `20–80`. Group the statistics by exercise and unit or omit aggregates that mix measurements. [UiModelMapper.kt L201](../../app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt#L201) · [UiFormatting.kt L169](../../app/src/main/java/dev/opentrack/app/presentation/UiFormatting.kt#L169)

### WR-09 · Pinning a tracker replaces its hidden widget configurations

Hide two customized widgets for the same tracker, then pin it from Trackers. Pinning removes both existing widgets and inserts one default. Their metrics, sizes and order are lost. Make a hidden widget visible or add a new card while preserving the existing configurations. [OpenTrackViewModel.kt L324](../../app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt#L324) · [OpenTrackViewModel.kt L90](../../app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt#L90)

### WR-10 · The first tracker appears on the dashboard even after opting out

Choose Build custom during onboarding and turn off Add to dashboard. With no saved dashboard, the home screen derives cards from the first six active trackers and the list marks them pinned. The editor shows zero widgets. As soon as one widget is saved the derived cards disappear. Give all three screens a consistent representation of the empty dashboard. [UiModelMapper.kt L148](../../app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt#L148) · [UiModelMapper.kt L173](../../app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt#L173) · [OpenTrackViewModel.kt L90](../../app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt#L90)

### WR-11 · The Entries tab reports that a populated tracker is empty

Tracker details default to a 30-day range. A tracker with only older entries shows “No entries yet” and prompts for its first entry. The range control is on Overview, so the Entries tab gives no indication of the active filter. Show the filter and a range-aware empty state, or give this tab the full history. [TrackerDetailScreen.kt L245](../../app/src/main/java/dev/opentrack/app/ui/screen/TrackerDetailScreen.kt#L245) · [UiModelMapper.kt L197](../../app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt#L197) · [AppPresentation.kt L83](../../app/src/main/java/dev/opentrack/app/presentation/AppPresentation.kt#L83)

### WR-12 · Android Back discards a multi-step tracker draft

On later builder steps, the toolbar Back returns to the preceding step. The system Back gesture calls `navigateBack()` directly, exits to Trackers and clears the draft. Dispatch the same builder Back action from both controls. [OpenTrackApp.kt L107](../../app/src/main/java/dev/opentrack/app/OpenTrackApp.kt#L107) · [OpenTrackViewModel.kt L200](../../app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt#L200) · [OpenTrackViewModel.kt L306](../../app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt#L306)

### WR-13 · Clearing a counter input can still save the previous number

Clear the manual counter field after entering `5`, or leave only a minus sign. The text changes locally but the reducer receives updates only for valid integers. Save can therefore commit `5` while the field is empty. The tracker builder uses the same pattern for its default increment. Keep the raw text in the draft and validate it before enabling submission. [QuickLogSheet.kt L273](../../app/src/main/java/dev/opentrack/app/ui/screen/QuickLogSheet.kt#L273) · [TrackerBuilderScreen.kt L365](../../app/src/main/java/dev/opentrack/app/ui/screen/TrackerBuilderScreen.kt#L365)

### WR-14 · Optional choices and timestamps cannot be cleared

After choosing a value for an optional group boolean, choice, rating or timestamp, the editor has no action to return it to unanswered. This also prevents correcting a previously recorded optional value. Add a clear action that removes the selection or stored timestamp from the draft. [QuickLogSheet.kt L302](../../app/src/main/java/dev/opentrack/app/ui/screen/QuickLogSheet.kt#L302) · [QuickLogLogic.kt L185](../../app/src/main/java/dev/opentrack/app/presentation/QuickLogLogic.kt#L185) · [QuickLogLogic.kt L255](../../app/src/main/java/dev/opentrack/app/presentation/QuickLogLogic.kt#L255)

### WR-15 · A compact calendar cannot fit its weekday columns

On a 360 dp-wide dashboard a compact card has about 126 dp of inner width. The default 14-column calendar requires at least 194 dp with the 12 dp cell minimum and 2 dp gaps. Some dates become unreadable. Reflow to seven columns or provide horizontal scrolling when the minimum width exceeds the card. [SignalCharts.kt L501](../../app/src/main/java/dev/opentrack/app/ui/chart/SignalCharts.kt#L501) · [TrackerWidgetCard.kt L145](../../app/src/main/java/dev/opentrack/app/ui/component/TrackerWidgetCard.kt#L145)

### WR-16 · Chart point selection requires a pointer

The single- and multi-series detail charts let a sighted user tap an earlier point for its date and value. The canvas exposes no equivalent keyboard or accessibility action, leaving those values inaccessible through the chart. Add previous/next point actions and announce the selected date and value. [SignalCharts.kt L215](../../app/src/main/java/dev/opentrack/app/ui/chart/SignalCharts.kt#L215) · [SignalCharts.kt L324](../../app/src/main/java/dev/opentrack/app/ui/chart/SignalCharts.kt#L324)

### WR-17 · An incomplete signing-key restore generates a new identity

If the managed credentials file survives but the `.p12` file is missing, the local release script generates a replacement key and continues. Its APK passes signature verification but Android rejects it as an update to installations signed with the original key. Treat either half of an existing key pair being missing as a recovery error. Generate a key only on a fresh setup. [build-release.ps1 L192](../../build-release.ps1#L192) · [build-release.ps1 L212](../../build-release.ps1#L212)

### WR-18 · Tagging an older commit can bypass the release version-code check

The workflow accepts ancestors of the default branch and compares only tags merged into the tagged commit’s parent. An older untagged commit can therefore pass with a version code below a release already shipped from a newer commit. Android devices on that release cannot install the new APK as an update. Compare against all published release version codes for the signing lineage. [android.yml L222](../../.github/workflows/android.yml#L222) · [android.yml L234](../../.github/workflows/android.yml#L234)

## Low priority

### IN-01 · The license button opens a nonexistent branch

About builds the license URL with `blob/main/LICENSE`. The project publishes `master` and has no `main` branch. Link through GitHub’s `HEAD` alias or serve the bundled license text. [AboutScreen.kt L36](../../app/src/main/java/dev/opentrack/app/ui/screen/AboutScreen.kt#L36)

## Coverage and verification at the reviewed revision

The review covered 43 production Kotlin files, eight JVM test files, two instrumentation test files, three Room schema versions, the manifest, nine Android resources, and 13 build, CI, packaging, wrapper and ignore files. The Gradle wrapper JAR matched the published SHA-256 for Gradle 9.5.0. [Official wrapper checksum](https://services.gradle.org/distributions/gradle-9.5.0-wrapper.jar.sha256)

- **Local Gradle checks.** All 50 JVM tests passed, with zero skipped. The debug application APK and instrumentation APK built. Android lint completed with 0 errors, 17 warnings and one hint. The lint results are separate from the 24 review findings.
- **Direct JVM checks.** Freshly compiled production classes reproduced the Sleep edit, loss of an archived answer from the save map, duration-stepper exception, duplicate builder IDs for fields, incorrect Water bar, mismatched CSV units and quadratic history reads. The Room write and remaining UI and release paths were checked against their callers and configuration.
- **Device tests.** GitHub Actions passed the instrumentation job at `8f16635`. The only change between that commit and the reviewed checkout is the codebase map. The local review built the instrumentation APK and used the CI run for device execution. [Instrumented test run](https://github.com/X39/OpenTrack/actions/runs/32651255178/job/97223113077)
- **Release verification.** The checked-in release workflow matches the one that built and published tag `v1.0.0`. The signing and version-code findings describe exceptional states outside that successful release. [Tagged release run](https://github.com/X39/OpenTrack/actions/runs/32441754551)
