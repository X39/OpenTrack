package dev.opentrack.app.presentation

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TrackerNavigationTest {
    @Test
    fun `cancel and save return to the same tracker and original tab`() {
        for (tab in listOf(MainTab.DASHBOARD, MainTab.TRACKERS)) {
            val origin = AppDestination.Main(tab)
            val detail = AppDestination.TrackerDetail("water", origin)
            val editor = AppDestination.TrackerBuilder(detail, detail.trackerId)

            assertThat(detail.backDestination()).isEqualTo(origin)
            assertThat(editor.backDestination()).isEqualTo(detail)
            assertThat(editor.savedDetail("water")).isEqualTo(detail)
            assertThat(editor.savedDetail("water").backDestination()).isEqualTo(origin)
        }
    }

    @Test
    fun `a newly created tracker returns to the screen that launched the builder`() {
        for (origin in listOf(AppDestination.Main(MainTab.HISTORY), AppDestination.DashboardEditor)) {
            val builder = AppDestination.TrackerBuilder(origin)

            assertThat(builder.backDestination()).isEqualTo(origin)
            assertThat(builder.savedDetail("new").backDestination()).isEqualTo(origin)
        }
    }
}
