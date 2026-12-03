package dev.opentrack.app.data.backup

import com.google.common.truth.Truth.assertThat
import dev.opentrack.app.domain.model.BackupSnapshot
import dev.opentrack.app.domain.model.Aggregation
import dev.opentrack.app.domain.model.AnalyticsMetric
import dev.opentrack.app.domain.model.CalendarRange
import dev.opentrack.app.domain.model.CalendarSpan
import dev.opentrack.app.domain.model.CalendarWeekStart
import dev.opentrack.app.domain.model.ChartStyle
import dev.opentrack.app.domain.model.Dashboard
import dev.opentrack.app.domain.model.DashboardSeries
import dev.opentrack.app.domain.model.DashboardWidget
import dev.opentrack.app.domain.model.DashboardWidgetKind
import dev.opentrack.app.domain.model.FieldValue
import dev.opentrack.app.domain.model.RecordedAt
import dev.opentrack.app.domain.model.TrackerEntry
import dev.opentrack.app.domain.model.TimestampCalendarConfig
import dev.opentrack.app.domain.model.NumericInputMode
import dev.opentrack.app.domain.template.StarterTemplates
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertThrows
import org.junit.Test

class LogicalBackupCodecTest {
    @Test fun `export enforces restore's ZIP member limit before writing`() {
        val template = StarterTemplates.instantiate(StarterTemplates.MOMENT)
        val trackers = List(9_999) { template.copy(id = "tracker-$it") }
        val output = ByteArrayOutputStream()

        val error = assertThrows(IllegalArgumentException::class.java) {
            LogicalBackupCodec.write(BackupSnapshot(trackers, emptyList(), emptyList()), output)
        }

        assertThat(error).hasMessageThat().contains("too many ZIP entries")
        assertThat(output.size()).isEqualTo(0)
    }

    @Test fun `CSV bytes count towards the restore limit during export`() {
        val rating = StarterTemplates.instantiate(StarterTemplates.ENERGY)
        val field = rating.fields.single()
        val option = field.options.first().copy(label = "a".repeat(256 * 1024))
        val tracker = rating.copy(fields = listOf(field.copy(options = listOf(option) + field.options.drop(1))))
        val entries = List(256) {
            TrackerEntry(
                id = "entry-$it", trackerId = tracker.id,
                recordedAt = RecordedAt.Day(LocalDate.of(2026, 8, 19)),
                values = mapOf(field.id to FieldValue.Choice(option.id)),
            )
        }

        val error = assertThrows(IllegalArgumentException::class.java) {
            LogicalBackupCodec.write(BackupSnapshot(listOf(tracker), entries, emptyList()), ByteArrayOutputStream())
        }
        assertThat(error).hasMessageThat().contains("archive is too large")
    }

    @Test fun `colliding names and arbitrary tracker IDs yield distinct restorable CSV files`() {
        val moment = StarterTemplates.instantiate(StarterTemplates.MOMENT)
        val trackers = listOf(moment.copy(id = "../id/same1"), moment.copy(id = "../id/same2"))
        val output = ByteArrayOutputStream()
        LogicalBackupCodec.write(BackupSnapshot(trackers, emptyList(), emptyList()), output)

        val result = LogicalBackupCodec.read(output.toByteArray().inputStream())
        assertThat(result.snapshot.trackers.map { it.id }).containsExactlyElementsIn(trackers.map { it.id })
        val csvNames = ZipInputStream(output.toByteArray().inputStream()).use { zip ->
            generateSequence { zip.nextEntry }.map { it.name }.filter { it.startsWith("csv/") }.toSet()
        }
        assertThat(csvNames).hasSize(2)
    }

    @Test fun `logical backup round trips and validates`() {
        val instant = Instant.parse("2026-08-19T10:15:30Z")
        val definition = StarterTemplates.instantiate(
            StarterTemplates.WEIGHT,
            clock = Clock.fixed(instant, ZoneOffset.UTC),
        ).copy(
            fields = StarterTemplates.instantiate(StarterTemplates.WEIGHT).fields.map {
                it.copy(numericInputMode = NumericInputMode.STEPPER, numericInputStep = 0.25)
            },
            timestampCalendar = TimestampCalendarConfig(
                showDayNumber = false,
                showCount = true,
                weekStart = CalendarWeekStart.SUNDAY,
                span = CalendarSpan.ONE_WEEK,
                range = CalendarRange.TWELVE_WEEKS,
                showEmptyDays = false,
            ),
        )
        val field = definition.fields.single()
        val entry = TrackerEntry(
            id = "entry-id",
            trackerId = definition.id,
            recordedAt = RecordedAt.DateTime(instant, ZoneOffset.UTC),
            values = mapOf(field.id to FieldValue.Decimal(78.4)),
            note = "Morning",
            createdAt = instant,
            updatedAt = instant,
        )
        val dashboard = Dashboard(
            widgets = listOf(
                DashboardWidget(
                    kind = DashboardWidgetKind.CHART,
                    chartStyle = ChartStyle.SCATTER,
                    series = listOf(
                        DashboardSeries(
                            trackerId = definition.id,
                            fieldId = field.id,
                            metric = AnalyticsMetric.NUMERIC_VALUE,
                            aggregation = Aggregation.LAST,
                        ),
                    ),
                ),
            ),
        )
        val original = BackupSnapshot(listOf(definition), listOf(entry), listOf(dashboard), instant)
        val bytes = ByteArrayOutputStream().also { LogicalBackupCodec.write(original, it) }.toByteArray()

        val decoded = LogicalBackupCodec.read(ByteArrayInputStream(bytes))

        assertThat(decoded.trackerCount).isEqualTo(1)
        assertThat(decoded.entryCount).isEqualTo(1)
        assertThat(decoded.formatVersion).isEqualTo(3)
        assertThat(decoded.snapshot).isEqualTo(original)

        val names = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val zipEntry = zip.nextEntry ?: break
                names += zipEntry.name
            }
        }
        assertThat(names).contains("manifest.json")
        assertThat(names).contains("snapshot.bin")
        assertThat(names).contains("csv/Weight-${definition.id.take(8)}.csv")
    }

    @Test fun `tampered logical snapshot is rejected by checksum validation`() {
        val instant = Instant.parse("2026-08-19T10:15:30Z")
        val definition = StarterTemplates.instantiate(
            StarterTemplates.MOMENT,
            clock = Clock.fixed(instant, ZoneOffset.UTC),
        )
        val original = BackupSnapshot(listOf(definition), emptyList(), emptyList(), instant)
        val valid = ByteArrayOutputStream().also { LogicalBackupCodec.write(original, it) }.toByteArray()
        val tampered = rewriteSnapshot(valid) { bytes -> bytes.copyOf().also { it[it.lastIndex] = (it.last() + 1).toByte() } }

        val error = assertThrows(BackupValidationException::class.java) {
            LogicalBackupCodec.read(ByteArrayInputStream(tampered))
        }
        assertThat(error).hasMessageThat().contains("checksum")
    }

    @Test fun `hostile zip traversal path is rejected before import`() {
        val hostile = zipOf("../outside.csv", "bad".toByteArray())

        val error = assertThrows(BackupValidationException::class.java) {
            LogicalBackupCodec.read(ByteArrayInputStream(hostile))
        }

        assertThat(error).hasMessageThat().contains("Unsafe ZIP entry path")
    }

    @Test fun `malformed truncated archive is rejected`() {
        val truncated = zipOf("manifest.json", "{\"format\":\"opentrack-logical-backup\"}".toByteArray())

        assertThrows(BackupValidationException::class.java) {
            LogicalBackupCodec.read(ByteArrayInputStream(truncated))
        }
    }

    @Test fun `oversized logical text is rejected at write boundary`() {
        val instant = Instant.parse("2026-08-19T10:15:30Z")
        val definition = StarterTemplates.instantiate(StarterTemplates.MOMENT).copy(
            description = "x".repeat(4 * 1024 * 1024 + 1),
            createdAt = instant,
            updatedAt = instant,
        )

        val error = assertThrows(IllegalArgumentException::class.java) {
            LogicalBackupCodec.write(BackupSnapshot(listOf(definition), emptyList(), emptyList(), instant), ByteArrayOutputStream())
        }
        assertThat(error).hasMessageThat().contains("too large")
    }

    private fun rewriteSnapshot(input: ByteArray, transform: (ByteArray) -> ByteArray): ByteArray {
        val entries = mutableListOf<Pair<String, ByteArray>>()
        ZipInputStream(ByteArrayInputStream(input)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val bytes = zip.readBytes()
                entries += entry.name to if (entry.name == "snapshot.bin") transform(bytes) else bytes
            }
        }
        return ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                entries.forEach { (name, bytes) ->
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(bytes)
                    zip.closeEntry()
                }
            }
        }.toByteArray()
    }

    private fun zipOf(name: String, bytes: ByteArray): ByteArray = ByteArrayOutputStream().also { output ->
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(bytes)
            zip.closeEntry()
        }
    }.toByteArray()
}
