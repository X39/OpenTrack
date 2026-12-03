package dev.opentrack.app.ui.screen

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.opentrack.app.ui.component.SignalEmptyState
import dev.opentrack.app.ui.component.SignalTopBar
import dev.opentrack.app.ui.component.TrackerGlyph
import dev.opentrack.app.ui.model.DashboardEditorItemUi
import dev.opentrack.app.ui.model.DashboardEditorUiState
import dev.opentrack.app.ui.model.ChartStyleUi
import dev.opentrack.app.ui.model.WidgetSizeUi

@Composable
fun DashboardEditorScreen(
    state: DashboardEditorUiState,
    onBack: () -> Unit,
    onAddWidget: () -> Unit,
    onToggleVisible: (String, Boolean) -> Unit,
    onSizeChanged: (String, WidgetSizeUi) -> Unit,
    onChartStyleChanged: (String, ChartStyleUi) -> Unit,
    onRemoveWidget: (String) -> Unit,
    onMoveWidget: (String, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { SignalTopBar("Customize dashboard", onBack = onBack) },
        bottomBar = {
            Button(
                onClick = onAddWidget,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
                Icon(Icons.Rounded.Add, null)
                Spacer(Modifier.size(8.dp))
                Text(if (state.hasTrackers) "Add widget" else "Create tracker")
            }
        },
    ) { padding ->
        if (state.items.isEmpty()) {
            SignalEmptyState(
                title = "A blank canvas",
                message = if (state.hasTrackers) {
                    "Add useful summaries and charts from your trackers, then arrange them to suit your day."
                } else {
                    "Create a tracker first, then add its summaries and charts here."
                },
                actionLabel = if (state.hasTrackers) "Add widget" else "Create tracker",
                onAction = onAddWidget,
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        "Choose what appears, reorder widgets, and show or hide each graph. Compact widgets share a row when space allows.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                itemsIndexed(state.items, key = { _, item -> item.widget.id }) { index, item ->
                    EditorWidgetRow(
                        item = item,
                        canMoveUp = index > 0,
                        canMoveDown = index < state.items.lastIndex,
                        onToggle = { onToggleVisible(item.widget.id, it) },
                        onSizeChanged = { onSizeChanged(item.widget.id, it) },
                        onChartStyleChanged = { onChartStyleChanged(item.widget.id, it) },
                        onRemove = { onRemoveWidget(item.widget.id) },
                        onMoveUp = { onMoveWidget(item.widget.id, -1) },
                        onMoveDown = { onMoveWidget(item.widget.id, 1) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorWidgetRow(
    item: DashboardEditorItemUi,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: (Boolean) -> Unit,
    onSizeChanged: (WidgetSizeUi) -> Unit,
    onChartStyleChanged: (ChartStyleUi) -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val subject = if (item.widget.title.equals(item.trackerName, ignoreCase = true)) {
        item.widget.title
    } else {
        "${item.widget.title}, ${item.trackerName}"
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrackerGlyph(item.widget.glyph, item.widget.accent, null, Modifier.size(40.dp))
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.widget.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        item.widget.metric,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SettingSwitch(
                label = "Show on dashboard",
                widgetTitle = subject,
                supporting = "Hide this widget without removing it.",
                checked = item.visible,
                onCheckedChange = onToggle,
            )
            Text("Size", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = item.widget.size == WidgetSizeUi.COMPACT,
                    onClick = { onSizeChanged(WidgetSizeUi.COMPACT) },
                    label = { Text("Compact") },
                )
                FilterChip(
                    selected = item.widget.size == WidgetSizeUi.WIDE,
                    onClick = { onSizeChanged(WidgetSizeUi.WIDE) },
                    label = { Text("Full width") },
                )
            }
            val graphVisible = item.chartStyle != ChartStyleUi.NONE
            SettingSwitch(
                label = "Show graph",
                widgetTitle = subject,
                supporting = if (graphVisible) "Choose how this widget visualizes its entries." else "Only the summary value will be shown.",
                checked = graphVisible,
                onCheckedChange = { enabled ->
                    onChartStyleChanged(if (enabled) ChartStyleUi.AUTO else ChartStyleUi.NONE)
                },
            )
            if (graphVisible) Text("Graph style", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (graphVisible) Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item.availableChartStyles.forEach { style ->
                    FilterChip(
                        selected = item.chartStyle == style,
                        onClick = { onChartStyleChanged(style) },
                        label = { Text(style.label) },
                    )
                }
            }
            Text("Position", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = onMoveUp, enabled = canMoveUp) {
                    Icon(Icons.Rounded.ArrowUpward, null)
                    Text("Move up")
                }
                OutlinedButton(onClick = onMoveDown, enabled = canMoveDown) {
                    Icon(Icons.Rounded.ArrowDownward, null)
                    Text("Move down")
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onRemove) {
                    Icon(Icons.Rounded.DeleteOutline, null)
                    Text("Remove widget")
                }
            }
        }
    }
}

@Composable
private fun SettingSwitch(
    label: String,
    widgetTitle: String,
    supporting: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .semantics { contentDescription = "$label, $widgetTitle" },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            // The row already announces this label together with the tracker name.
            Text(label, modifier = Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge)
            Text(
                supporting,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
