package dev.opentrack.app.presentation

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.opentrack.app.data.local.OpenTrackDatabase
import dev.opentrack.app.data.repository.RoomTrackerRepository
import dev.opentrack.app.domain.model.AnalyticsMetric
import dev.opentrack.app.domain.model.ChartStyle
import dev.opentrack.app.domain.model.Dashboard
import dev.opentrack.app.domain.model.DashboardSeries
import dev.opentrack.app.domain.model.DashboardWidget
import dev.opentrack.app.domain.model.DashboardWidgetKind
import dev.opentrack.app.domain.model.DomainValidator
import dev.opentrack.app.domain.model.RecordedAt
import dev.opentrack.app.domain.model.TrackerDefinition
import dev.opentrack.app.domain.model.TrackerEntry
import dev.opentrack.app.domain.model.TrackerKind
import dev.opentrack.app.domain.model.newId
import dev.opentrack.app.domain.repository.TrackerRepository
import dev.opentrack.app.preferences.AppPreferences
import dev.opentrack.app.ui.model.TrackerBuilderAction
import dev.opentrack.app.ui.model.TrackerKindUi
import dev.opentrack.app.usecase.TrackingActions
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OpenTrackViewModelRegressionTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    @get:Rule val files = TemporaryFolder(context.cacheDir)
    private val preferencesJob = SupervisorJob()
    private lateinit var db: OpenTrackDatabase
    private lateinit var repository: RoomTrackerRepository
    private lateinit var model: OpenTrackViewModel

    @Before fun setUp() {
        db = OpenTrackDatabase.inMemory(context)
        repository = RoomTrackerRepository(db)
    }

    @After fun tearDown() = runBlocking<Unit> {
        if (::model.isInitialized) model.viewModelScope.coroutineContext.job.cancelAndJoin()
        preferencesJob.cancelAndJoin()
        if (::db.isInitialized) db.close()
    }

    private suspend fun startModel(source: TrackerRepository = repository) {
        val preferences = AppPreferences(PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + preferencesJob),
            produceFile = { files.root.resolve("viewmodel-test.preferences_pb") },
        ))
        model = OpenTrackViewModel(
            source, preferences, TrackingActions(source),
        )
        awaitState { it.ready }
    }

    private suspend fun awaitState(predicate: (AppUiState) -> Boolean): AppUiState =
        withTimeout(10_000) { model.state.first(predicate) }

    @Test fun undoOnlyAppliesToTheRecordingThatDisplayedIt() = runBlocking<Unit> {
        val tracker = TrackerDefinition(name = "Moment", kind = TrackerKind.TIMESTAMP)
        repository.saveTracker(tracker)
        val older = TrackerEntry(trackerId = tracker.id, recordedAt = RecordedAt.now(tracker.timestampPrecision))
        repository.saveEntry(older)
        startModel()

        withContext(Dispatchers.Main) { model.quickLog(tracker.id) }
        val recording = requireNotNull(awaitState { it.message?.undoEntryId != null }.message)
        withContext(Dispatchers.Main) {
            model.selectTab(MainTab.HISTORY)
            model.deleteEntry(older.id)
        }
        val deletion = requireNotNull(awaitState { it.message?.text == "Entry deleted" }.message)
        assertThat(deletion.undoEntryId).isNull()
        withContext(Dispatchers.Main) {
            model.onMessageResult(recording, undo = true)
            model.onMessageResult(deletion, undo = true)
        }
        awaitState { it.message == null }
        assertThat(repository.snapshot().entries.map { it.id }).containsExactly(recording.undoEntryId)

        withContext(Dispatchers.Main) { model.quickLog(tracker.id) }
        val next = requireNotNull(awaitState { it.message?.undoEntryId != null }.message)
        withContext(Dispatchers.Main) { model.onMessageResult(next, undo = true) }
        awaitState { it.message?.text == "Recording undone" }
        assertThat(repository.snapshot().entries.map { it.id }).containsExactly(recording.undoEntryId)
    }

    @Test fun repeatedSaveCreatesOneValidGroupAndRespectsDashboardOptOut() = runBlocking<Unit> {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var writes = 0
        val delayed = object : TrackerRepository by repository {
            override suspend fun saveTracker(definition: TrackerDefinition) {
                writes++
                entered.complete(Unit)
                release.await()
                repository.saveTracker(definition)
            }
        }
        startModel(delayed)
        withContext(Dispatchers.Main) {
            model.createTracker()
            model.onBuilderAction(TrackerBuilderAction.NameChanged("Workout"))
            model.onBuilderAction(TrackerBuilderAction.KindSelected(TrackerKindUi.GROUP))
            repeat(3) { model.onBuilderAction(TrackerBuilderAction.Next) }
            model.onBuilderAction(TrackerBuilderAction.AddToDashboardChanged(false))
            model.onBuilderAction(TrackerBuilderAction.Save)
            model.onBuilderAction(TrackerBuilderAction.Save)
        }
        withTimeout(10_000) { entered.await() }
        awaitState { it.builder?.saving == true }
        release.complete(Unit)
        val result = awaitState { it.destination is AppDestination.TrackerDetail && it.trackers.isNotEmpty() }
        assertThat(writes).isEqualTo(1)
        val saved = repository.snapshot()
        DomainValidator.validate(saved)
        assertThat(saved.trackers.single().fields).hasSize(1)
        assertThat(result.trackers.single().pinned).isFalse()
        assertThat(result.dashboard.widgets).isEmpty()
        assertThat(result.dashboardEditor.items).isEmpty()
    }

    @Test fun systemAndToolbarBackKeepTheBuilderDraftUntilTheFirstStep() = runBlocking<Unit> {
        startModel()
        val origin = model.state.value.destination
        withContext(Dispatchers.Main) {
            model.createTracker()
            model.onBuilderAction(TrackerBuilderAction.NameChanged("Keep me"))
            model.onBuilderAction(TrackerBuilderAction.KindSelected(TrackerKindUi.MOMENT))
            repeat(3) { model.onBuilderAction(TrackerBuilderAction.Next) }
            model.navigateBack()
        }
        assertThat(awaitState { it.builder?.step == 2 }.builder?.name).isEqualTo("Keep me")
        withContext(Dispatchers.Main) { model.onBuilderAction(TrackerBuilderAction.Back) }
        awaitState { it.builder?.step == 1 }
        withContext(Dispatchers.Main) { model.navigateBack() }
        awaitState { it.builder?.step == 0 }
        withContext(Dispatchers.Main) { model.navigateBack() }
        awaitState { it.destination == origin && it.builder == null }
        Unit
    }

    @Test fun renamingAnUnpinnedTrackerPreservesItsDashboardOptOut() = runBlocking<Unit> {
        val tracker = TrackerDefinition(name = "Moment", kind = TrackerKind.TIMESTAMP)
        repository.saveTracker(tracker)
        startModel()
        withContext(Dispatchers.Main) { model.editTracker(tracker.id) }
        assertThat(awaitState { it.builder != null }.builder?.addToDashboard).isFalse()
        withContext(Dispatchers.Main) {
            model.onBuilderAction(TrackerBuilderAction.NameChanged("Renamed"))
            repeat(3) { model.onBuilderAction(TrackerBuilderAction.Next) }
            model.onBuilderAction(TrackerBuilderAction.Save)
        }
        val result = awaitState { it.builder == null && it.trackers.singleOrNull()?.name == "Renamed" }
        assertThat(result.trackers.single().pinned).isFalse()
        assertThat(repository.snapshot().dashboards).isEmpty()

        withContext(Dispatchers.Main) { model.editTracker(tracker.id) }
        awaitState { it.builder != null }
        withContext(Dispatchers.Main) {
            repeat(3) { model.onBuilderAction(TrackerBuilderAction.Next) }
            model.onBuilderAction(TrackerBuilderAction.AddToDashboardChanged(true))
            model.onBuilderAction(TrackerBuilderAction.Save)
        }
        awaitState { it.builder == null && it.trackers.singleOrNull()?.pinned == true }
        assertThat(repository.snapshot().dashboards.single().widgets).hasSize(1)
    }

    @Test fun editingADashboardTrackerKeepsTheOriginalDetailAndDashboardRoutes() = runBlocking<Unit> {
        val tracker = TrackerDefinition(name = "Moment", kind = TrackerKind.TIMESTAMP)
        repository.saveTracker(tracker)
        startModel()

        withContext(Dispatchers.Main) { model.openTracker(tracker.id) }
        val originalDetail = awaitState { it.detail?.tracker?.id == tracker.id }.destination
        withContext(Dispatchers.Main) { model.editTracker(tracker.id) }
        awaitState { it.builder?.editingTrackerId == tracker.id }
        withContext(Dispatchers.Main) { model.navigateBack() }
        awaitState { it.destination == originalDetail && it.builder == null }
        withContext(Dispatchers.Main) { model.navigateBack() }
        awaitState { it.destination == AppDestination.Main(MainTab.DASHBOARD) }
        Unit
    }

    @Test fun pinRestoresHiddenWidgetWithoutReplacingItsSiblings() = runBlocking<Unit> {
        val tracker = TrackerDefinition(name = "Coffee", kind = TrackerKind.TIMESTAMP)
        repository.saveTracker(tracker)
        val first = DashboardWidget(
            title = "My calendar", order = 0, visible = false, kind = DashboardWidgetKind.CHART,
            series = listOf(DashboardSeries(trackerId = tracker.id, metric = AnalyticsMetric.LAST_RECORDED)),
        )
        val second = first.copy(
            id = newId(), title = "My bars", order = 1, chartStyle = ChartStyle.BAR,
            series = listOf(DashboardSeries(trackerId = tracker.id, metric = AnalyticsMetric.OCCURRENCE_COUNT)),
        )
        val dashboard = Dashboard(widgets = listOf(first, second))
        repository.saveDashboard(dashboard)
        startModel()
        withContext(Dispatchers.Main) { model.setTrackerPinned(tracker.id, true) }
        awaitState { it.trackers.singleOrNull()?.pinned == true }
        assertThat(repository.snapshot().dashboards.single().widgets)
            .containsExactly(first.copy(visible = true), second).inOrder()
        withContext(Dispatchers.Main) { model.setTrackerPinned(tracker.id, false) }
        awaitState { it.trackers.singleOrNull()?.pinned == false }
        assertThat(repository.snapshot().dashboards.single()).isEqualTo(dashboard)
    }
}
