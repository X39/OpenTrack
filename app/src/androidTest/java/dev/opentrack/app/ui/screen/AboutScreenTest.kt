package dev.opentrack.app.ui.screen

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

class AboutScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun licenseCardOpensTheLicenseOnTheDefaultBranch() {
        var opened: String? = null
        val handler = object : UriHandler {
            override fun openUri(uri: String) { opened = uri }
        }
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides handler) {
                AboutScreen(versionName = "1.0", onBack = {})
            }
        }

        val label = "GNU General Public License v3.0 only"
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(label))
        compose.onNodeWithText(label).performClick()
        compose.runOnIdle { assertThat(opened).isEqualTo("https://github.com/X39/OpenTrack/blob/HEAD/LICENSE") }
    }
}
