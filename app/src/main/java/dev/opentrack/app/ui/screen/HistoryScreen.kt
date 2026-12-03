package dev.opentrack.app.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.opentrack.app.ui.component.EntryRow
import dev.opentrack.app.ui.component.SignalEmptyState
import dev.opentrack.app.ui.component.SignalTopBar
import dev.opentrack.app.ui.component.TrackerGlyph
import dev.opentrack.app.ui.model.HistoryUiState
import dev.opentrack.app.ui.model.TrackerSummaryUi

@Composable
fun HistoryScreen(
    state: HistoryUiState,
    trackers: List<TrackerSummaryUi>,
    onQueryChanged: (String) -> Unit,
    onTrackerFilter: () -> Unit,
    onDateFilter: () -> Unit,
    onClearFilters: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onQuickLog: (String) -> Unit,
    onCreateTracker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeTrackers = trackers.filterNot { it.archived }
    val logTarget = if (state.selectedTrackerId == null) {
        activeTrackers.singleOrNull()
    } else {
        activeTrackers.find { it.id == state.selectedTrackerId }
    }
    var choosingTracker by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        modifier = modifier,
        topBar = {
            SignalTopBar("History", actions = {
                val label = when {
                    logTarget != null -> "Log ${logTarget.name}"
                    activeTrackers.isEmpty() -> "Create tracker"
                    else -> "Choose a tracker to log"
                }
                IconButton(onClick = {
                    when {
                        logTarget != null -> onQuickLog(logTarget.id)
                        activeTrackers.isEmpty() -> onCreateTracker()
                        else -> choosingTracker = true
                    }
                }) { Icon(Icons.Rounded.Add, label) }
            })
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChanged,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                placeholder = { Text("Search entries") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssistChip(
                    onClick = onTrackerFilter,
                    label = { Text(state.selectedTrackerName ?: "All trackers") },
                    leadingIcon = { Icon(Icons.Rounded.FilterList, null, Modifier.padding(2.dp)) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surface),
                )
                AssistChip(
                    onClick = onDateFilter,
                    label = { Text(state.dateRange?.let { "Last ${it.label}" } ?: "Any time") },
                    leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null, Modifier.padding(2.dp)) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surface),
                )
            }
            if (state.isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (state.days.isEmpty()) {
                val title = when {
                    state.query.isNotBlank() -> "No matching entries"
                    state.selectedTrackerName != null && state.dateRange != null -> "No ${state.selectedTrackerName} entries in this range"
                    state.selectedTrackerName != null -> "No ${state.selectedTrackerName} entries"
                    state.dateRange != null -> "No entries in this range"
                    else -> "Nothing logged yet"
                }
                SignalEmptyState(
                    title = title,
                    message = if (state.hasFilters) "Clear the filters to see your full history." else "Your timeline will collect every signal you record.",
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    actionLabel = if (state.hasFilters) "Clear filters" else null,
                    onAction = onClearFilters,
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    state.days.forEach { day ->
                        item(key = "header-${day.label}") {
                            Text(
                                day.label,
                                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        items(day.entries, key = { it.id }) { entry -> EntryRow(entry, { onOpenEntry(entry.id) }) }
                    }
                }
            }
        }
    }
    if (choosingTracker) {
        AlertDialog(
            onDismissRequest = { choosingTracker = false },
            title = { Text("Choose a tracker") },
            text = {
                LazyColumn {
                    items(activeTrackers, key = { it.id }) { tracker ->
                        ListItem(
                            headlineContent = { Text(tracker.name) },
                            leadingContent = { TrackerGlyph(tracker.glyph, tracker.accent, null) },
                            modifier = Modifier.clickable(role = Role.Button) {
                                choosingTracker = false
                                onQuickLog(tracker.id)
                            },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosingTracker = false }) { Text("Cancel") } },
        )
    }
}
