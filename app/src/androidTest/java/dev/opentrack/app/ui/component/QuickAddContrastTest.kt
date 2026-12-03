package dev.opentrack.app.ui.component

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.opentrack.app.ui.theme.SignalPalette
import dev.opentrack.app.ui.theme.SignalTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuickAddContrastTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun plusContrastsWithEachFillInLightAndDarkThemes() {
        val accents = mapOf("Energy" to SignalPalette.Sun, "Workout set" to SignalPalette.Coral, "Weight" to SignalPalette.Moss)
        var dark by mutableStateOf(false)
        compose.setContent {
            SignalTheme(darkTheme = dark) {
                Surface {
                    Row {
                        accents.forEach { (name, accent) -> QuickAddButton("Log $name", accent, {}) }
                    }
                }
            }
        }

        for (darkTheme in listOf(false, true)) {
            compose.runOnIdle { dark = darkTheme }
            for ((name, accent) in accents) {
                val button = compose.onNodeWithContentDescription("Log $name")
                button.assertHasClickAction().assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
                val pixels = button.captureToImage().toPixelMap()
                // Sample inside the solid plus and inside the circle, clear of the icon and antialiased edges.
                val plus = pixels[pixels.width / 2, pixels.height / 2].luminance()
                val fill = pixels[pixels.width / 4, pixels.height / 2]
                assertEquals("$name button fill", accent.toArgb(), fill.toArgb())
                val background = fill.luminance()
                val contrast = (maxOf(plus, background) + 0.05f) / (minOf(plus, background) + 0.05f)
                assertTrue("$name quick-add contrast was $contrast (dark theme = $darkTheme)", contrast >= 3f)
            }
        }
    }
}
