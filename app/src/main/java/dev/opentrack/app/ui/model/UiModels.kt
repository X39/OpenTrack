package dev.opentrack.app.ui.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import dev.opentrack.app.domain.model.newId

@Immutable
enum class TrackerKindUi(val label: String, val description: String) {
    MOMENT("Moment", "Record that something happened"),
    NUMBER("Number", "Track a measured value"),
    CHOICE("Choice", "Choose an option with an optional value"),
    RATING("Rating", "Pick one value on an ordered scale"),
    GROUP("Group", "Record several related fields together"),
    BOOLEAN("Yes / No", "Track a simple state"),
    COUNTER("Counter", "Add or subtract a running amount"),
    DURATION("Duration", "Track elapsed time");

    val supportsQuickPreset: Boolean
        get() = this != MOMENT && this != COUNTER && this != GROUP
}

@Immutable
enum class TrackerGlyphUi {
    PULSE, SCALE, FITNESS, MOOD, MEDICATION, SLEEP, WATER, TIMER, CHECK, COUNTER,
}

@Immutable
enum class TimestampPrecisionUi(val label: String) {
    DAY("Day only"), DATE_AND_TIME("Date and time"),
}

@Immutable
enum class CalendarWeekStartUi(val label: String) {
    APP_DEFAULT("App default"), MONDAY("Monday"), SUNDAY("Sunday"),
}

@Immutable
enum class CalendarSpanUi(val label: String) {
    ONE_WEEK("7 days"), TWO_WEEKS("14 days"),
}

@Immutable
enum class CalendarRangeUi(val label: String) {
    FOUR_WEEKS("4 weeks"), SIX_WEEKS("6 weeks"), TWELVE_WEEKS("12 weeks"),
}

@Immutable
enum class WidgetSizeUi(val label: String) {
    COMPACT("Compact"), WIDE("Wide"),
}

@Immutable
enum class ChartStyleUi(val label: String) {
    NONE("No graph"), AUTO("Auto"), LINE("Line"), BAR("Bars"), AREA("Area"), SCATTER("Scatter"),
    DISTRIBUTION("Distribution"), DONUT("Donut"), CALENDAR("Calendar"),
}

@Immutable
enum class WidgetMetricUi(val label: String) {
    LATEST("Latest value"), LAST_TRACKED("Last tracked"), TREND("Trend"),
    COUNT("Count"), STREAK("Streak"), DISTRIBUTION("Distribution"),
}

@Immutable
data class ChartPointUi(
    val x: Double,
    val y: Float,
    val label: String,
    val valueLabel: String = y.toString(),
)

@Immutable
data class ChartBarUi(
    val label: String,
    val value: Float,
    val valueLabel: String = value.toString(),
    val color: Color? = null,
)

@Immutable
data class DistributionPartUi(
    val label: String,
    val value: Float,
    val color: Color,
)

@Immutable
data class CalendarDayUi(
    val key: String,
    val dayNumber: String,
    val count: Int,
    val isToday: Boolean,
    val visible: Boolean,
    val intensity: Float,
    val contentDescription: String,
)

@Immutable
data class CalendarGridUi(
    val days: List<CalendarDayUi>,
    val weekdayLabels: List<String>,
    val columns: Int,
    val showDayNumber: Boolean,
    val showCount: Boolean,
    val showWeekdayHeader: Boolean,
)

@Immutable
sealed interface WidgetChartUi {
    @Immutable
    data object None : WidgetChartUi

    @Immutable
    data class Sparkline(val points: List<ChartPointUi>, val summary: String) : WidgetChartUi

    @Immutable
    data class Area(val points: List<ChartPointUi>, val summary: String) : WidgetChartUi

    @Immutable
    data class Scatter(val points: List<ChartPointUi>, val summary: String) : WidgetChartUi

    @Immutable
    data class Bars(val bars: List<ChartBarUi>, val summary: String) : WidgetChartUi

    @Immutable
    data class Distribution(val parts: List<DistributionPartUi>, val summary: String) : WidgetChartUi

    @Immutable
    data class Donut(val parts: List<DistributionPartUi>, val summary: String) : WidgetChartUi

    @Immutable
    data class Calendar(val grid: CalendarGridUi, val summary: String) : WidgetChartUi
}

@Immutable
data class DashboardWidgetUi(
    val id: String,
    val trackerId: String,
    val title: String,
    val glyph: TrackerGlyphUi,
    val accent: Color,
    val metric: String,
    val context: String,
    val chart: WidgetChartUi = WidgetChartUi.None,
    val size: WidgetSizeUi = WidgetSizeUi.WIDE,
    val quickActionLabel: String = "Log $title",
)

@Immutable
data class DashboardUiState(
    val greeting: String = "Your signals",
    val dateLabel: String = "",
    val widgets: List<DashboardWidgetUi> = emptyList(),
    val isLoading: Boolean = false,
)

@Immutable
data class TrackerSummaryUi(
    val id: String,
    val name: String,
    val kind: TrackerKindUi,
    val glyph: TrackerGlyphUi,
    val accent: Color,
    val lastValue: String,
    val lastTracked: String,
    val pinned: Boolean = true,
    val archived: Boolean = false,
)

@Immutable
data class EntryUi(
    val id: String,
    val trackerId: String,
    val trackerName: String,
    val glyph: TrackerGlyphUi,
    val accent: Color,
    val primaryValue: String,
    val supportingValue: String? = null,
    val timeLabel: String,
    val dayLabel: String,
)

@Immutable
data class HistoryDayUi(val label: String, val entries: List<EntryUi>)

@Immutable
data class HistoryUiState(
    val days: List<HistoryDayUi> = emptyList(),
    val selectedTrackerId: String? = null,
    val selectedTrackerName: String? = null,
    val dateRange: DateRangeUi? = null,
    val query: String = "",
    val isLoading: Boolean = false,
) {
    val hasFilters: Boolean get() = selectedTrackerId != null || dateRange != null || query.isNotBlank()
}

@Immutable
data class OnboardingTemplateUi(
    val id: String,
    val title: String,
    val description: String,
    val glyph: TrackerGlyphUi,
    val accent: Color,
    val selected: Boolean = false,
)

@Immutable
data class OnboardingUiState(
    val page: Int = 0,
    val templates: List<OnboardingTemplateUi> = emptyList(),
    val usesMetricUnits: Boolean = true,
)

@Immutable
data class BuilderTemplateUi(
    val id: String,
    val title: String,
    val description: String,
    val glyph: TrackerGlyphUi,
    val accent: Color,
)

@Immutable
enum class DetailTabUi(val label: String) { OVERVIEW("Overview"), ENTRIES("Entries") }

@Immutable
enum class DateRangeUi(val label: String) {
    WEEK("7D"), MONTH("30D"), QUARTER("3M"), YEAR("1Y"), ALL("All"),
}

@Immutable
enum class DetailStatisticsModeUi(val label: String) {
    JOINT("Joint"), INDIVIDUAL("Individual"),
}

@Immutable
data class ChartSeriesUi(
    val id: String,
    val label: String,
    val unit: String? = null,
    val color: Color,
    val points: List<ChartPointUi>,
)

@Immutable
sealed interface DetailChartUi {
    val title: String
    val summary: String

    @Immutable
    data class Line(
        override val title: String,
        override val summary: String,
        val points: List<ChartPointUi>,
        val startLabel: String,
        val endLabel: String,
        val seriesId: String = title,
        val unit: String? = null,
    ) : DetailChartUi

    @Immutable
    data class MultiLine(
        override val title: String,
        override val summary: String,
        val series: List<ChartSeriesUi>,
        val startLabel: String,
        val endLabel: String,
    ) : DetailChartUi

    @Immutable
    data class Bars(
        override val title: String,
        override val summary: String,
        val bars: List<ChartBarUi>,
    ) : DetailChartUi

    @Immutable
    data class Distribution(
        override val title: String,
        override val summary: String,
        val parts: List<DistributionPartUi>,
    ) : DetailChartUi

    @Immutable
    data class Calendar(
        override val title: String,
        override val summary: String,
        val grid: CalendarGridUi,
    ) : DetailChartUi
}

@Immutable
data class InsightUi(val label: String, val value: String)

@Immutable
data class TrackerDetailUiState(
    val tracker: TrackerSummaryUi,
    val tab: DetailTabUi = DetailTabUi.OVERVIEW,
    val range: DateRangeUi = DateRangeUi.MONTH,
    val statisticsMode: DetailStatisticsModeUi = DetailStatisticsModeUi.JOINT,
    val jointStatisticsAvailable: Boolean = false,
    val headline: String,
    val headlineContext: String,
    val insights: List<InsightUi> = emptyList(),
    val charts: List<DetailChartUi> = emptyList(),
    val entries: List<EntryUi> = emptyList(),
)

@Immutable
data class DashboardEditorItemUi(
    val widget: DashboardWidgetUi,
    val visible: Boolean = true,
    val chartStyle: ChartStyleUi = ChartStyleUi.AUTO,
    val availableChartStyles: List<ChartStyleUi> = listOf(ChartStyleUi.AUTO),
    val trackerName: String = widget.title,
)

@Immutable
data class DashboardEditorUiState(
    val items: List<DashboardEditorItemUi> = emptyList(),
    val hasTrackers: Boolean = false,
)

@Immutable
data class BackupUiState(
    val automaticBackupEnabled: Boolean = true,
    val exportInProgress: Boolean = false,
    val importInProgress: Boolean = false,
    val lastExportLabel: String? = null,
)

@Immutable
data class SettingsUiState(
    val themeLabel: String = "System default",
    val weekStartsOnLabel: String = "Monday",
    val defaultPrecision: TimestampPrecisionUi = TimestampPrecisionUi.DATE_AND_TIME,
    val backup: BackupUiState = BackupUiState(),
)

@Immutable
data class BuilderOptionUi(
    val id: String,
    val label: String,
    val payloadKind: BuilderPayloadKindUi = BuilderPayloadKindUi.NONE,
    val payloadLabel: String = "",
    val payloadUnit: String = "",
    val numericInputMode: NumericInputModeUi = NumericInputModeUi.KEYBOARD,
    val numericInputStep: String = "1",
    val payloadKindLocked: Boolean = false,
)

@Immutable
enum class BuilderPayloadKindUi(val label: String) {
    NONE("No payload"), NUMBER("Number"), INTEGER("Whole number"),
    DURATION("Duration"), TEXT("Short text"),
}

@Immutable
enum class NumericInputModeUi(val label: String) {
    KEYBOARD("Keyboard"), STEPPER("Step controls"),
}

@Immutable
enum class BuilderFieldKindUi(val label: String) {
    MOMENT("Timestamp / Moment"), NUMBER("Value / Number"), CHOICE("Enum / Choice"),
    RATING("Radio / Rating"), BOOLEAN("Boolean / Yes-No"), COUNTER("Counter"),
    DURATION("Duration"),
}

@Immutable
data class BuilderFieldUi(
    val id: String,
    val label: String,
    val kind: BuilderFieldKindUi,
    val required: Boolean = false,
    val unit: String = "",
    val numericInputMode: NumericInputModeUi = NumericInputModeUi.KEYBOARD,
    val numericInputStep: String = "1",
    val options: List<BuilderOptionUi> = emptyList(),
    val structureLocked: Boolean = false,
    val requiredLocked: Boolean = false,
)

@Immutable
enum class QuickLogModeUi(val label: String) {
    SMART("Smart prompt"), PRESET("One-tap preset"),
}

@Immutable
data class TrackerBuilderUiState(
    val step: Int = 0,
    val editingTrackerId: String? = null,
    val trackerId: String = editingTrackerId ?: newId(),
    val primaryFieldId: String = newId(),
    val saving: Boolean = false,
    val selectedTemplateId: String? = null,
    val templates: List<BuilderTemplateUi> = emptyList(),
    val name: String = "",
    val kind: TrackerKindUi? = null,
    val glyph: TrackerGlyphUi = TrackerGlyphUi.PULSE,
    val accent: Color,
    val precision: TimestampPrecisionUi = TimestampPrecisionUi.DATE_AND_TIME,
    val calendarShowDayNumber: Boolean = true,
    val calendarShowCount: Boolean = true,
    val calendarShowWeekdayHeader: Boolean = true,
    val calendarWeekStart: CalendarWeekStartUi = CalendarWeekStartUi.APP_DEFAULT,
    val calendarSpan: CalendarSpanUi = CalendarSpanUi.TWO_WEEKS,
    val calendarRange: CalendarRangeUi = CalendarRangeUi.SIX_WEEKS,
    val calendarShowEmptyDays: Boolean = true,
    val unit: String = "",
    val options: List<BuilderOptionUi> = emptyList(),
    val fields: List<BuilderFieldUi> = emptyList(),
    val quickLogMode: QuickLogModeUi = QuickLogModeUi.SMART,
    val quickPreset: String = "",
    val quickAddEdited: Boolean = false,
    val quickPresetError: String? = null,
    val counterDelta: String = "1",
    val preserveZeroCounterDelta: Boolean = false,
    val numericInputMode: NumericInputModeUi = NumericInputModeUi.KEYBOARD,
    val numericInputStep: String = "1",
    val addToDashboard: Boolean = true,
    val initiallyPinned: Boolean = false,
    val editingOptionId: String? = null,
    val editingFieldId: String? = null,
    val canContinue: Boolean = false,
    val errorMessage: String? = null,
) {
    val validCounterDelta: Long?
        get() = counterDelta.toLongOrNull()?.takeIf { it != 0L || preserveZeroCounterDelta }
}

sealed interface TrackerBuilderAction {
    data object Back : TrackerBuilderAction
    data object Next : TrackerBuilderAction
    data object Save : TrackerBuilderAction
    data class TemplateSelected(val id: String) : TrackerBuilderAction
    data class NameChanged(val value: String) : TrackerBuilderAction
    data class KindSelected(val kind: TrackerKindUi) : TrackerBuilderAction
    data class PrecisionSelected(val precision: TimestampPrecisionUi) : TrackerBuilderAction
    data class GlyphSelected(val glyph: TrackerGlyphUi) : TrackerBuilderAction
    data class AccentSelected(val accent: Color) : TrackerBuilderAction
    data class CalendarShowDayNumberChanged(val value: Boolean) : TrackerBuilderAction
    data class CalendarShowCountChanged(val value: Boolean) : TrackerBuilderAction
    data class CalendarShowWeekdayHeaderChanged(val value: Boolean) : TrackerBuilderAction
    data class CalendarWeekStartChanged(val value: CalendarWeekStartUi) : TrackerBuilderAction
    data class CalendarSpanChanged(val value: CalendarSpanUi) : TrackerBuilderAction
    data class CalendarRangeChanged(val value: CalendarRangeUi) : TrackerBuilderAction
    data class CalendarShowEmptyDaysChanged(val value: Boolean) : TrackerBuilderAction
    data class UnitChanged(val value: String) : TrackerBuilderAction
    data class QuickModeSelected(val mode: QuickLogModeUi) : TrackerBuilderAction
    data class QuickPresetChanged(val value: String) : TrackerBuilderAction
    data class CounterDeltaChanged(val value: String) : TrackerBuilderAction
    data class NumericInputModeChanged(val value: NumericInputModeUi) : TrackerBuilderAction
    data class NumericInputStepChanged(val value: String) : TrackerBuilderAction
    data class AddToDashboardChanged(val value: Boolean) : TrackerBuilderAction
    data object AddOption : TrackerBuilderAction
    data class EditOption(val id: String) : TrackerBuilderAction
    data class RemoveOption(val id: String) : TrackerBuilderAction
    data class OptionLabelChanged(val id: String, val value: String) : TrackerBuilderAction
    data class OptionPayloadKindChanged(val id: String, val value: BuilderPayloadKindUi) : TrackerBuilderAction
    data class OptionPayloadLabelChanged(val id: String, val value: String) : TrackerBuilderAction
    data class OptionPayloadUnitChanged(val id: String, val value: String) : TrackerBuilderAction
    data class OptionNumericInputModeChanged(val id: String, val value: NumericInputModeUi) : TrackerBuilderAction
    data class OptionNumericInputStepChanged(val id: String, val value: String) : TrackerBuilderAction
    data object CloseOptionEditor : TrackerBuilderAction
    data object AddField : TrackerBuilderAction
    data class EditField(val id: String) : TrackerBuilderAction
    data class RemoveField(val id: String) : TrackerBuilderAction
    data class FieldLabelChanged(val id: String, val value: String) : TrackerBuilderAction
    data class FieldKindChanged(val id: String, val value: BuilderFieldKindUi) : TrackerBuilderAction
    data class FieldRequiredChanged(val id: String, val value: Boolean) : TrackerBuilderAction
    data class FieldUnitChanged(val id: String, val value: String) : TrackerBuilderAction
    data class FieldNumericInputModeChanged(val id: String, val value: NumericInputModeUi) : TrackerBuilderAction
    data class FieldNumericInputStepChanged(val id: String, val value: String) : TrackerBuilderAction
    data class FieldAddOption(val fieldId: String) : TrackerBuilderAction
    data class FieldRemoveOption(val fieldId: String, val optionId: String) : TrackerBuilderAction
    data class FieldOptionLabelChanged(val fieldId: String, val optionId: String, val value: String) : TrackerBuilderAction
    data class FieldOptionPayloadKindChanged(val fieldId: String, val optionId: String, val value: BuilderPayloadKindUi) : TrackerBuilderAction
    data class FieldOptionPayloadLabelChanged(val fieldId: String, val optionId: String, val value: String) : TrackerBuilderAction
    data class FieldOptionPayloadUnitChanged(val fieldId: String, val optionId: String, val value: String) : TrackerBuilderAction
    data class FieldOptionNumericInputModeChanged(val fieldId: String, val optionId: String, val value: NumericInputModeUi) : TrackerBuilderAction
    data class FieldOptionNumericInputStepChanged(val fieldId: String, val optionId: String, val value: String) : TrackerBuilderAction
    data object CloseFieldEditor : TrackerBuilderAction
}

@Immutable
data class QuickLogOptionUi(
    val id: String,
    val label: String,
    val supporting: String? = null,
    val selected: Boolean = false,
    val payloadKind: BuilderPayloadKindUi = BuilderPayloadKindUi.NONE,
    val payloadUnit: String? = null,
    val numericInputMode: NumericInputModeUi = NumericInputModeUi.KEYBOARD,
    val numericInputStep: Double = 1.0,
)

@Immutable
data class QuickLogFieldUi(
    val id: String,
    val label: String,
    val value: String,
    val kind: BuilderFieldKindUi = BuilderFieldKindUi.NUMBER,
    val options: List<QuickLogOptionUi> = emptyList(),
    val placeholder: String = "",
    val required: Boolean = false,
    val suffix: String? = null,
    val numericInputMode: NumericInputModeUi = NumericInputModeUi.KEYBOARD,
    val numericInputStep: Double = 1.0,
    val error: String? = null,
)

@Immutable
data class QuickLogUiState(
    val trackerId: String,
    val title: String,
    val kind: TrackerKindUi,
    val glyph: TrackerGlyphUi,
    val accent: Color,
    val timestampLabel: String,
    val value: String = "",
    val unit: String? = null,
    val numericInputMode: NumericInputModeUi = NumericInputModeUi.KEYBOARD,
    val numericInputStep: Double = 1.0,
    val options: List<QuickLogOptionUi> = emptyList(),
    val fields: List<QuickLogFieldUi> = emptyList(),
    val counterDelta: String = "1",
    val note: String = "",
    val editingEntryId: String? = null,
    val canSave: Boolean = true,
    val saving: Boolean = false,
    val errorMessage: String? = null,
)

sealed interface QuickLogAction {
    data object Dismiss : QuickLogAction
    data object Save : QuickLogAction
    data object Delete : QuickLogAction
    data object EditTimestamp : QuickLogAction
    data object CounterIncrement : QuickLogAction
    data object CounterDecrement : QuickLogAction
    data object CounterCorrection : QuickLogAction
    data class CounterDeltaChanged(val value: String) : QuickLogAction
    data class ClearField(val fieldId: String) : QuickLogAction
    data class ValueChanged(val value: String) : QuickLogAction
    data class ValueStepped(val direction: Int) : QuickLogAction
    data class OptionSelected(val id: String) : QuickLogAction
    data class FieldChanged(val id: String, val value: String) : QuickLogAction
    data class FieldStepped(val id: String, val direction: Int) : QuickLogAction
    data class FieldOptionSelected(val fieldId: String, val optionId: String) : QuickLogAction
    data class EditFieldTimestamp(val fieldId: String) : QuickLogAction
    data class NoteChanged(val value: String) : QuickLogAction
}

internal fun String.signedCounterLabel(): String = toLongOrNull()?.let {
    if (it >= 0) "+$it" else it.toString()
} ?: "—"
