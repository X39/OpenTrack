package dev.opentrack.app.presentation

import com.google.common.truth.Truth.assertThat
import dev.opentrack.app.domain.model.ChoiceOption
import dev.opentrack.app.domain.model.Aggregation
import dev.opentrack.app.domain.model.AnalyticsMetric
import dev.opentrack.app.domain.model.ChartStyle
import dev.opentrack.app.domain.model.CalendarRange
import dev.opentrack.app.domain.model.CalendarSpan
import dev.opentrack.app.domain.model.CalendarWeekStart
import dev.opentrack.app.domain.model.Dashboard
import dev.opentrack.app.domain.model.DashboardSeries
import dev.opentrack.app.domain.model.DashboardWidget
import dev.opentrack.app.domain.model.DashboardWidgetKind
import dev.opentrack.app.domain.model.FieldKind
import dev.opentrack.app.domain.model.FieldValue
import dev.opentrack.app.domain.model.EnumPayloadKind
import dev.opentrack.app.domain.model.RecordedAt
import dev.opentrack.app.domain.model.TrackerDefinition
import dev.opentrack.app.domain.model.TrackerEntry
import dev.opentrack.app.domain.model.TrackerField
import dev.opentrack.app.domain.model.TrackerKind
import dev.opentrack.app.domain.model.TimestampCalendarConfig
import dev.opentrack.app.ui.model.DateRangeUi
import dev.opentrack.app.ui.model.DetailTabUi
import dev.opentrack.app.ui.model.DetailChartUi
import dev.opentrack.app.ui.model.DetailStatisticsModeUi
import dev.opentrack.app.ui.model.WidgetChartUi
import dev.opentrack.app.ui.model.ChartStyleUi
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Test

class UiModelMapperTest {
    private val now = Instant.parse("2026-08-19T12:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    @Test
    fun `detail date ranges update the visible statistics`() {
        val field = TrackerField(id = "value", label = "Weight", kind = FieldKind.VALUE)
        val tracker = TrackerDefinition(
            id = "weight",
            name = "Weight",
            kind = TrackerKind.VALUE,
            fields = listOf(field),
        )
        val entries = listOf(2L, 10L, 100L).map { ageInDays ->
            TrackerEntry(
                id = "entry-$ageInDays",
                trackerId = tracker.id,
                recordedAt = RecordedAt.Day(LocalDate.now(clock).minusDays(ageInDays)),
                values = mapOf(field.id to FieldValue.Decimal(ageInDays.toDouble())),
            )
        }

        val week = UiModelMapper.detail(
            tracker, entries, DetailTabUi.OVERVIEW, DateRangeUi.WEEK, clock,
        )
        val month = UiModelMapper.detail(
            tracker, entries, DetailTabUi.OVERVIEW, DateRangeUi.MONTH, clock,
        )
        val all = UiModelMapper.detail(
            tracker, entries, DetailTabUi.OVERVIEW, DateRangeUi.ALL, clock,
        )

        assertThat(week.insights.first().value).isEqualTo("1")
        assertThat(month.insights.first().value).isEqualTo("2")
        assertThat(all.insights.first().value).isEqualTo("3")
        assertThat((week.charts.single() as DetailChartUi.Line).points).hasSize(1)
        assertThat((month.charts.single() as DetailChartUi.Line).points).hasSize(2)
        val points = (all.charts.single() as DetailChartUi.Line).points
        assertThat(points).hasSize(3)
        val dayInSeconds = 86_400.0
        assertThat(points[1].x - points[0].x).isEqualTo(90 * dayInSeconds)
        assertThat(points[2].x - points[1].x).isEqualTo(8 * dayInSeconds)
    }

    @Test
    fun `same-day readings use elapsed time at millisecond precision`() {
        val field = TrackerField(label = "Temperature", kind = FieldKind.VALUE)
        val tracker = TrackerDefinition(name = "Room", kind = TrackerKind.VALUE, fields = listOf(field))
        val entries = listOf(0L, 500L, 3_600_000L).map { offset ->
            TrackerEntry(
                trackerId = tracker.id,
                recordedAt = RecordedAt.DateTime(now.plusMillis(offset), ZoneOffset.UTC),
                values = mapOf(field.id to FieldValue.Decimal(offset.toDouble())),
            )
        }
        val detail = UiModelMapper.detail(tracker, entries, DetailTabUi.OVERVIEW, DateRangeUi.ALL, clock)
        val line = detail.charts.filterIsInstance<DetailChartUi.Line>().single()
        assertThat(line.points[1].x - line.points[0].x).isEqualTo(0.5)
        assertThat(line.points.last().x - line.points.first().x).isEqualTo(3600.0)
        assertThat(line.startLabel).isEqualTo("2026-08-19 12:00")
        assertThat(line.endLabel).isEqualTo("2026-08-19 13:00")
    }

    @Test
    fun `distribution colors stay with each answer when a range reverses its rank`() {
        val first = ChoiceOption(id = "a", label = "Walk")
        val second = ChoiceOption(id = "b", label = "Run")
        val field = TrackerField(label = "Movement", kind = FieldKind.ENUM, options = listOf(second, first))
        val flag = TrackerField(label = "Done", kind = FieldKind.BOOLEAN)
        val tracker = TrackerDefinition(name = "Day", kind = TrackerKind.GROUP, fields = listOf(field, flag))
        val entries = listOf(10L to true, 9L to true, 8L to true, 3L to true, 2L to false, 1L to false).map { (age, answer) ->
            TrackerEntry(
                trackerId = tracker.id,
                recordedAt = RecordedAt.Day(LocalDate.now(clock).minusDays(age)),
                values = mapOf(
                    field.id to FieldValue.Choice(if (answer) first.id else second.id),
                    flag.id to FieldValue.BooleanValue(answer),
                ),
            )
        }
        fun distributions(range: DateRangeUi) = UiModelMapper.detail(tracker, entries, DetailTabUi.OVERVIEW, range, clock)
            .charts.filterIsInstance<DetailChartUi.Distribution>().associateBy { it.title }
        val week = distributions(DateRangeUi.WEEK)
        val all = distributions(DateRangeUi.ALL)
        for (title in listOf("Movement", "Done")) {
            val recent = week.getValue(title).parts
            val lifetime = all.getValue(title).parts
            assertThat(recent.first().label).isNotEqualTo(lifetime.first().label)
            assertThat(recent.map { it.color }.distinct()).hasSize(2)
            assertThat(recent.associate { it.label to it.color }).isEqualTo(lifetime.associate { it.label to it.color })
        }
    }

    @Test
    fun `group detail exposes activity and field specific charts`() {
        val value = TrackerField(id = "value", label = "Weight", kind = FieldKind.VALUE)
        val moodOption = ChoiceOption(id = "high", label = "High", radioScore = 3.0)
        val mood = TrackerField(
            id = "mood",
            label = "Energy",
            kind = FieldKind.RADIO,
            options = listOf(
                ChoiceOption(id = "low", label = "Low", radioScore = 1.0),
                moodOption,
            ),
        )
        val flag = TrackerField(id = "flag", label = "Exercised", kind = FieldKind.BOOLEAN)
        val tracker = TrackerDefinition(
            id = "check-in",
            name = "Check-in",
            kind = TrackerKind.GROUP,
            fields = listOf(value, mood, flag),
        )
        val entry = TrackerEntry(
            trackerId = tracker.id,
            recordedAt = RecordedAt.Day(LocalDate.of(2026, 8, 19)),
            values = mapOf(
                value.id to FieldValue.Decimal(72.4),
                mood.id to FieldValue.Choice(moodOption.id),
                flag.id to FieldValue.BooleanValue(true),
            ),
        )

        val detail = UiModelMapper.detail(
            tracker,
            listOf(entry),
            DetailTabUi.OVERVIEW,
            DateRangeUi.ALL,
            clock,
        )

        assertThat(detail.charts.map { it.title })
            .containsExactly("Joint progress", "Activity", "Weight", "Energy", "Energy trend", "Exercised")
            .inOrder()
    }

    @Test
    fun `an unpinned first tracker is absent from both dashboard and editor`() {
        val tracker = TrackerDefinition(name = "Coffee", kind = TrackerKind.TIMESTAMP)

        val firstRun = UiModelMapper.dashboard(listOf(tracker), emptyList(), emptyList(), clock)
        val customizedEmpty = UiModelMapper.dashboard(
            listOf(tracker),
            emptyList(),
            listOf(Dashboard(id = "dashboard", widgets = emptyList())),
            clock,
        )

        assertThat(firstRun.widgets).isEmpty()
        val editor = UiModelMapper.dashboardEditor(listOf(tracker), emptyList(), emptyList(), clock)
        assertThat(editor.items).isEmpty()
        assertThat(editor.hasTrackers).isTrue()
        assertThat(customizedEmpty.widgets).isEmpty()
    }

    @Test
    fun `finite history ranges scan the source once and include only their inclusive dates`() {
        val tracker = TrackerDefinition(id = "moment", name = "Moment", kind = TrackerKind.TIMESTAMP)
        val today = LocalDate.now(clock)
        val records = (-1L..8L).map { age ->
            TrackerEntry(id = age.toString(), trackerId = tracker.id, recordedAt = RecordedAt.Day(today.minusDays(age)))
        }
        var reads = 0
        val entries = object : AbstractList<TrackerEntry>() {
            override val size = records.size
            override fun get(index: Int): TrackerEntry {
                reads++
                return records[index]
            }
        }
        val history = UiModelMapper.history(listOf(tracker), entries, "", null, DateRangeUi.WEEK, clock)

        assertThat(history.days.flatMap { it.entries }.map { it.id }).containsExactlyElementsIn((0..6).map(Int::toString))
        assertThat(reads).isEqualTo(entries.size)
        val overview = UiModelMapper.detail(tracker, records, DetailTabUi.OVERVIEW, DateRangeUi.WEEK, clock)
        assertThat(overview.entries.map { it.id }).doesNotContain("-1")
        val all = UiModelMapper.history(listOf(tracker), records, "", null, DateRangeUi.ALL, clock)
        assertThat(all.days.flatMap { it.entries }.map { it.id }).contains("-1")
    }

    @Test
    fun `the entries tab always exposes historical records outside the overview filter`() {
        val tracker = TrackerDefinition(name = "Moment", kind = TrackerKind.TIMESTAMP)
        val old = TrackerEntry(trackerId = tracker.id, recordedAt = RecordedAt.Day(LocalDate.now(clock).minusDays(90)))

        val overview = UiModelMapper.detail(tracker, listOf(old), DetailTabUi.OVERVIEW, DateRangeUi.MONTH, clock)
        val history = UiModelMapper.detail(tracker, listOf(old), DetailTabUi.ENTRIES, DateRangeUi.MONTH, clock)

        assertThat(overview.headline).isEqualTo("No entries in this range")
        assertThat(history.entries.map { it.id }).containsExactly(old.id)
        assertThat(history.headline).isEqualTo("Recorded")
    }

    @Test
    fun `running total bars show the closing balance of each bucket`() {
        val field = TrackerField(label = "Serving", kind = FieldKind.COUNTER)
        val tracker = TrackerDefinition(name = "Water", kind = TrackerKind.COUNTER, fields = listOf(field))
        val today = LocalDate.now(clock)
        val entries = listOf(1L, 1L, -1L).mapIndexed { index, delta ->
            TrackerEntry(
                trackerId = tracker.id,
                recordedAt = RecordedAt.Day(if (index < 2) today.minusDays(1) else today),
                values = mapOf(field.id to FieldValue.Integer(delta)),
            )
        }
        val series = DashboardSeries(trackerId = tracker.id, fieldId = field.id, metric = AnalyticsMetric.COUNTER_RUNNING_TOTAL, aggregation = Aggregation.SUM)
        val widget = DashboardWidget(kind = DashboardWidgetKind.CHART, chartStyle = ChartStyle.BAR, series = listOf(series))
        val model = UiModelMapper.dashboard(listOf(tracker), entries, listOf(Dashboard(widgets = listOf(widget))), clock).widgets.single()
        val bars = (model.chart as WidgetChartUi.Bars).bars

        assertThat(model.metric).isEqualTo("1")
        assertThat(bars.map { it.value }).containsExactly(2f, 1f).inOrder()
    }

    @Test
    fun `calendar counts follow the configured weeks even when the summary period is empty`() {
        val tracker = TrackerDefinition(
            name = "Moment", kind = TrackerKind.TIMESTAMP,
            timestampCalendar = TimestampCalendarConfig(range = CalendarRange.TWELVE_WEEKS),
        )
        val today = LocalDate.now(clock)
        val oldDate = today.minusDays(45)
        val entries = listOf(oldDate, today.minusDays(100), today.plusDays(1)).map {
            TrackerEntry(trackerId = tracker.id, recordedAt = RecordedAt.Day(it))
        }
        val widget = DashboardWidget(
            kind = DashboardWidgetKind.CHART,
            series = listOf(DashboardSeries(trackerId = tracker.id, metric = AnalyticsMetric.OCCURRENCE_COUNT)),
        )
        val model = UiModelMapper.dashboard(listOf(tracker), entries, listOf(Dashboard(widgets = listOf(widget))), clock).widgets.single()
        val calendar = model.chart as WidgetChartUi.Calendar

        assertThat(model.metric).isEqualTo("0 recorded")
        assertThat(calendar.grid.days.single { it.key == oldDate.toString() }.count).isEqualTo(1)
        assertThat(calendar.grid.days.sumOf { it.count }).isEqualTo(1)
    }

    @Test
    fun `latest summary follows recorded time rather than creation time`() {
        val field = TrackerField(id = "value", label = "Value", kind = FieldKind.VALUE)
        val tracker = TrackerDefinition(
            id = "weight",
            name = "Weight",
            kind = TrackerKind.VALUE,
            fields = listOf(field),
        )
        val laterRecorded = TrackerEntry(
            id = "later-recorded",
            trackerId = tracker.id,
            recordedAt = RecordedAt.Day(LocalDate.of(2026, 8, 19)),
            values = mapOf(field.id to FieldValue.Decimal(72.0)),
            createdAt = Instant.parse("2026-08-18T00:00:00Z"),
        )
        val laterCreated = TrackerEntry(
            id = "later-created",
            trackerId = tracker.id,
            recordedAt = RecordedAt.Day(LocalDate.of(2026, 8, 18)),
            values = mapOf(field.id to FieldValue.Decimal(99.0)),
            createdAt = Instant.parse("2026-08-19T23:00:00Z"),
        )

        val summary = UiModelMapper.trackerSummaries(
            listOf(tracker),
            listOf(laterRecorded, laterCreated),
            includeArchived = false,
            clock = clock,
        ).single()

        assertThat(summary.lastValue).isEqualTo("72")
    }

    @Test
    fun `dashboard honors configured true rate metric`() {
        val field = TrackerField(id = "state", label = "State", kind = FieldKind.BOOLEAN)
        val tracker = TrackerDefinition(
            id = "energy",
            name = "Energy",
            kind = TrackerKind.BOOLEAN,
            fields = listOf(field),
        )
        val entries = listOf(true, false).mapIndexed { index, value ->
            TrackerEntry(
                id = "entry-$index",
                trackerId = tracker.id,
                recordedAt = RecordedAt.Day(LocalDate.of(2026, 8, 18 + index)),
                values = mapOf(field.id to FieldValue.BooleanValue(value)),
            )
        }
        val widget = DashboardWidget(
            id = "widget",
            kind = DashboardWidgetKind.SUMMARY,
            chartStyle = ChartStyle.DISTRIBUTION,
            series = listOf(
                DashboardSeries(
                    trackerId = tracker.id,
                    fieldId = field.id,
                    metric = AnalyticsMetric.TRUE_RATE,
                    aggregation = Aggregation.AVERAGE,
                ),
            ),
        )

        val dashboard = UiModelMapper.dashboard(
            listOf(tracker),
            entries,
            listOf(Dashboard(id = "dashboard", widgets = listOf(widget))),
            clock,
        )

        assertThat(dashboard.widgets.single().metric).isEqualTo("50%")
    }

    @Test
    fun `timestamp calendar exposes counts labels alignment and configured span`() {
        val tracker = TrackerDefinition(
            id = "moments",
            name = "Moments",
            kind = TrackerKind.TIMESTAMP,
            timestampCalendar = TimestampCalendarConfig(
                showDayNumber = true,
                showCount = true,
                showWeekdayHeader = true,
                weekStart = CalendarWeekStart.SUNDAY,
                span = CalendarSpan.TWO_WEEKS,
                range = CalendarRange.FOUR_WEEKS,
            ),
        )
        val entries = List(2) { index ->
            TrackerEntry(
                id = "entry-$index",
                trackerId = tracker.id,
                recordedAt = RecordedAt.Day(LocalDate.of(2026, 8, 19)),
            )
        }

        val detail = UiModelMapper.detail(
            tracker, entries, DetailTabUi.OVERVIEW, DateRangeUi.ALL, clock,
            weekStartsMonday = true,
        )
        val calendar = detail.charts.single() as DetailChartUi.Calendar
        val today = calendar.grid.days.single { it.isToday }

        assertThat(calendar.grid.columns).isEqualTo(14)
        assertThat(calendar.grid.days).hasSize(28)
        assertThat(calendar.grid.weekdayLabels.first()).isEqualTo("S")
        assertThat(LocalDate.parse(calendar.grid.days.first().key).dayOfWeek.name).isEqualTo("SUNDAY")
        assertThat(today.dayNumber).isEqualTo("19")
        assertThat(today.count).isEqualTo(2)
        assertThat(today.contentDescription).contains("2 entries")
    }

    @Test
    fun `group exercise payloads expose kg progress across time`() {
        val bench = ChoiceOption(
            id = "bench",
            label = "Bench press",
            payloadKind = EnumPayloadKind.DECIMAL,
            payloadLabel = "Weight",
            payloadUnit = "kg",
        )
        val exercise = TrackerField(
            id = "exercise",
            label = "Exercise",
            kind = FieldKind.ENUM,
            options = listOf(bench),
        )
        val tracker = TrackerDefinition(
            id = "gym",
            name = "Gym progress",
            kind = TrackerKind.GROUP,
            fields = listOf(exercise),
        )
        val entries = listOf(60.0, 67.5).mapIndexed { index, weight ->
            TrackerEntry(
                id = "set-$index",
                trackerId = tracker.id,
                recordedAt = RecordedAt.Day(LocalDate.of(2026, 8, 18 + index)),
                values = mapOf(exercise.id to FieldValue.Choice(bench.id, FieldValue.Decimal(weight))),
            )
        }

        val detail = UiModelMapper.detail(
            tracker, entries, DetailTabUi.OVERVIEW, DateRangeUi.ALL, clock,
        )
        val progress = detail.charts.filterIsInstance<DetailChartUi.Line>()
            .single { it.title == "Bench press · Weight" }

        assertThat(progress.summary).isEqualTo("2 values in kg")
        assertThat(progress.points.map { it.y }).containsExactly(60f, 67.5f).inOrder()
        assertThat(detail.jointStatisticsAvailable).isFalse()
        assertThat(detail.statisticsMode).isEqualTo(DetailStatisticsModeUi.INDIVIDUAL)
    }

    @Test
    fun `workout payloads expose joint progress on one globally aligned timeline`() {
        val bench = ChoiceOption(
            id = "bench",
            label = "Bench press",
            payloadKind = EnumPayloadKind.DECIMAL,
            payloadLabel = "Weight",
            payloadUnit = "kg",
        )
        val pushUps = ChoiceOption(
            id = "push-ups",
            label = "Push-ups",
            payloadKind = EnumPayloadKind.INTEGER,
            payloadLabel = "Repetitions",
            payloadUnit = "reps",
        )
        val exercise = TrackerField(
            id = "exercise",
            label = "Exercise",
            kind = FieldKind.ENUM,
            options = listOf(bench, pushUps),
        )
        val tracker = TrackerDefinition(
            id = "workout",
            name = "Workout",
            kind = TrackerKind.ENUM,
            fields = listOf(exercise),
        )
        val entries = listOf(
            Triple("bench-1", LocalDate.of(2026, 8, 17), FieldValue.Choice(bench.id, FieldValue.Decimal(60.0))),
            Triple("push-1", LocalDate.of(2026, 8, 18), FieldValue.Choice(pushUps.id, FieldValue.Integer(20))),
            Triple("bench-2", LocalDate.of(2026, 8, 19), FieldValue.Choice(bench.id, FieldValue.Decimal(67.5))),
        ).map { (id, date, value) ->
            TrackerEntry(
                id = id,
                trackerId = tracker.id,
                recordedAt = RecordedAt.Day(date),
                values = mapOf(exercise.id to value),
            )
        }

        val detail = UiModelMapper.detail(
            tracker, entries, DetailTabUi.OVERVIEW, DateRangeUi.ALL, clock,
        )
        val joint = detail.charts.filterIsInstance<DetailChartUi.MultiLine>().single()

        assertThat(detail.insights.map { it.label }).containsNoneOf("Average", "Range")
        val benchOnly = UiModelMapper.detail(tracker, entries.filter { it.id.startsWith("bench") }, DetailTabUi.OVERVIEW, DateRangeUi.ALL, clock)
        assertThat(benchOnly.insights.map { it.label }).contains("Average")
        assertThat(detail.jointStatisticsAvailable).isTrue()
        assertThat(detail.statisticsMode).isEqualTo(DetailStatisticsModeUi.JOINT)
        assertThat(joint.summary).isEqualTo("3 values across 2 series")
        assertThat(joint.startLabel).isEqualTo("2026-08-17")
        assertThat(joint.endLabel).isEqualTo("2026-08-19")
        assertThat(joint.series.map { it.label })
            .containsExactly("Bench press · Weight", "Push-ups · Repetitions").inOrder()
        assertThat(joint.series.map { it.unit }).containsExactly("kg", "reps").inOrder()
        assertThat(joint.series.map { it.color }.distinct()).hasSize(2)
        assertThat(joint.series.single { it.id == "exercise:bench" }.points.map { it.x })
            .containsExactly(Instant.parse("2026-08-17T00:00:00Z").epochSecond.toDouble(), Instant.parse("2026-08-19T00:00:00Z").epochSecond.toDouble()).inOrder()
        assertThat(joint.series.single { it.id == "exercise:push-ups" }.points.map { it.x })
            .containsExactly(Instant.parse("2026-08-18T00:00:00Z").epochSecond.toDouble())
    }

    @Test
    fun `joint progress respects the selected date range and individual mode`() {
        val first = ChoiceOption(id = "first", label = "First", payloadKind = EnumPayloadKind.DECIMAL, payloadUnit = "kg")
        val second = ChoiceOption(id = "second", label = "Second", payloadKind = EnumPayloadKind.DECIMAL, payloadUnit = "kg")
        val field = TrackerField(id = "exercise", label = "Exercise", kind = FieldKind.ENUM, options = listOf(first, second))
        val tracker = TrackerDefinition(id = "workout", name = "Workout", kind = TrackerKind.ENUM, fields = listOf(field))
        val entries = listOf(
            TrackerEntry(trackerId = tracker.id, recordedAt = RecordedAt.Day(LocalDate.of(2026, 7, 1)), values = mapOf(field.id to FieldValue.Choice(first.id, FieldValue.Decimal(40.0)))),
            TrackerEntry(trackerId = tracker.id, recordedAt = RecordedAt.Day(LocalDate.of(2026, 8, 18)), values = mapOf(field.id to FieldValue.Choice(first.id, FieldValue.Decimal(60.0)))),
            TrackerEntry(trackerId = tracker.id, recordedAt = RecordedAt.Day(LocalDate.of(2026, 8, 19)), values = mapOf(field.id to FieldValue.Choice(second.id, FieldValue.Decimal(50.0)))),
        )

        val detail = UiModelMapper.detail(
            tracker,
            entries,
            DetailTabUi.OVERVIEW,
            DateRangeUi.WEEK,
            clock,
            statisticsMode = DetailStatisticsModeUi.INDIVIDUAL,
        )
        val joint = detail.charts.filterIsInstance<DetailChartUi.MultiLine>().single()

        assertThat(detail.statisticsMode).isEqualTo(DetailStatisticsModeUi.INDIVIDUAL)
        assertThat(joint.series.flatMap { it.points }.map { it.y }).containsExactly(60f, 50f)
    }

    @Test
    fun `dashboard maps area scatter and donut to distinct graph models`() {
        val valueField = TrackerField(id = "value", label = "Weight", kind = FieldKind.VALUE)
        val valueTracker = TrackerDefinition(
            id = "weight",
            name = "Weight",
            kind = TrackerKind.VALUE,
            fields = listOf(valueField),
        )
        val valueEntries = listOf(70.0, 71.0).mapIndexed { index, value ->
            TrackerEntry(
                trackerId = valueTracker.id,
                recordedAt = RecordedAt.Day(LocalDate.of(2026, 8, 18 + index)),
                values = mapOf(valueField.id to FieldValue.Decimal(value)),
            )
        }
        fun widget(style: ChartStyle) = DashboardWidget(
            id = style.name,
            kind = DashboardWidgetKind.CHART,
            chartStyle = style,
            series = listOf(
                DashboardSeries(
                    trackerId = valueTracker.id,
                    fieldId = valueField.id,
                    metric = AnalyticsMetric.NUMERIC_VALUE,
                    aggregation = Aggregation.LAST,
                ),
            ),
        )

        val area = UiModelMapper.dashboard(
            listOf(valueTracker), valueEntries,
            listOf(Dashboard(widgets = listOf(widget(ChartStyle.AREA)))), clock,
        ).widgets.single().chart
        val scatter = UiModelMapper.dashboard(
            listOf(valueTracker), valueEntries,
            listOf(Dashboard(widgets = listOf(widget(ChartStyle.SCATTER)))), clock,
        ).widgets.single().chart

        assertThat(area).isInstanceOf(WidgetChartUi.Area::class.java)
        assertThat(scatter).isInstanceOf(WidgetChartUi.Scatter::class.java)

        val booleanField = TrackerField(id = "done", label = "Done", kind = FieldKind.BOOLEAN)
        val booleanTracker = TrackerDefinition(
            id = "habit",
            name = "Habit",
            kind = TrackerKind.BOOLEAN,
            fields = listOf(booleanField),
        )
        val booleanEntries = listOf(true, false).mapIndexed { index, value ->
            TrackerEntry(
                trackerId = booleanTracker.id,
                recordedAt = RecordedAt.Day(LocalDate.of(2026, 8, 18 + index)),
                values = mapOf(booleanField.id to FieldValue.BooleanValue(value)),
            )
        }
        val donutWidget = DashboardWidget(
            kind = DashboardWidgetKind.CHART,
            chartStyle = ChartStyle.DONUT,
            series = listOf(
                DashboardSeries(
                    trackerId = booleanTracker.id,
                    fieldId = booleanField.id,
                    metric = AnalyticsMetric.TRUE_RATE,
                    aggregation = Aggregation.AVERAGE,
                ),
            ),
        )
        val donut = UiModelMapper.dashboard(
            listOf(booleanTracker), booleanEntries,
            listOf(Dashboard(widgets = listOf(donutWidget))), clock,
        ).widgets.single().chart
        val editor = UiModelMapper.dashboardEditor(
            listOf(booleanTracker), booleanEntries,
            listOf(Dashboard(widgets = listOf(donutWidget))), clock,
        )

        assertThat(donut).isInstanceOf(WidgetChartUi.Donut::class.java)
        assertThat(editor.items.single().availableChartStyles).contains(ChartStyleUi.DONUT)
        assertThat(editor.items.single().availableChartStyles).doesNotContain(ChartStyleUi.SCATTER)
    }

    @Test
    fun `dashboard can hide a graph while keeping its summary`() {
        val field = TrackerField(id = "weight", label = "Weight", kind = FieldKind.VALUE)
        val tracker = TrackerDefinition(
            id = "tracker",
            name = "Body weight",
            kind = TrackerKind.VALUE,
            fields = listOf(field),
        )
        val entry = TrackerEntry(
            trackerId = tracker.id,
            recordedAt = RecordedAt.Day(LocalDate.now(clock)),
            values = mapOf(field.id to FieldValue.Decimal(72.5)),
        )
        val widget = DashboardWidget(
            id = "widget",
            kind = DashboardWidgetKind.SUMMARY,
            chartStyle = ChartStyle.NONE,
            series = listOf(
                DashboardSeries(
                    trackerId = tracker.id,
                    fieldId = field.id,
                    metric = AnalyticsMetric.LATEST_VALUE,
                    aggregation = Aggregation.LAST,
                ),
            ),
        )

        val dashboard = UiModelMapper.dashboard(
            listOf(tracker), listOf(entry), listOf(Dashboard(widgets = listOf(widget))), clock,
        )
        val editor = UiModelMapper.dashboardEditor(
            listOf(tracker), listOf(entry), listOf(Dashboard(widgets = listOf(widget))), clock,
        )

        assertThat(dashboard.widgets.single().metric).isNotEqualTo("Not tracked")
        assertThat(dashboard.widgets.single().chart).isEqualTo(WidgetChartUi.None)
        assertThat(editor.items.single().chartStyle).isEqualTo(ChartStyleUi.NONE)
    }

    @Test
    fun `hidden dashboard widget remains available in the editor`() {
        val tracker = TrackerDefinition(id = "tracker", name = "Coffee", kind = TrackerKind.TIMESTAMP)
        val widget = DashboardWidget(
            id = "hidden-widget",
            kind = DashboardWidgetKind.LAST_RECORDED,
            visible = false,
            series = listOf(
                DashboardSeries(
                    trackerId = tracker.id,
                    metric = AnalyticsMetric.LAST_RECORDED,
                    aggregation = Aggregation.LAST,
                ),
            ),
        )
        val configured = listOf(Dashboard(widgets = listOf(widget)))

        val dashboard = UiModelMapper.dashboard(listOf(tracker), emptyList(), configured, clock)
        val editor = UiModelMapper.dashboardEditor(listOf(tracker), emptyList(), configured, clock)

        assertThat(dashboard.widgets).isEmpty()
        assertThat(editor.items.single().widget.id).isEqualTo("hidden-widget")
        assertThat(editor.items.single().visible).isFalse()
    }
}
