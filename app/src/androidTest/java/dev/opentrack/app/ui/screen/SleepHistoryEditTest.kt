package dev.opentrack.app.ui.screen

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import dev.opentrack.app.OpenTrackApp
import dev.opentrack.app.data.local.OpenTrackDatabase
import dev.opentrack.app.data.repository.RoomTrackerRepository
import dev.opentrack.app.domain.model.FieldValue
import dev.opentrack.app.domain.model.RecordedAt
import dev.opentrack.app.domain.model.TrackerEntry
import dev.opentrack.app.domain.template.StarterTemplates
import dev.opentrack.app.preferences.AppPreferences
import dev.opentrack.app.presentation.OpenTrackViewModel
import dev.opentrack.app.usecase.TrackingActions
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SleepHistoryEditTest {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
    @get:Rule val files = TemporaryFolder(context.cacheDir)

    private lateinit var database: OpenTrackDatabase
    private lateinit var model: OpenTrackViewModel
    private val preferencesJob = SupervisorJob()

    @After
    fun tearDown() {
        if (::model.isInitialized) model.viewModelScope.cancel()
        runBlocking { preferencesJob.cancelAndJoin() }
        if (::database.isInitialized) database.close()
    }

    @Test
    fun editingOnlyTheNotePreservesEightHoursInHistoryAndRoom() {
        database = OpenTrackDatabase.inMemory(context)
        val repository = RoomTrackerRepository(database)
        val preferences = AppPreferences(PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + preferencesJob),
            produceFile = { files.root.resolve("sleep-test.preferences_pb") },
        ))
        val sleep = StarterTemplates.instantiate(StarterTemplates.SLEEP)
        val fieldId = sleep.fields.single().id
        val eightHours = FieldValue.DurationValue(Duration.ofHours(8))
        val entry = TrackerEntry(
            trackerId = sleep.id,
            recordedAt = RecordedAt.now(sleep.timestampPrecision),
            values = mapOf(fieldId to eightHours),
            note = "Original note",
        )
        runBlocking {
            preferences.completeOnboarding()
            repository.saveTracker(sleep)
            repository.saveEntry(entry)
        }
        model = OpenTrackViewModel(repository, preferences, TrackingActions(repository))
        compose.setContent {
            OpenTrackApp(model, onExportBackup = {}, onImportBackup = {}, onExportCsv = {}, onOpenSystemBackup = {})
        }

        waitFor(hasText("History"))
        compose.onNodeWithText("History").performClick()
        openEightHourEntry()
        val updatedNote = "Rested well"
        compose.onNode(hasSetTextAction() and hasText("Original note")).performTextReplacement(updatedNote)
        compose.onNodeWithText("Save entry").performSemanticsAction(SemanticsActions.OnClick)

        val saved = runBlocking {
            withTimeout(10_000) {
                repository.observeEntries(sleep.id).first { entries -> entries.singleOrNull()?.note == updatedNote }.single()
            }
        }
        assertThat(saved.id).isEqualTo(entry.id)
        assertThat(saved.values[fieldId]).isEqualTo(eightHours)

        waitFor(hasText("Sleep · $updatedNote"))
        openEightHourEntry()
        compose.onNode(hasSetTextAction() and hasText(updatedNote)).assertExists()
    }

    private fun openEightHourEntry() {
        waitFor(hasText("8h"))
        compose.onNodeWithText("8h").performClick()
        waitFor(hasText("Edit Sleep"))
        compose.onNode(hasSetTextAction() and hasText("8")).assertExists()
        compose.onNodeWithText("hours", useUnmergedTree = true).assertExists()
    }

    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(10_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }
}
