package dev.opentrack.app.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import dev.opentrack.app.ui.model.CalendarGridUi
import dev.opentrack.app.ui.model.ChartBarUi
import dev.opentrack.app.ui.model.ChartPointUi
import dev.opentrack.app.ui.model.ChartSeriesUi
import dev.opentrack.app.ui.model.DistributionPartUi
import kotlin.math.abs
import kotlin.math.max

@Composable
fun SignalSparkline(
    points: List<ChartPointUi>,
    summary: String,
    color: Color,
    modifier: Modifier = Modifier,
    fillArea: Boolean = false,
) {
    val sorted = remember(points) { points.sortedBy { it.x } }
    Canvas(
        modifier = modifier
            .height(48.dp)
            .semantics(mergeDescendants = true) { contentDescription = summary },
    ) {
        if (sorted.isEmpty()) {
            drawLine(
                color = color.copy(alpha = 0.22f),
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            return@Canvas
        }
        val coordinates = sorted.toOffsets(size.width, size.height, 3.dp.toPx())
        if (coordinates.size == 1) {
            drawCircle(color = color, radius = 4.dp.toPx(), center = coordinates.first())
            return@Canvas
        }
        val line = pathThrough(coordinates)
        if (fillArea) {
            val fill = Path().apply {
                addPath(line)
                lineTo(coordinates.last().x, size.height)
                lineTo(coordinates.first().x, size.height)
                close()
            }
            drawPath(
                path = fill,
                brush = Brush.verticalGradient(
                    colors = listOf(color.copy(alpha = 0.34f), Color.Transparent),
                ),
            )
        }
        drawPath(
            path = line,
            color = color,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
        )
        drawCircle(color = color, radius = 3.dp.toPx(), center = coordinates.last())
    }
}

@Composable
fun SignalScatterPlot(
    points: List<ChartPointUi>,
    summary: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val sorted = remember(points) { points.sortedBy { it.x } }
    Canvas(
        modifier = modifier.height(52.dp).semantics(mergeDescendants = true) { contentDescription = summary },
    ) {
        repeat(3) { index ->
            val y = size.height * index / 2f
            drawLine(Color.Gray.copy(alpha = 0.12f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        sorted.toOffsets(size.width, size.height, 5.dp.toPx()).forEach { point ->
            drawCircle(color.copy(alpha = 0.2f), radius = 6.dp.toPx(), center = point)
            drawCircle(color, radius = 3.dp.toPx(), center = point)
        }
    }
}

@Composable
fun SignalDonutChart(
    parts: List<DistributionPartUi>,
    summary: String,
    modifier: Modifier = Modifier,
) {
    val usable = remember(parts) { parts.filter { it.value > 0f } }
    val total = usable.sumOf { it.value.toDouble() }.toFloat().coerceAtLeast(1f)
    Canvas(
        modifier = modifier.height(60.dp).semantics(mergeDescendants = true) { contentDescription = summary },
    ) {
        val diameter = minOf(size.width, size.height) - 4.dp.toPx()
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val arcSize = Size(diameter, diameter)
        if (usable.isEmpty()) {
            drawArc(
                color = Color.Gray.copy(alpha = 0.18f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 10.dp.toPx()),
            )
            return@Canvas
        }
        var startAngle = -90f
        usable.forEach { part ->
            val sweep = (part.value / total) * 360f
            drawArc(
                color = part.color,
                startAngle = startAngle,
                sweepAngle = (sweep - 2f).coerceAtLeast(0.5f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round),
            )
            startAngle += sweep
        }
    }
}

@Composable
fun SignalLineChart(
    points: List<ChartPointUi>,
    summary: String,
    color: Color,
    startLabel: String,
    endLabel: String,
    modifier: Modifier = Modifier,
) {
    val sorted = remember(points) { points.sortedBy { it.x } }
    var selectedIndex by remember(points) { mutableIntStateOf(if (points.isEmpty()) -1 else points.lastIndex) }
    val selected = sorted.getOrNull(selectedIndex)
    Column(
        modifier = modifier.inspectableChart(
            summary, selected?.let { "${it.label}, ${it.valueLabel}" }, selectedIndex, sorted.size,
        ) { selectedIndex = it },
    ) {
        if (selected != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selected.valueLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = selected.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .pointerInput(sorted) {
                    detectTapGestures { tap ->
                        if (sorted.isNotEmpty() && size.width > 0) {
                            val pointsOnScreen = sorted.toOffsets(size.width.toFloat(), size.height.toFloat(), 8.dp.toPx())
                            selectedIndex = pointsOnScreen.indices.minWith(
                                compareBy({ abs(pointsOnScreen[it].x - tap.x) }, { abs(pointsOnScreen[it].y - tap.y) }),
                            )
                        }
                    }
                },
        ) {
            val gridColor = Color.Gray.copy(alpha = 0.16f)
            repeat(4) { index ->
                val y = size.height * index / 3f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            if (sorted.isEmpty()) return@Canvas
            val coordinates = sorted.toOffsets(size.width, size.height, 8.dp.toPx())
            if (coordinates.size > 1) {
                val line = pathThrough(coordinates)
                val fill = Path().apply {
                    addPath(line)
                    lineTo(coordinates.last().x, size.height)
                    lineTo(coordinates.first().x, size.height)
                    close()
                }
                drawPath(
                    fill,
                    Brush.verticalGradient(listOf(color.copy(alpha = 0.2f), Color.Transparent)),
                )
                drawPath(line, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            }
            coordinates.forEachIndexed { index, offset ->
                if (index == selectedIndex || coordinates.size == 1) {
                    drawCircle(MaterialThemeColorFallback, 5.dp.toPx(), offset)
                    drawCircle(color, 3.dp.toPx(), offset)
                    drawLine(
                        color.copy(alpha = 0.35f),
                        Offset(offset.x, 0f),
                        Offset(offset.x, size.height),
                        1.dp.toPx(),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(startLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(endLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SignalMultiLineChart(
    series: List<ChartSeriesUi>,
    summary: String,
    startLabel: String,
    endLabel: String,
    modifier: Modifier = Modifier,
) {
    val visibleSeries = remember(series) {
        series.map { it.copy(points = it.points.sortedBy { point -> point.x }) }
            .filter { it.points.isNotEmpty() }
    }
    val allPoints = remember(visibleSeries) { visibleSeries.flatMap { it.points } }
    val positions = remember(allPoints) { allPoints.map { it.x }.distinct().sorted() }
    var selectedIndex by remember(positions) { mutableIntStateOf(positions.lastIndex) }
    val selectedX = positions.getOrNull(selectedIndex)
    val selectedValues = remember(visibleSeries, selectedX) {
        visibleSeries.flatMap { item ->
            item.points.filter { it.x == selectedX }.map { item to it }
        }
    }
    val selectedDescription = selectedValues.firstOrNull()?.let { (_, first) ->
        selectedValues.joinToString(prefix = "${first.label}, ") { (item, point) ->
            listOfNotNull(item.label, point.valueLabel, item.unit).joinToString(" ")
        }
    }
    val chartDescription = buildString {
        append(summary)
        visibleSeries.forEach { item ->
            append(". ").append(item.label)
            item.unit?.takeIf { it.isNotBlank() }?.let { append(" in ").append(it) }
        }
    }
    Column(
        modifier = modifier.inspectableChart(chartDescription, selectedDescription, selectedIndex, positions.size) { selectedIndex = it },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        selectedValues.firstOrNull()?.let { (_, point) ->
            Text(point.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        selectedValues.forEach { (item, point) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(item.color))
                    Text(item.label, style = MaterialTheme.typography.labelMedium)
                }
                Text(
                    listOf(point.valueLabel, item.unit).filterNotNull().joinToString(" "),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .pointerInput(positions) {
                    detectTapGestures { tap ->
                        if (positions.isNotEmpty() && size.width > 0) {
                            val minX = positions.first()
                            val maxX = positions.last()
                            val tappedX = minX + (maxX - minX) * (tap.x / size.width).coerceIn(0f, 1f)
                            selectedIndex = positions.indices.minBy { abs(positions[it] - tappedX) }
                        }
                    }
                },
        ) {
            val gridColor = Color.Gray.copy(alpha = 0.16f)
            repeat(4) { index ->
                val y = size.height * index / 3f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            if (allPoints.isEmpty()) return@Canvas
            val minX = allPoints.minOf { it.x }
            val maxX = allPoints.maxOf { it.x }
            val minY = allPoints.minOf { it.y }
            val maxY = allPoints.maxOf { it.y }
            visibleSeries.forEach { item ->
                val coordinates = item.points.toOffsets(size.width, size.height, 8.dp.toPx(), minX, maxX, minY, maxY)
                if (coordinates.size > 1) {
                    drawPath(pathThrough(coordinates), item.color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                }
                coordinates.forEachIndexed { index, coordinate ->
                    val selected = item.points[index].x == selectedX
                    drawCircle(
                        color = item.color,
                        radius = (if (selected) 4f else 2.5f).dp.toPx(),
                        center = coordinate,
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(startLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(endLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        visibleSeries.chunked(2).forEach { rowSeries ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                rowSeries.forEach { item ->
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(item.color))
                        Text(
                            listOf(item.label, item.unit?.let { "($it)" }).filterNotNull().joinToString(" "),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (rowSeries.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private fun Modifier.inspectableChart(
    summary: String,
    selection: String?,
    index: Int,
    size: Int,
    select: (Int) -> Unit,
): Modifier {
    fun move(delta: Int): Boolean {
        val next = index + delta
        if (next !in 0 until size) return false
        select(next)
        return true
    }
    return semantics(mergeDescendants = true) {
        contentDescription = summary
        selection?.let { stateDescription = it }
        liveRegion = LiveRegionMode.Polite
        customActions = buildList {
            if (index > 0) add(CustomAccessibilityAction("Previous point") { move(-1) })
            if (index < size - 1) add(CustomAccessibilityAction("Next point") { move(1) })
        }
    }.onKeyEvent { event ->
        event.type == KeyEventType.KeyDown && when (event.key) {
            Key.DirectionLeft -> move(-1)
            Key.DirectionRight -> move(1)
            else -> false
        }
    }.focusable(enabled = size > 0)
}

@Composable
fun SignalBarChart(
    bars: List<ChartBarUi>,
    summary: String,
    color: Color,
    modifier: Modifier = Modifier,
    plotHeight: Dp = 160.dp,
    showEdgeLabels: Boolean = true,
) {
    val visibleBars = remember(bars) { bars.take(12) }
    val maximum = max(visibleBars.maxOfOrNull { abs(it.value) } ?: 0f, 1f)
    Column(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = summary },
    ) {
        Canvas(Modifier.fillMaxWidth().height(plotHeight)) {
            if (visibleBars.isEmpty()) return@Canvas
            val gap = 6.dp.toPx()
            val barWidth = ((size.width - gap * (visibleBars.size - 1)) / visibleBars.size).coerceAtLeast(2.dp.toPx())
            val zeroY = if (visibleBars.any { it.value < 0f }) size.height / 2f else size.height
            drawLine(
                Color.Gray.copy(alpha = 0.2f),
                Offset(0f, zeroY),
                Offset(size.width, zeroY),
                1.dp.toPx(),
            )
            visibleBars.forEachIndexed { index, bar ->
                val available = if (bar.value < 0) size.height - zeroY else zeroY
                val height = (abs(bar.value) / maximum) * (available - 4.dp.toPx())
                val left = index * (barWidth + gap)
                val top = if (bar.value >= 0) zeroY - height else zeroY
                drawRoundRect(
                    color = bar.color ?: color,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, max(height, 1.dp.toPx())),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                )
            }
        }
        if (showEdgeLabels && visibleBars.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(visibleBars.first().label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (visibleBars.size > 1) {
                    Text(visibleBars.last().label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun SignalDistributionBar(
    parts: List<DistributionPartUi>,
    summary: String,
    modifier: Modifier = Modifier,
    showLegend: Boolean = true,
) {
    val usable = remember(parts) { parts.filter { it.value > 0f } }
    val total = usable.sumOf { it.value.toDouble() }.toFloat().coerceAtLeast(1f)
    Column(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = summary },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(50)),
        ) {
            if (usable.isEmpty()) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
            } else {
                usable.forEach { part ->
                    Box(
                        Modifier
                            .weight(part.value / total)
                            .fillMaxSize()
                            .background(part.color),
                    )
                }
            }
        }
        if (showLegend) {
            usable.chunked(2).forEach { rowParts ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    rowParts.forEach { part ->
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(part.color))
                            Text(
                                text = "${part.label} ${(part.value / total * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (rowParts.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun SignalCalendarHeatmap(
    grid: CalendarGridUi,
    summary: String,
    color: Color,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
    gap: Dp = 5.dp,
) {
    BoxWithConstraints(modifier.semantics { contentDescription = summary }) {
        val labelStyle = MaterialTheme.typography.labelMedium
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val labels = remember(grid) {
            buildList {
                if (grid.showWeekdayHeader) addAll(grid.weekdayLabels.distinct())
                if (grid.showDayNumber) add("28")
                if (grid.showCount) add((grid.days.maxOfOrNull { it.count } ?: 0).toString())
            }
        }
        val labelWidth = with(density) {
            (labels.maxOfOrNull { measurer.measure(it, style = labelStyle.copy(fontWeight = FontWeight.Bold)).size.width } ?: 0).toDp()
        }
        val lineHeight = with(density) { measurer.measure("28", style = labelStyle).size.height.toDp() }
        val minCellWidth = if (compact) 12.dp else maxOf(24.dp, labelWidth + 4.dp)
        val columns = if (grid.columns > 7 && minCellWidth * grid.columns + gap * (grid.columns - 1) > maxWidth) 7 else grid.columns
        val availableWidth = (maxWidth - gap * (columns - 1)) / columns
        val maxCellWidth = if (compact) 18.dp else maxOf(40.dp, minCellWidth)
        val cellWidth = availableWidth.coerceIn(minCellWidth, maxCellWidth)
        val labelLines = (if (grid.showDayNumber) 1 else 0) + (if (grid.showCount) 1 else 0)
        val labeledHeight = lineHeight * labelLines + 4.dp
        val showLabels = !compact || (cellWidth >= labelWidth + 4.dp && cellWidth >= labeledHeight)
        val cellHeight = if (showLabels) maxOf(cellWidth, labeledHeight) else cellWidth
        val rows = remember(grid.days, columns) { grid.days.chunked(columns) }
        val overflow = if (availableWidth < minCellWidth) Modifier.horizontalScroll(rememberScrollState()) else Modifier
        Column(modifier = overflow, verticalArrangement = Arrangement.spacedBy(gap)) {
            if (grid.showWeekdayHeader && cellWidth >= labelWidth) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    grid.weekdayLabels.take(columns).forEach { label ->
                        Box(Modifier.width(cellWidth), contentAlignment = Alignment.Center) {
                            Text(
                                label,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = labelStyle,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { day ->
                        val background = when {
                            !day.visible -> Color.Transparent
                            day.intensity <= 0f -> MaterialTheme.colorScheme.surfaceVariant
                            else -> color.copy(alpha = 0.18f + 0.82f * day.intensity.coerceIn(0f, 1f))
                        }
                        Box(
                            Modifier
                                .size(width = cellWidth, height = cellHeight)
                                .clip(RoundedCornerShape(4.dp))
                                .background(background)
                                .then(
                                    if (day.isToday) Modifier.border(1.5.dp, color, RoundedCornerShape(4.dp))
                                    else Modifier
                                )
                                .semantics { contentDescription = day.contentDescription },
                        ) {
                            if (showLabels && day.visible && grid.showDayNumber) {
                                Text(
                                    day.dayNumber,
                                    modifier = Modifier.align(Alignment.TopStart).padding(start = 2.dp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = labelStyle,
                                )
                            }
                            if (showLabels && day.visible && grid.showCount && day.count > 0) {
                                Text(
                                    day.count.toString(),
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = labelStyle,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun List<ChartPointUi>.toOffsets(width: Float, height: Float, inset: Float): List<Offset> {
    if (isEmpty()) return emptyList()
    return toOffsets(width, height, inset, minOf { it.x }, maxOf { it.x }, minOf { it.y }, maxOf { it.y })
}

private fun List<ChartPointUi>.toOffsets(
    width: Float,
    height: Float,
    inset: Float,
    minX: Double,
    maxX: Double,
    minY: Float,
    maxY: Float,
): List<Offset> {
    val xSpan = maxX - minX
    val ySpan = (maxY - minY).takeIf { abs(it) > 0.0001f } ?: 1f
    return map { point ->
        Offset(
            x = if (xSpan == 0.0) width / 2f else ((point.x - minX) / xSpan).toFloat() * width,
            y = inset + (1f - ((point.y - minY) / ySpan)) * (height - inset * 2),
        )
    }
}

private fun pathThrough(points: List<Offset>) = Path().apply {
    if (points.isNotEmpty()) {
        moveTo(points.first().x, points.first().y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
    }
}

private val MaterialThemeColorFallback = Color(0xFFFDFCF8)
