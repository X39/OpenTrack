package dev.opentrack.app.presentation

import com.google.common.truth.Truth.assertThat
import dev.opentrack.app.domain.model.ChoiceOption
import dev.opentrack.app.domain.model.EnumPayloadKind
import dev.opentrack.app.domain.model.FieldKind
import dev.opentrack.app.domain.model.FieldValue
import dev.opentrack.app.domain.model.TimestampPrecision
import dev.opentrack.app.domain.model.TrackerDefinition
import dev.opentrack.app.domain.model.TrackerField
import dev.opentrack.app.domain.model.TrackerKind
import dev.opentrack.app.domain.template.StarterTemplates
import dev.opentrack.app.ui.model.BuilderPayloadKindUi
import dev.opentrack.app.ui.model.QuickLogAction
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import dev.opentrack.app.domain.model.RecordedAt
import dev.opentrack.app.domain.model.TrackerEntry
import org.junit.Test

class QuickLogLogicTest {
    private val clock = Clock.fixed(Instant.parse("2026-08-19T08:30:00Z"), ZoneOffset.UTC)

    @Test
    fun `note edits preserve duration values in the configured unit down to a millisecond`() {
        val tracker = StarterTemplates.instantiate(StarterTemplates.SLEEP, clock = clock)
        val field = tracker.fields.single()
        val timestamp = RecordedAt.now(TimestampPrecision.DATE_TIME, clock)
        for (duration in listOf(Duration.ofHours(8), Duration.ofMillis(1), Duration.ofMillis(28_801_041))) {
            val stored = mapOf(field.id to FieldValue.DurationValue(duration))
            val entry = TrackerEntry(trackerId = tracker.id, recordedAt = timestamp, values = stored)
            val draft = QuickLogLogic.reduce(QuickLogLogic.initial(tracker, entry, clock), QuickLogAction.NoteChanged("Rested"))
            if (duration == Duration.ofHours(8)) assertThat(draft.ui.value).isEqualTo("8")
            assertThat(draft.ui.canSave).isTrue()
            assertThat(QuickLogLogic.values(draft)).isEqualTo(stored)
        }
    }

    @Test
    fun `archived group answers and historical choice payloads survive note edits`() {
        val old = TrackerField(label = "Old weight", kind = FieldKind.VALUE, archivedAt = clock.instant())
        val choice = ChoiceOption(label = "Previous session", payloadKind = EnumPayloadKind.DURATION,
            payloadUnit = "days", archivedAt = clock.instant())
        val exercise = TrackerField(label = "Exercise", kind = FieldKind.ENUM,
            options = listOf(choice, ChoiceOption(label = "New session")))
        val group = TrackerDefinition(name = "Sessions", kind = TrackerKind.GROUP, fields = listOf(old, exercise))
        val values = mapOf(old.id to FieldValue.Decimal(9.0),
            exercise.id to FieldValue.Choice(choice.id, FieldValue.DurationValue(Duration.ofMillis(2_000))))
        val entry = TrackerEntry(trackerId = group.id, recordedAt = RecordedAt.now(TimestampPrecision.DAY, clock), values = values)
        val draft = QuickLogLogic.reduce(QuickLogLogic.initial(group, entry, clock), QuickLogAction.NoteChanged("Note"))
        assertThat(draft.ui.canSave).isTrue()
        assertThat(draft.ui.fields.single().options.single { it.selected }.id).isEqualTo(choice.id)
        assertThat(QuickLogLogic.values(draft)).isEqualTo(values)
        assertThat(QuickLogLogic.initial(group, clock = clock).ui.fields.single().options.map { it.id }).doesNotContain(choice.id)
    }

    @Test
    fun `hours stepper accepts clock input and tolerates a partially typed duration`() {
        val sleep = StarterTemplates.instantiate(StarterTemplates.SLEEP, clock = clock)
        val field = sleep.fields.single().copy(numericInputMode = dev.opentrack.app.domain.model.NumericInputMode.STEPPER)
        val initial = QuickLogLogic.initial(sleep.copy(fields = listOf(field)), clock = clock)
        val minute = QuickLogLogic.reduce(initial, QuickLogAction.ValueChanged("0:01"))
        val stepped = QuickLogLogic.reduce(minute, QuickLogAction.ValueStepped(1))
        assertThat(stepped.ui.canSave).isTrue()
        assertThat(QuickLogLogic.values(stepped)[field.id]).isEqualTo(FieldValue.DurationValue(Duration.ofMinutes(61)))
        val partial = QuickLogLogic.reduce(initial, QuickLogAction.ValueChanged("1:"))
        val stillPartial = QuickLogLogic.reduce(partial, QuickLogAction.ValueStepped(1))
        assertThat(stillPartial.ui.value).isEqualTo("1:")
        assertThat(stillPartial.ui.canSave).isFalse()
    }

    @Test
    fun `invalid manual counters never save a prior value`() {
        val tracker = StarterTemplates.instantiate(StarterTemplates.WATER, clock = clock)
        var draft = QuickLogLogic.reduce(QuickLogLogic.initial(tracker, clock = clock), QuickLogAction.CounterDeltaChanged("5"))
        for (raw in listOf("", "-", "9223372036854775808")) {
            draft = QuickLogLogic.reduce(draft, QuickLogAction.CounterDeltaChanged(raw))
            assertThat(draft.ui.counterDelta).isEqualTo(raw)
            assertThat(draft.ui.canSave).isFalse()
        }
        draft = QuickLogLogic.reduce(draft, QuickLogAction.CounterDeltaChanged("-3"))
        assertThat(QuickLogLogic.values(draft)[tracker.fields.single().id]).isEqualTo(FieldValue.Integer(-3))
    }

    @Test
    fun `optional answers and timestamps can be cleared on existing entries`() {
        val whenField = TrackerField(label = "Start", kind = FieldKind.TIMESTAMP, required = false, timestampPrecision = TimestampPrecision.DAY)
        val yes = TrackerField(label = "Completed", kind = FieldKind.BOOLEAN, required = false)
        val option = ChoiceOption(label = "Swimming")
        val exercise = TrackerField(label = "Exercise", kind = FieldKind.ENUM, required = false, options = listOf(option))
        val group = TrackerDefinition(name = "Training", kind = TrackerKind.GROUP, fields = listOf(yes, whenField, exercise))
        val date = RecordedAt.now(TimestampPrecision.DAY, clock)
        val entry = TrackerEntry(trackerId = group.id, recordedAt = date, values = mapOf(
            yes.id to FieldValue.BooleanValue(false), whenField.id to FieldValue.Timestamp(date),
            exercise.id to FieldValue.Choice(option.id)))
        var draft = QuickLogLogic.initial(group, entry, clock)
        for (field in group.fields) draft = QuickLogLogic.reduce(draft, QuickLogAction.ClearField(field.id))
        assertThat(draft.ui.canSave).isTrue()
        assertThat(draft.fieldTimestamps).isEmpty()
        assertThat(QuickLogLogic.values(draft)).isEmpty()
    }

    @Test
    fun `enum payload input records its type and unit`() {
        val tracker = StarterTemplates.instantiate(StarterTemplates.WORKOUT_SET, clock = clock)
        val field = tracker.fields.single()
        val bench = field.options.first { it.label == "Bench press" }

        val initial = QuickLogLogic.initial(tracker, clock = clock)
        val optionUi = initial.ui.options.first { it.id == bench.id }
        assertThat(optionUi.payloadKind).isEqualTo(BuilderPayloadKindUi.NUMBER)
        assertThat(optionUi.payloadUnit).isEqualTo("kg")
        assertThat(initial.ui.canSave).isFalse()

        val selected = QuickLogLogic.reduce(initial, QuickLogAction.OptionSelected(bench.id))
        assertThat(selected.ui.canSave).isFalse()
        val completed = QuickLogLogic.reduce(selected, QuickLogAction.ValueChanged("82.5"))

        assertThat(completed.ui.canSave).isTrue()
        assertThat(QuickLogLogic.values(completed)[field.id])
            .isEqualTo(FieldValue.Choice(bench.id, FieldValue.Decimal(82.5)))
    }

    @Test
    fun `mixed group validates required timestamp and enum payload`() {
        val timestamp = TrackerField(
            id = "when",
            label = "Started",
            kind = FieldKind.TIMESTAMP,
            timestampPrecision = TimestampPrecision.DATE_TIME,
        )
        val option = ChoiceOption(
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
            options = listOf(option),
        )
        val tracker = TrackerDefinition(
            id = "workout",
            name = "Workout",
            kind = TrackerKind.GROUP,
            fields = listOf(timestamp, exercise),
        )

        val initial = QuickLogLogic.initial(tracker, clock = clock)
        assertThat(initial.fieldTimestamps).containsKey(timestamp.id)
        assertThat(initial.ui.canSave).isFalse()

        val selected = QuickLogLogic.reduce(
            initial,
            QuickLogAction.FieldOptionSelected(exercise.id, option.id),
        )
        val completed = QuickLogLogic.reduce(
            selected,
            QuickLogAction.FieldChanged(exercise.id, "20"),
        )
        val values = QuickLogLogic.values(completed)

        assertThat(completed.ui.canSave).isTrue()
        assertThat(values[timestamp.id]).isInstanceOf(FieldValue.Timestamp::class.java)
        assertThat(values[exercise.id])
            .isEqualTo(FieldValue.Choice(option.id, FieldValue.Integer(20)))
    }

    @Test
    fun `duration numeric input respects configured hours`() {
        val tracker = StarterTemplates.instantiate(StarterTemplates.SLEEP, clock = clock)
        val draft = QuickLogLogic.reduce(
            QuickLogLogic.initial(tracker, clock = clock),
            QuickLogAction.ValueChanged("8"),
        )

        assertThat(draft.ui.canSave).isTrue()
        assertThat(QuickLogLogic.values(draft)[tracker.fields.single().id])
            .isEqualTo(FieldValue.DurationValue(Duration.ofHours(8)))
    }

    @Test
    fun `note edits preserve a duration in its displayed unit and explicit changes use that unit`() {
        val sleep = StarterTemplates.instantiate(StarterTemplates.SLEEP, clock = clock)
        val eightHours = FieldValue.DurationValue(Duration.ofHours(8))
        val units = mapOf(
            "hours" to ("8" to Duration.ofHours(2)),
            "minutes" to ("480" to Duration.ofMinutes(2)),
            "seconds" to ("28800" to Duration.ofSeconds(2)),
        )
        for ((unit, expected) in units) {
            val field = sleep.fields.single().copy(unit = unit)
            val tracker = sleep.copy(fields = listOf(field))
            val entry = TrackerEntry(
                trackerId = tracker.id,
                recordedAt = RecordedAt.DateTime(clock.instant(), ZoneOffset.UTC),
                values = mapOf(field.id to eightHours),
            )
            val initial = QuickLogLogic.initial(tracker, entry, clock)
            assertThat(initial.ui.value).isEqualTo(expected.first)
            val noted = QuickLogLogic.reduce(initial, QuickLogAction.NoteChanged("Updated"))
            assertThat(noted.ui.canSave).isTrue()
            assertThat(QuickLogLogic.values(noted)).isEqualTo(entry.values)
            val changed = QuickLogLogic.reduce(noted, QuickLogAction.ValueChanged("2"))
            assertThat(QuickLogLogic.values(changed)[field.id]).isEqualTo(FieldValue.DurationValue(expected.second))
        }
    }

    @Test
    fun `group duration and choice payload retain persisted milliseconds across a note edit`() {
        val duration = TrackerField(label = "Elapsed", kind = FieldKind.DURATION, unit = "hours")
        val option = ChoiceOption(label = "Run", payloadKind = EnumPayloadKind.DURATION, payloadLabel = "Time", payloadUnit = "seconds")
        val choice = TrackerField(label = "Exercise", kind = FieldKind.ENUM, options = listOf(option))
        val tracker = TrackerDefinition(name = "Session", kind = TrackerKind.GROUP, fields = listOf(duration, choice))
        val precise = FieldValue.DurationValue(Duration.ofMillis(1_234))
        val entry = TrackerEntry(
            trackerId = tracker.id,
            recordedAt = RecordedAt.DateTime(clock.instant(), ZoneOffset.UTC),
            values = mapOf(duration.id to precise, choice.id to FieldValue.Choice(option.id, precise)),
        )
        val initial = QuickLogLogic.initial(tracker, entry, clock)
        assertThat(initial.ui.fields.single { it.id == choice.id }.value).isEqualTo("1.234")
        val noted = QuickLogLogic.reduce(initial, QuickLogAction.NoteChanged("Updated"))
        assertThat(QuickLogLogic.values(noted)).isEqualTo(entry.values)
        val changed = QuickLogLogic.reduce(noted, QuickLogAction.FieldChanged(choice.id, "2.5"))
        assertThat(QuickLogLogic.values(changed)[choice.id])
            .isEqualTo(FieldValue.Choice(option.id, FieldValue.DurationValue(Duration.ofMillis(2_500))))
    }

    @Test
    fun `non finite numeric input never enables save`() {
        val tracker = StarterTemplates.instantiate(StarterTemplates.WEIGHT, clock = clock)
        val draft = QuickLogLogic.reduce(
            QuickLogLogic.initial(tracker, clock = clock),
            QuickLogAction.ValueChanged("NaN"),
        )

        assertThat(draft.ui.canSave).isFalse()
    }

    @Test
    fun `decimal comma from localized keyboard is accepted`() {
        val tracker = StarterTemplates.instantiate(StarterTemplates.WEIGHT, clock = clock)
        val draft = QuickLogLogic.reduce(
            QuickLogLogic.initial(tracker, clock = clock),
            QuickLogAction.ValueChanged("72,5"),
        )

        assertThat(draft.ui.canSave).isTrue()
        assertThat(QuickLogLogic.values(draft)[tracker.fields.single().id])
            .isEqualTo(FieldValue.Decimal(72.5))
    }

    @Test
    fun `workout stepper resumes latest exercise and retains a draft per exercise`() {
        val tracker = StarterTemplates.instantiate(StarterTemplates.WORKOUT_SET, clock = clock)
        val field = tracker.fields.single()
        val bench = field.options.first { it.label == "Bench press" }
        val butterfly = field.options.first { it.label == "Butterfly" }
        val older = Instant.parse("2026-08-19T07:00:00Z")
        val recent = listOf(
            TrackerEntry(
                trackerId = tracker.id,
                recordedAt = RecordedAt.DateTime(older, ZoneOffset.UTC),
                values = mapOf(field.id to FieldValue.Choice(butterfly.id, FieldValue.Decimal(40.0))),
                createdAt = older,
                updatedAt = older,
            ),
            TrackerEntry(
                trackerId = tracker.id,
                recordedAt = RecordedAt.DateTime(clock.instant(), ZoneOffset.UTC),
                values = mapOf(field.id to FieldValue.Choice(bench.id, FieldValue.Decimal(80.0))),
                createdAt = clock.instant(),
                updatedAt = clock.instant(),
            ),
        )

        var draft = QuickLogLogic.initial(tracker, clock = clock, recentEntries = recent)
        assertThat(draft.ui.options.first { it.id == bench.id }.selected).isTrue()
        assertThat(draft.ui.value).isEqualTo("80.0")

        draft = QuickLogLogic.reduce(draft, QuickLogAction.ValueStepped(1))
        assertThat(draft.ui.value).isEqualTo("82.5")
        draft = QuickLogLogic.reduce(draft, QuickLogAction.OptionSelected(butterfly.id))
        assertThat(draft.ui.value).isEqualTo("40.0")
        draft = QuickLogLogic.reduce(draft, QuickLogAction.ValueStepped(1))
        assertThat(draft.ui.value).isEqualTo("42.5")
        draft = QuickLogLogic.reduce(draft, QuickLogAction.OptionSelected(bench.id))

        assertThat(draft.ui.value).isEqualTo("82.5")
        assertThat(QuickLogLogic.values(draft)[field.id])
            .isEqualTo(FieldValue.Choice(bench.id, FieldValue.Decimal(82.5)))
    }

    @Test
    fun `stepper decimal arithmetic is stable and duration cannot become negative`() {
        val weight = StarterTemplates.instantiate(StarterTemplates.WEIGHT, clock = clock).let { tracker ->
            tracker.copy(fields = tracker.fields.map { it.copy(
                numericInputMode = dev.opentrack.app.domain.model.NumericInputMode.STEPPER,
                numericInputStep = 0.1,
            ) })
        }
        var draft = QuickLogLogic.initial(weight, clock = clock)
        repeat(3) { draft = QuickLogLogic.reduce(draft, QuickLogAction.ValueStepped(1)) }
        assertThat(draft.ui.value).isEqualTo("0.3")

        val sleep = StarterTemplates.instantiate(StarterTemplates.SLEEP, clock = clock).let { tracker ->
            tracker.copy(fields = tracker.fields.map { it.copy(
                numericInputMode = dev.opentrack.app.domain.model.NumericInputMode.STEPPER,
                numericInputStep = 0.5,
            ) })
        }
        val nonnegative = QuickLogLogic.reduce(
            QuickLogLogic.initial(sleep, clock = clock),
            QuickLogAction.ValueStepped(-1),
        )
        assertThat(nonnegative.ui.value).isEqualTo("0")
    }

    @Test
    fun `editing an entry uses its stored exercise rather than a newer suggestion`() {
        val tracker = StarterTemplates.instantiate(StarterTemplates.WORKOUT_SET, clock = clock)
        val field = tracker.fields.single()
        val bench = field.options.first()
        val pushUps = field.options.last()
        val editing = TrackerEntry(
            trackerId = tracker.id,
            recordedAt = RecordedAt.DateTime(clock.instant(), ZoneOffset.UTC),
            values = mapOf(field.id to FieldValue.Choice(pushUps.id, FieldValue.Integer(12))),
        )
        val newer = editing.copy(
            id = "newer",
            values = mapOf(field.id to FieldValue.Choice(bench.id, FieldValue.Decimal(90.0))),
            updatedAt = clock.instant().plusSeconds(60),
        )

        val draft = QuickLogLogic.initial(tracker, editing, clock, listOf(newer))

        assertThat(draft.ui.options.first { it.id == pushUps.id }.selected).isTrue()
        assertThat(draft.ui.value).isEqualTo("12")
    }
}
