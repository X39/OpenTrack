# OpenTrack Android UI review

**Original review score · 12/24**\
**3 December 2026 · OpenTrack 1.0.0 · checkout `0245c53`**

**Original release blocker.** Changing only the note on an eight-hour Sleep entry changed its duration to **480 hours**. History showed `8h` before the edit and `480h` afterward. The app confirmed “Entry updated.”

## Remediation · 4 December 2026

| Pillar | Implemented change |
|---|---|
| Copywriting | History explains when a tracker or date range has no entries and when a search has no matches. **Clear filters** restores the full timeline. |
| Visuals | Trend points and tap selection use the same elapsed-time axis. Irregular gaps and readings less than a second apart keep their relative spacing. Selecting a reading shows its date and value. |
| Color | Quick-add picks its foreground against the displayed accent in each theme. Yes and No have fixed colors. Each choice keeps its assigned color when a date filter changes its frequency rank. |
| Typography | At large text sizes, dashboard actions move below “Your signals.” Compact calendars use an activity pattern when labels cannot fit. Expanded calendars size cells for the displayed dates and counts. |
| Spacing | Compact cards give tracker names their own row and keep the 48 dp quick-add target. Cards can expand to one column and calendars can reflow from fourteen columns to seven. |
| Experience design | Duration editors use the configured unit and preserve untouched stored values. Global History opens a chooser when several trackers are eligible. Detail and builder navigation return to the originating screen. The builder explains invalid one-tap presets beside the field and blocks advancement. Dashboard editor switches expose one action with the widget, tracker and checked state. |

Entries inflated by an earlier release require manual correction. A stored duration alone cannot establish what the user originally entered.

### Verification after the fixes

The debug build passed all **77 JVM tests** and **24 Android tests** on the existing API 35 emulator. Android lint completed with four warnings, one hint and zero errors.

- The Sleep regression opened an eight-hour entry from History, changed only its note, saved it and reopened it. The editor showed `8 hours`, History showed `8h`, and Room retained the same entry ID and duration. Unit cases also cover minute- and second-based trackers and nested duration fields. [History edit test](app/src/androidTest/java/dev/opentrack/app/ui/screen/SleepHistoryEditTest.kt) · [Duration unit tests](app/src/test/java/dev/opentrack/app/presentation/QuickLogLogicTest.kt)
- At a 360 dp viewport, Moment, Sleep and “Your signals” fit at 100% and 200% font scale. The expanded calendar showed both the date and its two-digit count at 200%. Rendered quick-add buttons met the 3:1 icon contrast target in both themes and retained their 48 dp targets. [Dashboard layout and switch tests](app/src/androidTest/java/dev/opentrack/app/ui/screen/DashboardAccessibilityTest.kt) · [Rendered contrast test](app/src/androidTest/java/dev/opentrack/app/ui/component/QuickAddContrastTest.kt)
- Tests cover cancelling the global tracker chooser, direct logging with a selected tracker, clearing History filters, returning to the originating screen and correcting invalid presets. Chart tests cover tapping an irregularly spaced reading and keeping category colors stable as ranks change. [History tests](app/src/androidTest/java/dev/opentrack/app/ui/screen/HistoryScreenTest.kt) · [Navigation tests](app/src/test/java/dev/opentrack/app/presentation/TrackerNavigationTest.kt) · [Builder tests](app/src/test/java/dev/opentrack/app/presentation/TrackerBuilderLogicTest.kt) · [Chart interaction tests](app/src/androidTest/java/dev/opentrack/app/ui/chart/SignalChartsTest.kt) · [Chart mapping tests](app/src/test/java/dev/opentrack/app/presentation/UiModelMapperTest.kt)

TalkBack 15 announced “On, Show on dashboard, Weight” on one widget and “Off, Show graph, Water” on the next. Each control had one focus stop. TalkBack read the action label once, followed by its supporting text and switch role.

## Original review scope and evidence

This standalone review uses OpenTrack’s [Signal design direction](README.md) as its baseline, with an emphasis on compact cards, clear numbers, restrained color, and native charts. The debug build passed. I exercised onboarding, the dashboard and its editor, the tracker list and detail, quick logging, History, Settings, and backup details on the existing Android 15 (API 35) phone emulator. I used a temporary Android user with five starter trackers and synthetic entries. The portrait viewport was 360 × 800 dp. I checked light and dark appearance at normal font size and the dark dashboard at 200% font size.

The trend-axis, preset, restore-confirmation, and accessibility-semantics findings come from the Compose and Kotlin source. The original source line numbers below refer to checkout `0245c53`. Physical devices, tablet layouts, TalkBack speech, and a full backup restore were outside the original runtime checks.

| Pillar | Score | Finding |
|---|---:|---|
| Copywriting | 3/4 | Restore names its consequences clearly. Filtered History can tell an active user “Nothing logged yet.” |
| Visuals | 2/4 | Numeric trend charts give equal horizontal distance to unequal time intervals. |
| Color | 2/4 | The white quick-add glyph has low contrast on two starter colors. |
| Typography | 2/4 | Calendar digits clip at large type. The dashboard title breaks mid-word. |
| Spacing | 2/4 | A half-width card truncates “Moment” to “M…” at normal font size. |
| Experience design | 1/4 | A note-only edit changes stored data. The global add action chooses a tracker before the user does. |

A score of **1** means a task is blocked or can damage data. **2** indicates substantial friction, **3** a localized issue, and **4** strong performance across the reviewed flows.

## Three priority fixes

1. **Preserve duration when editing an entry.** The Sleep editor opens a stored eight-hour duration as `480` beside the suffix `hours`. It formats the stored value in minutes and parses it back in the tracker's configured unit. Use the same unit for display and parsing, and preserve the stored duration when its field is untouched. **Verify the fix.** Log eight hours, change only the note in History, save, and reopen. Both History and the editor must still show eight hours. Repeat with minute- and second-based trackers. [Sleep template](app/src/main/java/dev/opentrack/app/domain/template/StarterTemplates.kt#L82) · [Edit formatter](app/src/main/java/dev/opentrack/app/presentation/QuickLogLogic.kt#L445) · [Duration parser](app/src/main/java/dev/opentrack/app/presentation/QuickLogLogic.kt#L331) · [Save path](app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt#L543)
2. **Ask which tracker to log from global History.** With “All trackers” selected and a Sleep entry on screen, tapping **+** opened “Log Energy.” The handler falls back to the first active tracker. If that tracker supports one-tap recording, the action can write an entry immediately. Open a tracker chooser when several targets are possible. Keep direct logging when the user has selected a tracker and name it in the button’s accessible label. **Verify the fix.** With two active trackers and no filter, check that tapping **+** leaves entry counts unchanged until a tracker is chosen. [History toolbar](app/src/main/java/dev/opentrack/app/ui/screen/HistoryScreen.kt#L50) · [Target selection](app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt#L220) · [Immediate write](app/src/main/java/dev/opentrack/app/usecase/TrackingActions.kt#L74)
3. **Give compact dashboard cards room to identify the tracker.** At 360 dp, switching Moment from full width to half width left “M…” beside its active **+** button. Put the title on its own row or widen the card when its contents need the space. Adapt the calendar to the resulting width. **Verify the fix.** At 360 dp and both tested font sizes, check that the user can distinguish Moment from another tracker by name before logging and read every displayed calendar column. [Dashboard grid](app/src/main/java/dev/opentrack/app/ui/screen/DashboardScreen.kt#L53) · [Card header](app/src/main/java/dev/opentrack/app/ui/component/TrackerWidgetCard.kt#L59) · [Quick-add target](app/src/main/java/dev/opentrack/app/ui/component/SignalComponents.kt#L108)

## Evidence by pillar

### Copywriting · 3/4

**Warning.** After recording Sleep, selecting the empty Energy filter in History displayed “Nothing logged yet” and promised that the timeline would fill in. The empty-state copy checks the search text alone. Show “No Energy entries in this range” when filters are active and offer **Clear filters**. The restore confirmation gives tracker and entry counts, explains that current data will be replaced, and labels the action **Replace and restore**. [History empty state](app/src/main/java/dev/opentrack/app/ui/screen/HistoryScreen.kt#L85) · [History filtering](app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt#L99) · [Restore confirmation](app/src/main/java/dev/opentrack/app/OpenTrackApp.kt#L255)

### Visuals · 2/4

**Warning.** A numeric Trend chart labels its ends with dates but assigns each reading its entry index as the x-coordinate. Readings on December 1, 2, and 30 would appear equally spaced. That changes the apparent rate of change, especially after a gap in logging. Position readings by elapsed time and use the same scale for tap selection. Keep the selected reading’s value and date above the chart. [Trend date labels](app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt#L498) · [Point construction](app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt#L629) · [Selected reading and hit testing](app/src/main/java/dev/opentrack/app/ui/chart/SignalCharts.kt#L190)

### Color · 2/4

**Warning.** The same white **+** sits on every tracker accent. Calculated from the shipped colors, its contrast is **1.77:1** on Energy’s yellow and **2.80:1** on Workout set’s coral. Both fall below the 3:1 reference for an identifying icon. Using the existing Ink color for these two fills gives **9.74:1** and **6.15:1** respectively. Select an icon foreground per accent and verify it in both themes. The tracker glyph and label already provide a second way to recognize each tracker. [Quick-add colors](app/src/main/java/dev/opentrack/app/ui/component/SignalComponents.kt#L113) · [Signal palette](app/src/main/java/dev/opentrack/app/ui/theme/SignalTheme.kt#L18) · [Starter assignments](app/src/main/java/dev/opentrack/app/presentation/StarterTemplatePresentation.kt#L19) · [W3C non-text contrast guidance](https://www.w3.org/WAI/WCAG22/Understanding/non-text-contrast.html)

**Warning.** Distribution colors follow frequency rank. When a date filter changes the leading answer from Yes to No, green changes meaning. Assign colors by option identity and retain the detail chart’s labeled legend. [Distribution mapping](app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt#L791) · [Legend](app/src/main/java/dev/opentrack/app/ui/chart/SignalCharts.kt#L477)

### Typography · 2/4

**Warning.** At 200% text size, “Your signals” wrapped across three lines and split “signals” mid-word. The compact tracker name became an ellipsis, and calendar digits clipped. The standard body and metric styles establish a readable hierarchy at normal size. The calendar bypasses that scale with 9 sp weekday labels and 8 sp day/count labels. Give the toolbar title its own line at large text sizes. Show a compact activity pattern when cells are too small for numbers, with readable dates and counts in the expanded view. [Toolbar title](app/src/main/java/dev/opentrack/app/ui/component/SignalComponents.kt#L62) · [Dashboard actions](app/src/main/java/dev/opentrack/app/ui/screen/DashboardScreen.kt#L43) · [Type scale](app/src/main/java/dev/opentrack/app/ui/theme/SignalType.kt#L48) · [Calendar text](app/src/main/java/dev/opentrack/app/ui/chart/SignalCharts.kt#L509)

### Spacing · 2/4

**Warning.** A half-width card at 360 dp is 158 dp wide after outer margins and the grid gutter. Its horizontal padding, glyph, spacer, and quick-add target consume 128 dp, leaving **30 dp for the name**. The calendar has 126 dp of inner width but requests at least **194 dp** for 14 cells with 13 gaps. On the populated Moment card, the right-hand weekday labels ran together. Preserve the 48 dp quick-add target. Reflow the title and switch to seven columns or a full-width calendar before shrinking individual cells. [Grid dimensions](app/src/main/java/dev/opentrack/app/ui/screen/DashboardScreen.kt#L53) · [Card contents](app/src/main/java/dev/opentrack/app/ui/component/TrackerWidgetCard.kt#L63) · [Calendar gap](app/src/main/java/dev/opentrack/app/ui/component/TrackerWidgetCard.kt#L150) · [Cell sizing](app/src/main/java/dev/opentrack/app/ui/chart/SignalCharts.kt#L501) · [Column count](app/src/main/java/dev/opentrack/app/presentation/UiModelMapper.kt#L826)

### Experience design · 1/4

**Blocker.** The Sleep edit described above corrupts a recorded duration through the ordinary History flow. **Warnings.** In addition to global History choosing a tracker implicitly, pressing Android Back after opening Water from the dashboard returned to **Trackers**, losing the starting context. Preserve the originating destination. The tracker builder lets an invalid numeric one-tap preset advance to the final save, where validation rejects it. Explain the problem beside the preset and block advancement until it is corrected. [Back destination](app/src/main/java/dev/opentrack/app/presentation/OpenTrackViewModel.kt#L191) · [Preset input](app/src/main/java/dev/opentrack/app/ui/screen/TrackerBuilderScreen.kt#L489) · [Save-time validation](app/src/main/java/dev/opentrack/app/presentation/TrackerBuilder.kt#L333)

**Accessibility follow-up.** The dashboard editor renders “Show on dashboard” and “Show graph” as text beside independently interactive switches. Expose each label, tracker name, and checked state as one toggleable row. Verify the spoken result on two adjacent widgets. The tracker-specific quick-add description and the detail tabs’ selected state are patterns to preserve. [Editor switches](app/src/main/java/dev/opentrack/app/ui/screen/DashboardEditorScreen.kt#L207) · [Quick-add semantics](app/src/main/java/dev/opentrack/app/ui/component/SignalComponents.kt#L112) · [Detail tab semantics](app/src/main/java/dev/opentrack/app/ui/screen/TrackerDetailScreen.kt#L120)
