package dev.opentrack.app.presentation

import dev.opentrack.app.domain.model.EnumPayloadKind
import dev.opentrack.app.domain.model.FieldKind
import dev.opentrack.app.domain.model.FieldValue
import dev.opentrack.app.domain.model.RecordedAt
import dev.opentrack.app.domain.model.NumericInputMode
import dev.opentrack.app.domain.model.TrackerDefinition
import dev.opentrack.app.domain.model.TrackerEntry
import dev.opentrack.app.domain.model.TrackerField
import dev.opentrack.app.ui.model.BuilderFieldKindUi
import dev.opentrack.app.ui.model.BuilderPayloadKindUi
import dev.opentrack.app.ui.model.QuickLogAction
import dev.opentrack.app.ui.model.QuickLogFieldUi
import dev.opentrack.app.ui.model.QuickLogOptionUi
import dev.opentrack.app.ui.model.QuickLogUiState
import dev.opentrack.app.ui.model.NumericInputModeUi
import java.math.BigDecimal
import java.time.Clock

internal object QuickLogLogic {
    fun initial(
        tracker: TrackerDefinition,
        existing: TrackerEntry? = null,
        clock: Clock = Clock.systemDefaultZone(),
        recentEntries: List<TrackerEntry> = emptyList(),
    ): QuickLogDraft {
        val activeFields = tracker.fields.filter { it.archivedAt == null }.sortedBy { it.order }
        val first = activeFields.firstOrNull()
        val recordedAt = existing?.recordedAt ?: RecordedAt.now(tracker.timestampPrecision, clock)
        val fieldTimestamps = activeFields.mapNotNull { field ->
            if (field.kind != FieldKind.TIMESTAMP) return@mapNotNull null
            val stored = (existing?.values?.get(field.id) as? FieldValue.Timestamp)?.value
            val value = stored ?: if (field.required) {
                RecordedAt.now(field.timestampPrecision ?: tracker.timestampPrecision, clock)
            } else null
            value?.let { field.id to it }
        }.toMap()
        val latestEntry = recentEntries.asSequence()
            .filter { it.trackerId == tracker.id }
            .maxByOrNull { it.recordedSortKey() }
        val suggestedFirstValue = first?.let { field ->
            latestEntry?.values?.get(field.id)?.takeIf { value ->
                when (value) {
                    is FieldValue.Choice -> field.options.firstOrNull { it.id == value.optionId && it.archivedAt == null }
                        ?.numericInputMode == NumericInputMode.STEPPER
                    else -> field.numericInputMode == NumericInputMode.STEPPER
                }
            }
        }
        val firstValue = first?.let { existing?.values?.get(it.id) } ?: if (existing == null) suggestedFirstValue else null
        val selectedOptionId = (firstValue as? FieldValue.Choice)?.optionId
        val options = when (first?.kind) {
            FieldKind.ENUM, FieldKind.RADIO -> first.options.filter {
                it.archivedAt == null || (existing != null && it.id == selectedOptionId)
            }.map {
                QuickLogOptionUi(
                    id = it.id,
                    label = it.label,
                    supporting = it.payloadLabel,
                    selected = it.id == selectedOptionId,
                    payloadKind = it.payloadKind.toUi(),
                    payloadUnit = it.payloadUnit,
                    numericInputMode = it.numericInputMode.toUi(),
                    numericInputStep = it.numericInputStep,
                )
            }
            FieldKind.BOOLEAN -> listOf(
                QuickLogOptionUi("true", "Yes", selected = (firstValue as? FieldValue.BooleanValue)?.value == true),
                QuickLogOptionUi("false", "No", selected = (firstValue as? FieldValue.BooleanValue)?.value == false),
            )
            else -> emptyList()
        }
        val value = firstValue?.editableFor(first).orEmpty()
        val fields = if (tracker.kind == dev.opentrack.app.domain.model.TrackerKind.GROUP) {
            activeFields.map { field ->
                val stored = existing?.values?.get(field.id)
                val selectedId = (stored as? FieldValue.Choice)?.optionId
                    ?: (stored as? FieldValue.BooleanValue)?.value?.toString()
                QuickLogFieldUi(
                    id = field.id,
                    label = field.label,
                    value = when (stored) {
                        null -> if (field.kind == FieldKind.TIMESTAMP && field.required) {
                            fieldTimestamps[field.id]?.fullLabel().orEmpty()
                        } else ""
                        else -> stored.editableFor(field)
                    },
                    kind = field.kind.toUi(),
                    options = when (field.kind) {
                        FieldKind.ENUM, FieldKind.RADIO -> field.options.filter { it.archivedAt == null || it.id == selectedId }.map { option ->
                            QuickLogOptionUi(
                                id = option.id,
                                label = option.label,
                                supporting = option.payloadLabel,
                                selected = selectedId == option.id,
                                payloadKind = option.payloadKind.toUi(),
                                payloadUnit = option.payloadUnit,
                                numericInputMode = option.numericInputMode.toUi(),
                                numericInputStep = option.numericInputStep,
                            )
                        }
                        FieldKind.BOOLEAN -> listOf(
                            QuickLogOptionUi("true", "Yes", selected = selectedId == "true"),
                            QuickLogOptionUi("false", "No", selected = selectedId == "false"),
                        )
                        else -> emptyList()
                    },
                    placeholder = placeholder(field),
                    required = field.required,
                    suffix = field.unit,
                    numericInputMode = field.numericInputMode.toUi(),
                    numericInputStep = field.numericInputStep,
                )
            }
        } else emptyList()
        val ui = QuickLogUiState(
            trackerId = tracker.id,
            title = if (existing == null) "Log ${tracker.name}" else "Edit ${tracker.name}",
            kind = tracker.kind.toUi(),
            glyph = tracker.glyphUi(),
            accent = tracker.accentUi(),
            timestampLabel = recordedAt.fullLabel(),
            value = value,
            unit = first?.unit,
            numericInputMode = first?.numericInputMode?.toUi() ?: NumericInputModeUi.KEYBOARD,
            numericInputStep = first?.numericInputStep ?: 1.0,
            options = options,
            fields = fields,
            counterDelta = ((firstValue as? FieldValue.Integer)?.value ?: first?.counterQuickDelta ?: 1L).toString(),
            note = existing?.note.orEmpty(),
            editingEntryId = existing?.id,
        )
        val draft = QuickLogDraft(
            tracker = tracker,
            ui = ui,
            editingEntryId = existing?.id,
            recordedAt = recordedAt,
            fieldTimestamps = fieldTimestamps,
            archivedValues = tracker.fields.filter { it.archivedAt != null }.mapNotNull { field ->
                existing?.values?.get(field.id)?.let { field.id to it }
            }.toMap(),
            optionValues = buildOptionValues(first, existing, recentEntries, value, selectedOptionId),
        )
        return draft.copy(ui = validate(draft))
    }

    fun reduce(draft: QuickLogDraft, action: QuickLogAction): QuickLogDraft {
        val current = draft.ui
        val next = when (action) {
            QuickLogAction.Dismiss,
            QuickLogAction.Save,
            QuickLogAction.Delete,
            QuickLogAction.EditTimestamp,
            -> current
            QuickLogAction.CounterIncrement -> current.changeCounter { Math.incrementExact(it) }
            QuickLogAction.CounterDecrement -> current.changeCounter { Math.decrementExact(it) }
            QuickLogAction.CounterCorrection -> current.changeCounter { Math.negateExact(it) }
            is QuickLogAction.CounterDeltaChanged -> current.copy(
                counterDelta = action.value,
                errorMessage = null,
            )
            is QuickLogAction.ValueChanged -> current.copy(value = action.value, errorMessage = null)
            is QuickLogAction.ValueStepped -> current.copy(
                value = stepStandalone(draft, action.direction),
                errorMessage = null,
            )
            is QuickLogAction.OptionSelected -> current.copy(
                value = draft.optionValues[action.id].orEmpty(),
                options = current.options.map { it.copy(selected = it.id == action.id) },
                errorMessage = null,
            )
            is QuickLogAction.FieldChanged -> current.copy(
                fields = current.fields.map { if (it.id == action.id) it.copy(value = action.value, error = null) else it },
                errorMessage = null,
            )
            is QuickLogAction.FieldStepped -> current.copy(
                fields = current.fields.map { field ->
                    if (field.id == action.id) field.copy(value = stepField(draft, field, action.direction), error = null) else field
                },
                errorMessage = null,
            )
            is QuickLogAction.FieldOptionSelected -> current.copy(
                fields = current.fields.map { field ->
                    if (field.id == action.fieldId) {
                        field.copy(
                            value = draft.optionValues[action.optionId].orEmpty(),
                            options = field.options.map { it.copy(selected = it.id == action.optionId) },
                            error = null,
                        )
                    } else field
                },
                errorMessage = null,
            )
            is QuickLogAction.EditFieldTimestamp -> current.copy(
                fields = current.fields.map { field ->
                    if (field.id == action.fieldId) field.copy(value = RecordedAt.now(
                        draft.tracker.fields.firstOrNull { it.id == action.fieldId }?.timestampPrecision
                            ?: draft.tracker.timestampPrecision,
                    ).fullLabel(), error = null) else field
                },
            )
            is QuickLogAction.ClearField -> current.copy(
                fields = current.fields.map { field ->
                    if (field.id != action.fieldId || field.required) field else field.copy(
                        value = "", options = field.options.map { it.copy(selected = false) }, error = null,
                    )
                },
                errorMessage = null,
            )
            is QuickLogAction.NoteChanged -> current.copy(note = action.value)
        }
        val previousSelected = current.options.firstOrNull { it.selected }?.id
        val selected = next.options.firstOrNull { it.selected }?.id
        val optionValues = draft.optionValues.toMutableMap().apply {
            if (previousSelected != null) put(previousSelected, current.value)
            if (selected != null) put(selected, next.value)
            current.fields.zip(next.fields).forEach { (before, after) ->
                before.options.firstOrNull { it.selected }?.id?.let { put(it, before.value) }
                after.options.firstOrNull { it.selected }?.id?.let { put(it, after.value) }
            }
        }
        val timestamps = if (action is QuickLogAction.ClearField &&
            current.fields.any { it.id == action.fieldId && !it.required }
        ) draft.fieldTimestamps - action.fieldId else draft.fieldTimestamps
        val nextDraft = draft.copy(ui = next, optionValues = optionValues, fieldTimestamps = timestamps)
        return nextDraft.copy(ui = validate(nextDraft))
    }

    fun values(draft: QuickLogDraft): Map<String, FieldValue> {
        val tracker = draft.tracker
        val fields = tracker.fields.filter { it.archivedAt == null }.sortedBy { it.order }
        if (tracker.kind == dev.opentrack.app.domain.model.TrackerKind.TIMESTAMP) return emptyMap()
        if (tracker.kind == dev.opentrack.app.domain.model.TrackerKind.GROUP) {
            return draft.archivedValues + fields.mapNotNull { field ->
                val uiField = draft.ui.fields.firstOrNull { it.id == field.id }
                val raw = uiField?.value.orEmpty()
                val selected = uiField?.options?.firstOrNull { it.selected }?.id
                if (raw.isBlank() && selected == null && !field.required) null
                else if (field.kind == FieldKind.TIMESTAMP) {
                    field.id to FieldValue.Timestamp(
                        draft.fieldTimestamps[field.id] ?: error("Choose ${field.label.lowercase()}")
                    )
                } else field.id to parse(field.kind, raw, field, selected)
            }.toMap()
        }
        val field = fields.single()
        val selected = draft.ui.options.firstOrNull { it.selected }?.id
        val value = when (field.kind) {
            FieldKind.COUNTER -> FieldValue.Integer(requireNotNull(draft.ui.counterDelta.toLongOrNull()) { "Enter a whole number" })
            FieldKind.ENUM, FieldKind.RADIO, FieldKind.BOOLEAN -> parse(field.kind, draft.ui.value, field, selected)
            else -> parse(field.kind, draft.ui.value, field, selected)
        }
        return draft.archivedValues + (field.id to value)
    }

    fun withSaving(draft: QuickLogDraft, saving: Boolean) = draft.copy(ui = draft.ui.copy(saving = saving))

    private fun QuickLogUiState.changeCounter(change: (Long) -> Long): QuickLogUiState {
        val value = counterDelta.toLongOrNull() ?: return this
        return try {
            copy(counterDelta = change(value).toString(), errorMessage = null)
        } catch (_: ArithmeticException) {
            this
        }
    }

    fun withTimestamp(draft: QuickLogDraft, fieldId: String?, value: RecordedAt): QuickLogDraft {
        val updated = if (fieldId == null) draft.copy(
            recordedAt = value,
            ui = draft.ui.copy(timestampLabel = value.fullLabel()),
        ) else draft.copy(
            fieldTimestamps = draft.fieldTimestamps + (fieldId to value),
            ui = draft.ui.copy(fields = draft.ui.fields.map { field ->
                if (field.id == fieldId) field.copy(value = value.fullLabel(), error = null) else field
            }),
        )
        return updated.copy(ui = validate(updated))
    }

    fun withError(draft: QuickLogDraft, message: String) = draft.copy(
        ui = draft.ui.copy(saving = false, errorMessage = message),
    )

    private fun validate(draft: QuickLogDraft): QuickLogUiState {
        val valid = runCatching {
            val values = values(draft)
            dev.opentrack.app.domain.model.DomainValidator.validateEntry(
                draft.tracker,
                TrackerEntry(
                    id = draft.editingEntryId ?: "validation",
                    trackerId = draft.tracker.id,
                    recordedAt = draft.recordedAt ?: RecordedAt.now(draft.tracker.timestampPrecision),
                    values = values,
                    note = draft.ui.note.trim().ifBlank { null },
                ),
            )
        }.isSuccess
        return draft.ui.copy(canSave = valid && !draft.ui.saving)
    }

    private fun parse(
        kind: FieldKind,
        raw: String,
        field: dev.opentrack.app.domain.model.TrackerField,
        selected: String?,
    ): FieldValue = when (kind) {
        FieldKind.VALUE -> FieldValue.Decimal(
            parseDecimalInput(raw)?.takeIf { it.isFinite() } ?: error("Enter a finite number"),
        )
        FieldKind.COUNTER -> FieldValue.Integer(raw.trim().toLongOrNull() ?: error("Enter a whole number"))
        FieldKind.BOOLEAN -> when (selected ?: raw.trim().lowercase()) {
            "true", "yes", "1" -> FieldValue.BooleanValue(true)
            "false", "no", "0" -> FieldValue.BooleanValue(false)
            else -> error("Choose Yes or No")
        }
        FieldKind.DURATION -> FieldValue.DurationValue(requireNotNull(parseDurationInput(raw, field.unit)) { "Enter a valid duration" })
        FieldKind.TIMESTAMP -> FieldValue.Timestamp(
            RecordedAt.now(field.timestampPrecision ?: dev.opentrack.app.domain.model.TimestampPrecision.DATE_TIME),
        )
        FieldKind.ENUM, FieldKind.RADIO -> {
            val optionId = selected ?: field.options.firstOrNull {
                it.id == raw || it.label.equals(raw.trim(), ignoreCase = true)
            }?.id ?: error("Choose an option")
            val option = field.options.firstOrNull { it.id == optionId } ?: error("Choose an option")
            val payload = when (option.payloadKind) {
                EnumPayloadKind.NONE -> null
                EnumPayloadKind.DECIMAL -> FieldValue.Decimal(
                    parseDecimalInput(raw)?.takeIf { it.isFinite() } ?: error("Enter a finite number"),
                )
                EnumPayloadKind.INTEGER -> FieldValue.Integer(raw.trim().toLongOrNull() ?: error("Enter a whole number"))
                EnumPayloadKind.DURATION -> FieldValue.DurationValue(requireNotNull(parseDurationInput(raw, option.payloadUnit)) { "Enter a valid duration" })
                EnumPayloadKind.TEXT -> FieldValue.Text(raw.trim().ifBlank { error("Enter a value") })
            }
            FieldValue.Choice(optionId, payload)
        }
    }

    private fun placeholder(field: TrackerField) = when (field.kind) {
        FieldKind.VALUE -> "0.0"
        FieldKind.COUNTER -> "0"
        FieldKind.BOOLEAN -> "Yes or No"
        FieldKind.DURATION -> "${field.unit?.takeIf { it.isNotBlank() } ?: "Minutes"} or h:mm"
        FieldKind.TIMESTAMP -> "Now"
        FieldKind.ENUM, FieldKind.RADIO -> "Option"
    }

    private fun FieldKind.toUi() = when (this) {
        FieldKind.TIMESTAMP -> BuilderFieldKindUi.MOMENT
        FieldKind.VALUE -> BuilderFieldKindUi.NUMBER
        FieldKind.ENUM -> BuilderFieldKindUi.CHOICE
        FieldKind.RADIO -> BuilderFieldKindUi.RATING
        FieldKind.BOOLEAN -> BuilderFieldKindUi.BOOLEAN
        FieldKind.COUNTER -> BuilderFieldKindUi.COUNTER
        FieldKind.DURATION -> BuilderFieldKindUi.DURATION
    }

    private fun EnumPayloadKind.toUi() = when (this) {
        EnumPayloadKind.NONE -> BuilderPayloadKindUi.NONE
        EnumPayloadKind.DECIMAL -> BuilderPayloadKindUi.NUMBER
        EnumPayloadKind.INTEGER -> BuilderPayloadKindUi.INTEGER
        EnumPayloadKind.DURATION -> BuilderPayloadKindUi.DURATION
        EnumPayloadKind.TEXT -> BuilderPayloadKindUi.TEXT
    }

    private fun NumericInputMode.toUi() = when (this) {
        NumericInputMode.KEYBOARD -> NumericInputModeUi.KEYBOARD
        NumericInputMode.STEPPER -> NumericInputModeUi.STEPPER
    }

    private fun buildOptionValues(
        field: dev.opentrack.app.domain.model.TrackerField?,
        existing: TrackerEntry?,
        recentEntries: List<TrackerEntry>,
        initialValue: String,
        selectedOptionId: String?,
    ): Map<String, String> {
        if (field?.kind != FieldKind.ENUM) return emptyMap()
        val result = linkedMapOf<String, String>()
        recentEntries.asSequence().sortedByDescending { it.recordedSortKey() }.forEach { entry ->
            val choice = entry.values[field.id] as? FieldValue.Choice ?: return@forEach
            result.putIfAbsent(choice.optionId, choice.editableFor(field))
        }
        val existingChoice = existing?.values?.get(field.id) as? FieldValue.Choice
        if (existingChoice != null) result[existingChoice.optionId] = existingChoice.editableFor(field)
        if (selectedOptionId != null) result[selectedOptionId] = initialValue
        return result
    }

    private fun stepStandalone(draft: QuickLogDraft, direction: Int): String {
        val field = draft.tracker.fields.first { it.archivedAt == null }
        val selected = draft.ui.options.firstOrNull { it.selected }?.id
        val option = selected?.let { id -> field.options.firstOrNull { it.id == id } }
        return if (option != null) {
            stepped(draft.ui.value, direction, option.numericInputStep, option.payloadKind, option.payloadUnit)
        } else stepped(draft.ui.value, direction, field.numericInputStep, field.kind, field.unit)
    }

    private fun stepField(draft: QuickLogDraft, uiField: QuickLogFieldUi, direction: Int): String {
        val field = draft.tracker.fields.first { it.id == uiField.id }
        val selected = uiField.options.firstOrNull { it.selected }?.id
        val option = selected?.let { id -> field.options.firstOrNull { it.id == id } }
        return if (option != null) {
            stepped(uiField.value, direction, option.numericInputStep, option.payloadKind, option.payloadUnit)
        } else stepped(uiField.value, direction, field.numericInputStep, field.kind, field.unit)
    }

    private fun stepped(raw: String, direction: Int, step: Double, kind: FieldKind, unit: String?): String =
        stepped(raw, direction, step, when (kind) {
            FieldKind.COUNTER -> EnumPayloadKind.INTEGER
            FieldKind.DURATION -> EnumPayloadKind.DURATION
            else -> EnumPayloadKind.DECIMAL
        }, unit)

    private fun stepped(raw: String, direction: Int, step: Double, kind: EnumPayloadKind, unit: String?): String {
        val current = when {
            raw.isBlank() -> BigDecimal.ZERO
            kind == EnumPayloadKind.DURATION -> parseDurationInput(raw, unit)?.toInputAmount(unit) ?: return raw
            else -> raw.trim().replace(',', '.').toBigDecimalOrNull() ?: return raw
        }
        var result = current.add(BigDecimal.valueOf(step).multiply(BigDecimal.valueOf(direction.toLong())))
        if (kind == EnumPayloadKind.DURATION && result.signum() < 0) result = BigDecimal.ZERO
        if (kind == EnumPayloadKind.INTEGER) result = result.setScale(0, java.math.RoundingMode.HALF_UP)
        return result.stripTrailingZeros().toPlainString()
    }

    private fun TrackerEntry.recordedSortKey(): Long = when (val timestamp = recordedAt) {
        is RecordedAt.DateTime -> timestamp.instant.toEpochMilli()
        is RecordedAt.Day -> timestamp.localDate.toEpochDay() * 86_400_000L
    }

    private fun FieldValue.editableFor(field: TrackerField?): String = when (this) {
        is FieldValue.Choice -> payload?.editable(field?.options?.firstOrNull { it.id == optionId }?.payloadUnit).orEmpty()
        else -> editable(field?.unit)
    }

    private fun FieldValue.editable(unit: String?): String = when (this) {
        is FieldValue.Decimal -> value.toString()
        is FieldValue.Integer -> value.toString()
        is FieldValue.BooleanValue -> if (value) "Yes" else "No"
        is FieldValue.DurationValue -> value.toInputAmount(unit).toPlainString()
        is FieldValue.Text -> value
        is FieldValue.Choice -> optionId
        is FieldValue.Timestamp -> value.fullLabel()
    }
}
