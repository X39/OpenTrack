package dev.opentrack.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.opentrack.app.ui.component.SignalEmptyState
import dev.opentrack.app.ui.component.SignalTopBar
import dev.opentrack.app.ui.component.TrackerWidgetCard
import dev.opentrack.app.ui.model.DashboardUiState
import dev.opentrack.app.ui.model.WidgetSizeUi

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onOpenTracker: (String) -> Unit,
    onQuickLog: (String) -> Unit,
    onCustomize: () -> Unit,
    onCreateTracker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val fontScale = LocalDensity.current.fontScale
        val cardWidth = (maxWidth - 32.dp - 12.dp) / 2
        val columns = if (cardWidth >= 140.dp * fontScale) 2 else 1
        val stackToolbar = maxWidth < 300.dp * fontScale
        Scaffold(
            topBar = {
                val actions: @Composable () -> Unit = {
                    IconButton(onClick = onCreateTracker) { Icon(Icons.Rounded.Add, "Create tracker") }
                    TextButton(onClick = onCustomize) {
                        Icon(Icons.Rounded.Edit, null)
                        Text("Edit dashboard")
                    }
                }
                if (stackToolbar) {
                    Column {
                        SignalTopBar(title = state.greeting)
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End) {
                            actions()
                        }
                    }
                } else {
                    SignalTopBar(title = state.greeting, actions = actions)
                }
            },
        ) { innerPadding ->
            DashboardGrid(state, columns, onOpenTracker, onQuickLog, onCreateTracker, Modifier.padding(innerPadding))
        }
    }
}

@Composable
private fun DashboardGrid(
    state: DashboardUiState,
    columns: Int,
    onOpenTracker: (String) -> Unit,
    onQuickLog: (String) -> Unit,
    onCreateTracker: () -> Unit,
    modifier: Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.dateLabel.isNotBlank()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    state.dateLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }
        if (state.isLoading) {
            item(span = { GridItemSpan(maxLineSpan) }) { CircularProgressIndicator() }
        } else if (state.widgets.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SignalEmptyState(
                    title = "Start noticing",
                    message = "Create a tracker and its most useful signal will appear here.",
                    actionLabel = "Create tracker",
                    onAction = onCreateTracker,
                )
            }
        } else {
            items(
                items = state.widgets,
                key = { it.id },
                span = { GridItemSpan(if (it.size == WidgetSizeUi.WIDE) maxLineSpan else 1) },
            ) { widget ->
                TrackerWidgetCard(
                    widget = widget,
                    onOpen = { onOpenTracker(widget.trackerId) },
                    onQuickLog = { onQuickLog(widget.trackerId) },
                )
            }
        }
    }
}
