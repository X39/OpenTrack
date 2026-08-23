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
