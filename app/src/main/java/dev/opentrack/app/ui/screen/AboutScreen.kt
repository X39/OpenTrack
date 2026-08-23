package dev.opentrack.app.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.opentrack.app.ui.component.SectionHeader
import dev.opentrack.app.ui.component.SignalTopBar

private const val PROJECT_URL = "https://github.com/X39/OpenTrack"
private const val PROJECT_LICENSE_URL = "$PROJECT_URL/blob/main/LICENSE"
private const val APACHE_LICENSE_URL = "https://www.apache.org/licenses/LICENSE-2.0"

private data class LibraryGroup(
    val name: String,
    val components: String,
    val license: String,
    val licenseUrl: String,
)

private val libraryGroups = listOf(
    LibraryGroup(
        name = "AndroidX",
        components = "Core, Activity, Lifecycle, Navigation, DataStore and Room",
        license = "Apache License 2.0",
        licenseUrl = APACHE_LICENSE_URL,
    ),
    LibraryGroup(
        name = "Jetpack Compose",
        components = "Compose UI, Foundation, Material 3 and Material Icons",
        license = "Apache License 2.0",
        licenseUrl = APACHE_LICENSE_URL,
    ),
    LibraryGroup(
        name = "Kotlin",
        components = "Kotlin standard library, Coroutines and Serialization",
        license = "Apache License 2.0",
        licenseUrl = APACHE_LICENSE_URL,
    ),
)

@Composable
fun AboutScreen(
    versionName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    Scaffold(modifier = modifier, topBar = { SignalTopBar("About OpenTrack", onBack = onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.primary)
                        Text("OpenTrack", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Version $versionName",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "A local-first app for flexible personal tracking.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item { LinkCard(Icons.Rounded.Code, "Source code", PROJECT_URL) { uriHandler.openUri(PROJECT_URL) } }

            item { SectionHeader("OpenTrack license", Modifier.padding(top = 8.dp)) }
            item {
                LicenseCard(
                    title = "GNU General Public License v3.0 only",
                    description = "OpenTrack is free software licensed under GPL-3.0-only. View the complete license text on GitHub.",
                    onClick = { uriHandler.openUri(PROJECT_LICENSE_URL) },
                )
            }

            item { SectionHeader("Third-party software", Modifier.padding(top = 8.dp)) }
            items(libraryGroups.size) { index ->
                val group = libraryGroups[index]
                LicenseCard(
                    title = group.name,
                    description = "${group.components}\n${group.license}",
                    onClick = { uriHandler.openUri(group.licenseUrl) },
                )
            }
            item {
                Text(
                    "The names and licenses above cover the runtime library families used by OpenTrack. Build and test tools are not included in the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun LinkCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Open link", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LicenseCard(title: String, description: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Gavel, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Open license", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
