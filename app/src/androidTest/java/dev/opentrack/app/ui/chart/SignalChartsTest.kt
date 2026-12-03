package dev.opentrack.app.ui.chart

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import dev.opentrack.app.ui.model.CalendarDayUi
import dev.opentrack.app.ui.model.CalendarGridUi
import dev.opentrack.app.ui.model.ChartPointUi
import dev.opentrack.app.ui.model.ChartSeriesUi
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class SignalChartsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun compactCalendarReflowsAllFourteenDatesIntoTwoWeeks() {
        val days = (1..14).map {
            CalendarDayUi(it.toString(), it.toString(), 0, false, true, 0f, "day $it")
        }
        val grid = CalendarGridUi(days, emptyList(), 14, true, false, false)
        compose.setContent {
            SignalCalendarHeatmap(grid, "calendar", Color.Blue, Modifier.width(126.dp).testTag("grid"), compact = true, gap = 2.dp)
        }
        fun day(number: Int) = compose.onNodeWithContentDescription("day $number", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val bounds = compose.onNodeWithTag("grid").fetchSemanticsNode().boundsInRoot
        val first = day(1)
        val eighth = day(8)
        val last = day(14)

        assertThat(eighth.left).isEqualTo(first.left)
        assertThat(eighth.top).isGreaterThan(first.top)
        assertThat(last.width).isGreaterThan(0f)
        assertThat(last.right).isAtMost(bounds.right)
    }

    @Test
    fun lineChartAnnouncesPointsSelectedByAccessibilityAndKeyboard() {
        val points = listOf(ChartPointUi(0.0, 3f, "Monday", "3"), ChartPointUi(1.0, 5f, "Tuesday", "5"))
        compose.setContent { SignalLineChart(points, "Trend", Color.Blue, "Monday", "Tuesday", Modifier.testTag("line")) }
        val line = compose.onNodeWithTag("line")
        line.performCustomAccessibilityActionWithLabel("Previous point")
        line.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Monday, 3"))
        line.requestFocus().performKeyInput { pressKey(Key.DirectionRight) }
        line.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Tuesday, 5"))
    }

    @Test
    fun tappingAnIrregularTrendUsesItsElapsedTimeAxis() {
        val points = listOf(
            ChartPointUi(0.0, 3f, "Dec 1", "3"),
            ChartPointUi(86_400.0, 5f, "Dec 2", "5"),
            ChartPointUi(29 * 86_400.0, 4f, "Dec 30", "4"),
        )
        compose.setContent {
            SignalLineChart(points, "Trend", Color.Blue, "Dec 1", "Dec 30", Modifier.testTag("line"))
        }
        val line = compose.onNodeWithTag("line")
        line.performTouchInput { click(Offset(width / 29f, centerY)) }
        line.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Dec 2, 5"))
    }

    @Test
    fun jointChartNavigatesDistinctPositionsAndAnnouncesUnitsForAllSelectedSeries() {
        val series = listOf(
            ChartSeriesUi("weight", "Weight", "kg", Color.Blue, listOf(ChartPointUi(0.0, 3f, "Monday", "3"))),
            ChartSeriesUi("reps", "Reps", null, Color.Red, listOf(ChartPointUi(0.0, 6f, "Monday", "6"), ChartPointUi(2.0, 9f, "Friday", "9"))),
        )
        compose.setContent { SignalMultiLineChart(series, "Joint", "Monday", "Friday", Modifier.testTag("multi")) }
        val chart = compose.onNodeWithTag("multi")
        chart.requestFocus().performKeyInput { pressKey(Key.DirectionLeft) }
        chart.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Monday, Weight 3 kg, Reps 6"))
        chart.performCustomAccessibilityActionWithLabel("Next point")
        chart.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Friday, Reps 9"))
    }
}
