package dev.opentrack.app.ui.screen

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import dev.opentrack.app.ui.chart.SignalCalendarHeatmap
import dev.opentrack.app.ui.model.CalendarDayUi
import dev.opentrack.app.ui.model.CalendarGridUi
import dev.opentrack.app.ui.model.ChartStyleUi
import dev.opentrack.app.ui.model.DashboardEditorItemUi
import dev.opentrack.app.ui.model.DashboardEditorUiState
import dev.opentrack.app.ui.model.DashboardUiState
import dev.opentrack.app.ui.model.DashboardWidgetUi
import dev.opentrack.app.ui.model.TrackerGlyphUi
import dev.opentrack.app.ui.model.WidgetSizeUi
import dev.opentrack.app.ui.theme.SignalTheme
import org.junit.Rule
import org.junit.Test

class DashboardAccessibilityTest {
    @get:Rule val compose = createComposeRule()

    private val moment = DashboardWidgetUi(
        id = "moment", trackerId = "moment", title = "Moment", glyph = TrackerGlyphUi.PULSE,
        accent = Color.Blue, metric = "1", context = "Today", size = WidgetSizeUi.COMPACT,
    )
    private val sleep = moment.copy(id = "sleep", trackerId = "sleep", title = "Sleep", quickActionLabel = "Log Sleep")

    @Test
    fun dashboardTitlesFitAtNormalAndLargeText() {
        var fontScale by mutableFloatStateOf(1f)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                SignalTheme {
                    DashboardScreen(
                        DashboardUiState(widgets = listOf(moment, sleep)), {}, {}, {}, {},
                        modifier = Modifier.width(360.dp),
                    )
                }
            }
        }

        for (scale in listOf(1f, 2f)) {
            compose.runOnIdle { fontScale = scale }
            for (name in listOf("Moment", "Sleep", "Your signals")) {
                assertSingleLineFits(name, scale)
            }
            compose.onNodeWithContentDescription("Log Moment").assertWidthIsAtLeast(48.dp)
        }
    }

    @Test
    fun expandedCalendarHasRoomForScaledDatesAndCounts() {
        val days = (11..24).map { day ->
            CalendarDayUi("$day", "$day", if (day == 14) 73 else 0, false, true, 0f, "Day $day")
        }
        val grid = CalendarGridUi(days, emptyList(), 14, true, true, false)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                SignalTheme {
                    SignalCalendarHeatmap(grid, "Activity", Color.Blue, Modifier.width(300.dp), compact = false)
                }
            }
        }

        val day = compose.onNodeWithText("14", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val count = compose.onNodeWithText("73", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertThat(day.bottom).isAtMost(count.top)
        for (text in listOf("14", "73")) assertSingleLineFits(text, 2f)
    }

    @Test
    fun eachWidgetSwitchHasItsOwnNameStateAndAction() {
        var visibilityChange: Pair<String, Boolean>? = null
        var chartChange: Pair<String, ChartStyleUi>? = null
        val items = listOf(
            DashboardEditorItemUi(moment),
            DashboardEditorItemUi(sleep.copy(title = "Sleepless nights"), visible = false, chartStyle = ChartStyleUi.NONE, trackerName = "Sleep"),
        )
        compose.setContent {
            SignalTheme {
                DashboardEditorScreen(
                    state = DashboardEditorUiState(items = items, hasTrackers = true),
                    onBack = {}, onAddWidget = {}, onToggleVisible = { id, visible -> visibilityChange = id to visible },
                    onSizeChanged = { _, _ -> }, onChartStyleChanged = { id, style -> chartChange = id to style },
                    onRemoveWidget = {}, onMoveWidget = { _, _ -> },
                )
            }
        }

        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)
        compose.onNodeWithContentDescription("Show on dashboard, Moment")
            .assert(role).assertIsOn()
            .assert(hasText("Show on dashboard").not())
            .assert(hasText("Hide this widget without removing it.")).performClick()
        compose.runOnIdle { assertThat(visibilityChange).isEqualTo("moment" to false) }
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)).performScrollToKey("sleep")
        compose.onNodeWithContentDescription("Show on dashboard, Sleepless nights, Sleep").assert(role).assertIsOff()
        compose.onNodeWithContentDescription("Show graph, Sleepless nights, Sleep").assert(role).assertIsOff().performClick()
        compose.runOnIdle { assertThat(chartChange).isEqualTo("sleep" to ChartStyleUi.AUTO) }
    }

    private fun assertSingleLineFits(text: String, scale: Float) {
        val results = mutableListOf<TextLayoutResult>()
        val node = compose.onNodeWithText(text, useUnmergedTree = true)
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        val layout = results.single()
        val bounds = node.fetchSemanticsNode().boundsInRoot
        val message = buildString {
            append("'$text' at font scale $scale, node bounds=$bounds, text size=${layout.size}")
            append(", paragraph=${layout.multiParagraph.width}×${layout.multiParagraph.height}")
            append(", constraints=${layout.layoutInput.constraints}, overflowWidth=${layout.didOverflowWidth}")
            append(", overflowHeight=${layout.didOverflowHeight}, end=${layout.getLineEnd(0, visibleEnd = true)}")
            append(", line=[${layout.getLineLeft(0)},${layout.getLineTop(0)},${layout.getLineRight(0)},${layout.getLineBottom(0)}]")
        }
        assertWithMessage(message).that(layout.lineCount).isEqualTo(1)
        assertWithMessage(message).that(layout.getLineEnd(0, visibleEnd = true)).isEqualTo(text.length)
        assertWithMessage(message).that(layout.isLineEllipsized(0)).isFalse()
        // GetTextLayoutResult reconstructs the paragraph at the parent's maximum width.
        // Only its rendered line, including every character, must fit in the visible text node.
        assertWithMessage(message).that(layout.getLineLeft(0)).isAtLeast(0f)
        assertWithMessage(message).that(layout.getLineRight(0)).isAtMost(bounds.width)
        assertWithMessage(message).that(layout.getLineTop(0)).isAtLeast(0f)
        assertWithMessage(message).that(layout.getLineBottom(0)).isAtMost(bounds.height)
    }
}
