package dev.opentrack.app.ui.screen

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.opentrack.app.ui.model.DateRangeUi
import dev.opentrack.app.ui.model.HistoryUiState
import dev.opentrack.app.ui.model.TrackerGlyphUi
import dev.opentrack.app.ui.model.TrackerKindUi
import dev.opentrack.app.ui.model.TrackerSummaryUi
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HistoryScreenTest {
    @get:Rule val compose = createComposeRule()

    private val water = TrackerSummaryUi("water", "Water", TrackerKindUi.COUNTER, TrackerGlyphUi.WATER, Color.Blue, "", "")
    private val moment = water.copy(id = "moment", name = "Moment", kind = TrackerKindUi.MOMENT)
    private val recorded = mutableListOf<String>()

    @Test
    fun globalAddWaitsForAnExplicitTracker() {
        show(HistoryUiState(), listOf(water, moment, water.copy(id = "archived", name = "Archived", archived = true)))

        compose.onNodeWithContentDescription("Choose a tracker to log").performClick()
        compose.onNodeWithText("Archived").assertDoesNotExist()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(emptyList<String>(), recorded) }
        compose.onNodeWithContentDescription("Choose a tracker to log").performClick()
        compose.onNodeWithText("Moment").performClick()
        compose.runOnIdle { assertEquals(listOf(moment.id), recorded) }
    }

    @Test
    fun selectedTrackerLogsDirectlyAndFilteredEmptyHistoryOffersRecovery() {
        var clears = 0
        val state = HistoryUiState(selectedTrackerId = water.id, selectedTrackerName = water.name, dateRange = DateRangeUi.WEEK)
        show(state, listOf(moment, water), onClear = { clears++ })

        compose.onNodeWithText("No Water entries in this range").assertExists()
        compose.onNodeWithContentDescription("Log Water").performClick()
        compose.onNodeWithText("Clear filters").performClick()
        compose.runOnIdle {
            assertEquals(listOf(water.id), recorded)
            assertEquals(1, clears)
        }
    }

    @Test
    fun oneActiveTrackerLogsDirectly() {
        show(HistoryUiState(), listOf(moment.copy(archived = true), water))

        compose.onNodeWithText("Nothing logged yet").assertExists()
        compose.onNodeWithText("Clear filters").assertDoesNotExist()
        compose.onNodeWithContentDescription("Log Water").performClick()
        compose.runOnIdle { assertEquals(listOf(water.id), recorded) }
    }

    private fun show(state: HistoryUiState, trackers: List<TrackerSummaryUi>, onClear: () -> Unit = {}) {
        compose.setContent {
            HistoryScreen(
                state = state,
                trackers = trackers,
                onQueryChanged = {},
                onTrackerFilter = {},
                onDateFilter = {},
                onClearFilters = onClear,
                onOpenEntry = {},
                onQuickLog = { recorded.add(it) },
                onCreateTracker = {},
            )
        }
    }
}
