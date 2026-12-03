package dev.opentrack.app.presentation

import androidx.compose.runtime.Immutable
import dev.opentrack.app.domain.model.RecordedAt
import dev.opentrack.app.domain.model.FieldValue
import dev.opentrack.app.domain.model.TrackerDefinition
import dev.opentrack.app.domain.model.TrackerEntry
import dev.opentrack.app.preferences.UserPreferences
import dev.opentrack.app.ui.model.DashboardEditorUiState
import dev.opentrack.app.ui.model.DashboardUiState
import dev.opentrack.app.ui.model.DateRangeUi
import dev.opentrack.app.ui.model.DetailTabUi
import dev.opentrack.app.ui.model.DetailStatisticsModeUi
import dev.opentrack.app.ui.model.HistoryUiState
import dev.opentrack.app.ui.model.OnboardingUiState
import dev.opentrack.app.ui.model.QuickLogUiState
import dev.opentrack.app.ui.model.SettingsUiState
import dev.opentrack.app.ui.model.TrackerBuilderUiState
import dev.opentrack.app.ui.model.TrackerDetailUiState
import dev.opentrack.app.ui.model.TrackerSummaryUi

@Immutable
enum class MainTab { DASHBOARD, TRACKERS, HISTORY, SETTINGS }

@Immutable
sealed interface AppDestination {
    data class Main(val tab: MainTab) : AppDestination
    data class TrackerDetail(val trackerId: String, val origin: AppDestination) : AppDestination
    data class TrackerBuilder(val origin: AppDestination, val trackerId: String? = null) : AppDestination {
        fun savedDetail(id: String): TrackerDetail =
            if (origin is TrackerDetail && origin.trackerId == id) origin else TrackerDetail(id, origin)
    }
    data object DashboardEditor : AppDestination
    data object Backup : AppDestination
    data object About : AppDestination
}

internal fun AppDestination.backDestination(): AppDestination = when (this) {
    is AppDestination.Main -> this
    is AppDestination.TrackerDetail -> origin
    is AppDestination.TrackerBuilder -> origin
    AppDestination.DashboardEditor -> AppDestination.Main(MainTab.DASHBOARD)
    AppDestination.Backup, AppDestination.About -> AppDestination.Main(MainTab.SETTINGS)
}

@Immutable
data class AppUiState(
    val ready: Boolean = false,
    val onboardingRequired: Boolean = false,
    val preferences: UserPreferences? = null,
    val destination: AppDestination = AppDestination.Main(MainTab.DASHBOARD),
    val dashboard: DashboardUiState = DashboardUiState(isLoading = true),
    val trackers: List<TrackerSummaryUi> = emptyList(),
    val history: HistoryUiState = HistoryUiState(isLoading = true),
    val detail: TrackerDetailUiState? = null,
    val dashboardEditor: DashboardEditorUiState = DashboardEditorUiState(),
    val builder: TrackerBuilderUiState? = null,
    val quickLog: QuickLogUiState? = null,
    val settings: SettingsUiState = SettingsUiState(),
    val onboarding: OnboardingUiState = OnboardingUiState(),
    val showArchived: Boolean = false,
    val message: AppMessage? = null,
    val importPreview: ImportPreviewUi? = null,
)

@Immutable
class AppMessage(val text: String, val undoEntryId: String? = null)

@Immutable
data class ImportPreviewUi(
    val trackerCount: Int,
    val entryCount: Int,
)

internal data class RepositorySnapshot(
    val trackers: List<TrackerDefinition> = emptyList(),
    val entries: List<TrackerEntry> = emptyList(),
    val dashboards: List<dev.opentrack.app.domain.model.Dashboard> = emptyList(),
)

internal data class QuickLogDraft(
    val tracker: TrackerDefinition,
    val ui: QuickLogUiState,
    val editingEntryId: String? = null,
    val recordedAt: RecordedAt? = null,
    val fieldTimestamps: Map<String, RecordedAt> = emptyMap(),
    val archivedValues: Map<String, FieldValue> = emptyMap(),
    val optionValues: Map<String, String> = emptyMap(),
)

internal data class InteractionState(
    val destination: AppDestination = AppDestination.Main(MainTab.DASHBOARD),
    val historyQuery: String = "",
    val historyTrackerId: String? = null,
    val historyRange: DateRangeUi? = null,
    val detailTab: DetailTabUi = DetailTabUi.OVERVIEW,
    val detailRange: DateRangeUi = DateRangeUi.MONTH,
    val detailStatisticsMode: DetailStatisticsModeUi = DetailStatisticsModeUi.JOINT,
    val showArchived: Boolean = false,
    val builder: TrackerBuilderUiState? = null,
    val quickLog: QuickLogDraft? = null,
    val onboarding: OnboardingUiState = OnboardingUiState(),
    val message: AppMessage? = null,
    val exportInProgress: Boolean = false,
    val importInProgress: Boolean = false,
    val lastExportLabel: String? = null,
    val importPreview: ImportPreviewUi? = null,
)
