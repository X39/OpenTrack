package dev.opentrack.app.presentation

import com.google.common.truth.Truth.assertThat
import dev.opentrack.app.domain.model.FieldKind
import dev.opentrack.app.domain.model.CalendarRange
import dev.opentrack.app.domain.model.CalendarSpan
import dev.opentrack.app.domain.model.CalendarWeekStart
import dev.opentrack.app.domain.model.FieldValue
import dev.opentrack.app.domain.model.QuickAddMode
import dev.opentrack.app.domain.model.QuickAddConfig
import dev.opentrack.app.domain.model.QuickPreset
import dev.opentrack.app.domain.model.TimestampPresetMode
import dev.opentrack.app.domain.model.TimestampPrecision
import dev.opentrack.app.domain.model.NumericInputMode
import dev.opentrack.app.domain.model.TrackerDefinition
import dev.opentrack.app.domain.model.TrackerField
import dev.opentrack.app.domain.model.TrackerKind
import dev.opentrack.app.domain.template.StarterTemplates
import dev.opentrack.app.ui.model.QuickLogModeUi
import dev.opentrack.app.ui.model.CalendarRangeUi
import dev.opentrack.app.ui.model.CalendarSpanUi
import dev.opentrack.app.ui.model.CalendarWeekStartUi
import dev.opentrack.app.ui.model.TrackerBuilderAction
import dev.opentrack.app.ui.model.TrackerGlyphUi
import dev.opentrack.app.ui.model.TrackerKindUi
import dev.opentrack.app.ui.theme.SignalPalette
import java.time.Duration
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Test

class TrackerBuilderLogicTest {
    private val clock = Clock.fixed(Instant.parse("2026-08-20T00:00:00Z"), ZoneOffset.UTC)

    @Test
    fun `submitting the same new group draft keeps the tracker and fields together`() {
        val draft = TrackerBuilderLogic.fromTemplate(StarterTemplates.DAILY_CHECK_IN, clock = clock)
        val first = TrackerBuilderLogic.build(draft)
        val retry = TrackerBuilderLogic.build(draft)
        assertThat(retry.id).isEqualTo(first.id)
        assertThat(retry.fields.map { it.id }).isEqualTo(first.fields.map { it.id })
        assertThat(TrackerBuilderLogic.build(TrackerBuilderLogic.fromTemplate(StarterTemplates.DAILY_CHECK_IN)).id)
            .isNotEqualTo(first.id)
    }

    @Test
    fun `editing a duration preset retains all identities notes and other saved presets`() {
        val sleep = StarterTemplates.instantiate(StarterTemplates.SLEEP)
        val field = sleep.fields.single()
        val original = QuickPreset(label = "Full night", order = 2, note = "usual",
            values = mapOf(field.id to FieldValue.DurationValue(Duration.ofHours(8))))
        val other = QuickPreset(label = "Nap", values = mapOf(field.id to FieldValue.DurationValue(Duration.ofMillis(12_345))))
        val tracker = sleep.copy(presets = listOf(other, original), quickAdd = QuickAddConfig(QuickAddMode.DEFAULT_PRESET, original.id))
        val initial = TrackerBuilderLogic.initial(tracker)
        assertThat(initial.quickPreset).isEqualTo("8")
        val renamed = TrackerBuilderLogic.build(TrackerBuilderLogic.reduce(initial, TrackerBuilderAction.NameChanged("Rest")), tracker)
        assertThat(renamed.presets).isEqualTo(tracker.presets)
        assertThat(renamed.quickAdd).isEqualTo(tracker.quickAdd)
        val edit = TrackerBuilderLogic.reduce(initial, TrackerBuilderAction.QuickPresetChanged("0:01"))
        val rebuilt = TrackerBuilderLogic.build(edit, tracker)
        val changed = original.copy(values = mapOf(field.id to FieldValue.DurationValue(Duration.ofMinutes(1))))
        assertThat(rebuilt.presets).isEqualTo(listOf(other, changed))
        assertThat(rebuilt.quickAdd).isEqualTo(tracker.quickAdd)
    }

    @Test
    fun `editing a group preserves timestamp presets referencing removed fields`() {
        val date = TrackerField(label = "At", kind = FieldKind.TIMESTAMP, timestampPrecision = TimestampPrecision.DAY)
        val amount = TrackerField(label = "Weight", kind = FieldKind.VALUE)
        val preset = QuickPreset(label = "Today", note = "note", timestampModes = mapOf(date.id to TimestampPresetMode.TODAY))
        val tracker = TrackerDefinition(name = "Session", kind = TrackerKind.GROUP, fields = listOf(date, amount),
            presets = listOf(preset), quickAdd = QuickAddConfig(QuickAddMode.OPEN_EDITOR))
        val removed = TrackerBuilderLogic.reduce(TrackerBuilderLogic.initial(tracker), TrackerBuilderAction.RemoveField(date.id))
        val rebuilt = TrackerBuilderLogic.build(removed, tracker)
        assertThat(rebuilt.presets).isEqualTo(listOf(preset))
        assertThat(rebuilt.fields.single { it.id == date.id }.archivedAt).isNotNull()
    }

    @Test
    fun `builder rejects partial counter input until a valid increment is entered`() {
        val incoming = TrackerBuilderLogic.fromTemplate(StarterTemplates.WATER).copy(step = 1)
        for (raw in listOf("", "-", "0", "999999999999999999999")) {
            val edited = TrackerBuilderLogic.reduce(incoming, TrackerBuilderAction.CounterDeltaChanged(raw))
            assertThat(edited.counterDelta).isEqualTo(raw)
            assertThat(edited.canContinue).isFalse()
            org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { TrackerBuilderLogic.build(edited) }
        }
        val corrected = TrackerBuilderLogic.reduce(incoming, TrackerBuilderAction.CounterDeltaChanged("-4"))
        assertThat(corrected.canContinue).isTrue()
        assertThat(TrackerBuilderLogic.build(corrected).fields.single().counterQuickDelta).isEqualTo(-4L)
    }

    @Test
    fun `renaming an imported zero increment preserves it until the counter input is edited`() {
        val field = TrackerField(label = "Count", kind = FieldKind.COUNTER, counterQuickDelta = 0L)
        val tracker = TrackerDefinition(name = "Imported", kind = TrackerKind.COUNTER, fields = listOf(field))
        val initial = TrackerBuilderLogic.initial(tracker).copy(step = 1)
        val renamed = TrackerBuilderLogic.reduce(initial, TrackerBuilderAction.NameChanged("Renamed"))

        assertThat(renamed.canContinue).isTrue()
        assertThat(TrackerBuilderLogic.build(renamed, tracker).fields.single().counterQuickDelta).isEqualTo(0L)
        val cleared = TrackerBuilderLogic.reduce(renamed, TrackerBuilderAction.CounterDeltaChanged(""))
        val reentered = TrackerBuilderLogic.reduce(cleared, TrackerBuilderAction.CounterDeltaChanged("0"))
        for (invalid in listOf(cleared, reentered)) {
            assertThat(invalid.canContinue).isFalse()
            org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { TrackerBuilderLogic.build(invalid, tracker) }
        }
    }

    @Test
    fun `counter builder preserves a negative quick delta`() {
        var state = TrackerBuilderLogic.initial()
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.NameChanged("Inventory"))
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.KindSelected(TrackerKindUi.COUNTER))
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.CounterDeltaChanged("-2"))

        val definition = TrackerBuilderLogic.build(state)

        assertThat(definition.fields.single().counterQuickDelta).isEqualTo(-2)
    }

    @Test
    fun `existing tracker and field types are locked`() {
        val field = TrackerField(id = "value", label = "Value", kind = FieldKind.VALUE)
        val existing = TrackerDefinition(
            id = "tracker",
            name = "Weight",
            kind = TrackerKind.VALUE,
            fields = listOf(field),
        )
        var state = TrackerBuilderLogic.initial(existing)

        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.KindSelected(TrackerKindUi.COUNTER))

        assertThat(state.kind).isEqualTo(TrackerKindUi.NUMBER)
    }

    @Test
    fun `duration preset uses the tracker's configured unit`() {
        var state = TrackerBuilderLogic.initial()
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.NameChanged("Sleep"))
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.KindSelected(TrackerKindUi.DURATION))
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.UnitChanged("hours"))
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.QuickModeSelected(QuickLogModeUi.PRESET))
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.QuickPresetChanged("8"))

        val definition = TrackerBuilderLogic.build(state)

        assertThat(definition.quickAdd.mode).isEqualTo(QuickAddMode.DEFAULT_PRESET)
        assertThat(definition.presets.single().values.values.single())
            .isEqualTo(FieldValue.DurationValue(Duration.ofHours(8)))
    }

    @Test
    fun `invalid one-tap value explains the error and blocks advancing and saving`() {
        var state = TrackerBuilderLogic.fromTemplate(StarterTemplates.WEIGHT, clock = clock)
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.Next)
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.Next)
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.QuickModeSelected(QuickLogModeUi.PRESET))
        for (invalid in listOf("", "abc", "NaN", "Infinity")) {
            state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.QuickPresetChanged(invalid))
            assertThat(state.quickPresetError).contains("number")
            assertThat(state.canContinue).isFalse()
            assertThat(TrackerBuilderLogic.reduce(state, TrackerBuilderAction.Next).step).isEqualTo(2)
            org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { TrackerBuilderLogic.build(state) }
        }
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.QuickPresetChanged("72,5"))
        assertThat(state.quickPresetError).isNull()
        assertThat(state.canContinue).isTrue()
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.Next)
        assertThat(state.step).isEqualTo(3)
        val tracker = TrackerBuilderLogic.build(state)
        assertThat(tracker.quickAdd.mode).isEqualTo(QuickAddMode.DEFAULT_PRESET)
        assertThat(tracker.presets.single().values.values.single()).isEqualTo(FieldValue.Decimal(72.5))
    }

    @Test
    fun `editing choice preset keeps its human option label`() {
        val existing = StarterTemplates.instantiate(StarterTemplates.ENERGY)
        val field = existing.fields.single()
        val normal = field.options.first { it.label == "Normal" }
        val preset = dev.opentrack.app.domain.model.QuickPreset(
            id = "preset",
            label = "Normal",
            values = mapOf(field.id to FieldValue.Choice(normal.id)),
        )
        val configured = existing.copy(
            presets = listOf(preset),
            quickAdd = dev.opentrack.app.domain.model.QuickAddConfig(
                QuickAddMode.DEFAULT_PRESET,
                preset.id,
            ),
        )

        val state = TrackerBuilderLogic.initial(configured)
        val rebuilt = TrackerBuilderLogic.build(state, configured)

        assertThat(state.quickPreset).isEqualTo("Normal")
        assertThat(rebuilt.presets.single().values[field.id]).isEqualTo(FieldValue.Choice(normal.id))
    }

    @Test
    fun `editing preserves existing numeric schema`() {
        val existing = StarterTemplates.instantiate(StarterTemplates.WEIGHT)
        var state = TrackerBuilderLogic.initial(existing)
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.UnitChanged("lb"))

        val rebuilt = TrackerBuilderLogic.build(state, existing)

        assertThat(rebuilt.fields.single().unit).isEqualTo("kg")
        assertThat(rebuilt.fields.single().decimalPlaces).isEqualTo(1)
    }

    @Test
    fun `every common template opens as a new editable tracker`() {
        StarterTemplates.available.forEach { template ->
            val state = TrackerBuilderLogic.fromTemplate(template.key, clock = clock)

            assertThat(state.editingTrackerId).isNull()
            assertThat(state.selectedTemplateId).isEqualTo(template.key)
            assertThat(state.canContinue).isTrue()
            assertThat(state.fields.all { !it.structureLocked && !it.requiredLocked }).isTrue()
            assertThat(state.options.all { !it.payloadKindLocked }).isTrue()
            TrackerBuilderLogic.build(state)
        }
    }

    @Test
    fun `workout template follows the selected unit system`() {
        val metric = TrackerBuilderLogic.build(
            TrackerBuilderLogic.fromTemplate(StarterTemplates.WORKOUT_SET, metric = true, clock = clock),
        )
        val imperial = TrackerBuilderLogic.build(
            TrackerBuilderLogic.fromTemplate(StarterTemplates.WORKOUT_SET, metric = false, clock = clock),
        )

        assertThat(metric.fields.single().options.first().payloadUnit).isEqualTo("kg")
        assertThat(imperial.fields.single().options.first().payloadUnit).isEqualTo("lb")
        assertThat(metric.fields.single().options.first().numericInputMode).isEqualTo(NumericInputMode.STEPPER)
        assertThat(metric.fields.single().options.first().numericInputStep).isEqualTo(2.5)
        assertThat(imperial.fields.single().options.first().numericInputStep).isEqualTo(5.0)
        assertThat(metric.fields.single().options.last().numericInputStep).isEqualTo(1.0)
    }

    @Test
    fun `builder persists configurable numeric input`() {
        var state = TrackerBuilderLogic.fromTemplate(StarterTemplates.WEIGHT, clock = clock)
        state = TrackerBuilderLogic.reduce(
            state,
            TrackerBuilderAction.NumericInputModeChanged(dev.opentrack.app.ui.model.NumericInputModeUi.STEPPER),
        )
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.NumericInputStepChanged("0,5"))

        val definition = TrackerBuilderLogic.build(state)
        assertThat(definition.fields.single().numericInputMode).isEqualTo(NumericInputMode.STEPPER)
        assertThat(definition.fields.single().numericInputStep).isEqualTo(0.5)
    }

    @Test
    fun `timestamp builder persists calendar presentation choices`() {
        var state = TrackerBuilderLogic.fromTemplate(StarterTemplates.MOMENT, clock = clock)
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.CalendarShowDayNumberChanged(false))
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.CalendarShowCountChanged(true))
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.CalendarWeekStartChanged(CalendarWeekStartUi.SUNDAY))
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.CalendarSpanChanged(CalendarSpanUi.ONE_WEEK))
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.CalendarRangeChanged(CalendarRangeUi.TWELVE_WEEKS))
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.AccentSelected(SignalPalette.Sky))

        val definition = TrackerBuilderLogic.build(state)

        assertThat(definition.timestampCalendar.showDayNumber).isFalse()
        assertThat(definition.timestampCalendar.showCount).isTrue()
        assertThat(definition.timestampCalendar.weekStart).isEqualTo(CalendarWeekStart.SUNDAY)
        assertThat(definition.timestampCalendar.span).isEqualTo(CalendarSpan.ONE_WEEK)
        assertThat(definition.timestampCalendar.range).isEqualTo(CalendarRange.TWELVE_WEEKS)
        assertThat(definition.colorArgb).isEqualTo(SignalPalette.Sky.value.toLong())
    }

    @Test
    fun `editing a tracker persists its selected icon and color`() {
        val existing = StarterTemplates.instantiate(StarterTemplates.WEIGHT)
        var state = TrackerBuilderLogic.initial(existing)
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.GlyphSelected(TrackerGlyphUi.WATER))
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.AccentSelected(SignalPalette.Coral))

        val rebuilt = TrackerBuilderLogic.build(state, existing)

        assertThat(rebuilt.iconKey).isEqualTo(TrackerGlyphUi.WATER.name)
        assertThat(rebuilt.colorArgb).isEqualTo(SignalPalette.Coral.value.toLong())
    }

    @Test
    fun `new groups open their value form from the plus action`() {
        var state = TrackerBuilderLogic.initial()
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.NameChanged("Gym progress"))
        state = TrackerBuilderLogic.reduce(state, TrackerBuilderAction.KindSelected(TrackerKindUi.GROUP))

        val definition = TrackerBuilderLogic.build(state)

        assertThat(definition.quickAdd.mode).isEqualTo(QuickAddMode.OPEN_EDITOR)
    }
}
