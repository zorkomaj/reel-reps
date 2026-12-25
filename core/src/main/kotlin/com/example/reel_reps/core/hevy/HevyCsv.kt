package com.example.reel_reps.core.hevy

import com.example.reel_reps.core.logging.SetType
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.time.format.SignStyle
import java.time.temporal.ChronoField
import java.util.Locale

data class HevySet(
    val type: SetType,
    val weightKg: Double?,
    val reps: Int?,
    val distanceKm: Double?,
    val durationSec: Int?,
    /** Hevy's name for a type this app does not have, such as "dropset". [type] is then normal. */
    val unknownType: String? = null,
    val hasRpe: Boolean = false,
)

data class HevyExercise(
    val title: String,
    val notes: String,
    val sets: List<HevySet>,
    val inSuperset: Boolean = false,
)

/** [startLocal] is the start as the file has it, whatever the time zone. */
data class HevyWorkout(
    val title: String,
    val startLocal: LocalDateTime,
    val startMs: Long,
    val endMs: Long,
    val description: String,
    val exercises: List<HevyExercise>,
)

/** The file cannot be read. The message names the line, or the column that is missing. */
class HevyCsvException(message: String) : Exception(message)

/** Reads Hevy's workouts export, which has one row per set. */
object HevyCsv {
    /** The workouts, oldest first. The file's dates are local times in [zone]. */
    fun parse(text: String, zone: ZoneId): List<HevyWorkout> =
        readSetRows(text, zone)
            .groupBy { it.title to it.startLocal }.values
            .map(::workout)
            .sortedBy { it.startMs }

    private class SetRow(
        val title: String,
        val startLocal: LocalDateTime,
        val startMs: Long,
        val endMs: Long,
        val description: String,
        val exerciseTitle: String,
        val exerciseNotes: String,
        val setIndex: Int?,
        val inSuperset: Boolean,
        val set: HevySet,
    )

    private fun readSetRows(text: String, zone: ZoneId): List<SetRow> {
        val table = readCsv(text)
        val title = table.column("title")
        val startTime = table.column("start_time")
        val endTime = table.column("end_time")
        val description = table.column("description")
        val exerciseTitle = table.column("exercise_title")
        val exerciseNotes = table.column("exercise_notes")
        val setIndex = table.column("set_index")
        val setType = table.column("set_type")
        val weight = table.column("weight_kg")
        val reps = table.column("reps")
        val distance = table.column("distance_km")
        val duration = table.column("duration_seconds")
        val superset = table.columnOrNull("superset_id")
        val rpe = table.columnOrNull("rpe")
        return table.rows.map { row ->
            SetRow(
                title = row[title],
                startLocal = row.localTime(startTime),
                startMs = row.epochMs(startTime, zone),
                endMs = row.epochMs(endTime, zone),
                description = row[description],
                exerciseTitle = row[exerciseTitle],
                exerciseNotes = row[exerciseNotes],
                setIndex = row.wholeNumber(setIndex),
                inSuperset = superset != null && row[superset].isNotEmpty(),
                set = HevySet(
                    type = if (row[setType].equals("warmup", ignoreCase = true)) SetType.WARMUP else SetType.NORMAL,
                    weightKg = row.decimal(weight),
                    reps = row.wholeNumber(reps),
                    distanceKm = row.decimal(distance),
                    durationSec = row.wholeNumber(duration),
                    unknownType = row[setType].takeUnless { it.isEmpty() || it.lowercase() in KNOWN_TYPES },
                    hasRpe = rpe != null && row[rpe].isNotEmpty(),
                ),
            )
        }
    }

    private fun workout(rows: List<SetRow>): HevyWorkout {
        val first = rows.first()
        return HevyWorkout(
            title = first.title,
            startLocal = first.startLocal,
            startMs = first.startMs,
            endMs = first.endMs,
            description = first.description,
            exercises = entries(rows).map(::exercise),
        )
    }

    /**
     * The rows of each exercise, in file order. Nothing in the file says that an exercise was done a
     * second time in the workout, except that its set index does not go up any more.
     */
    private fun entries(rows: List<SetRow>): List<List<SetRow>> {
        val entries = mutableListOf<MutableList<SetRow>>()
        val latest = mutableMapOf<String, MutableList<SetRow>>()
        for (row in rows) {
            val entry = latest[row.exerciseTitle]?.takeIf { row.continues(it) }
                ?: mutableListOf<SetRow>().also {
                    entries += it
                    latest[row.exerciseTitle] = it
                }
            entry += row
        }
        return entries
    }

    /** A set without an index belongs to the entry before it. */
    private fun SetRow.continues(entry: List<SetRow>): Boolean {
        val last = entry.mapNotNull { it.setIndex }.lastOrNull()
        return setIndex == null || last == null || setIndex > last
    }

    private fun exercise(rows: List<SetRow>) = HevyExercise(
        title = rows.first().exerciseTitle,
        notes = rows.firstOrNull { it.exerciseNotes.isNotEmpty() }?.exerciseNotes.orEmpty(),
        sets = rows.map { it.set },
        inSuperset = rows.any { it.inSuperset },
    )

    private val KNOWN_TYPES = setOf("normal", "warmup")
}

/** The rows are read when they are first asked for, so that a missing column is found before a bad row. */
internal class CsvTable(val header: List<String>, unread: Sequence<CsvRow>) {
    val rows: List<CsvRow> by lazy { unread.toList() }

    fun column(name: String): Int = columnOrNull(name) ?: throw HevyCsvException("missing column: $name")

    fun columnOrNull(name: String): Int? = header.indexOf(name).takeIf { it >= 0 }
}

/** One record, with the 1-based line of the file it starts on. */
internal class CsvRow(private val line: Int, val fields: List<String>) {
    operator fun get(column: Int): String = fields[column]

    fun epochMs(column: Int, zone: ZoneId): Long = localTime(column).atZone(zone).toInstant().toEpochMilli()

    fun localTime(column: Int): LocalDateTime = try {
        LocalDateTime.parse(this[column], DATE_FORMAT)
    } catch (_: DateTimeParseException) {
        fail("cannot read date \"${this[column]}\"")
    }

    /** Null when the cell is empty. */
    fun decimal(column: Int): Double? {
        val cell = this[column]
        return when {
            cell.isEmpty() -> null
            DECIMAL.matches(cell) -> cell.toDouble()
            else -> fail("cannot read number \"$cell\"")
        }
    }

    /** Null when the cell is empty. "12.0" is 12, but "12.5" is an error. */
    fun wholeNumber(column: Int): Int? {
        val cell = this[column]
        if (cell.isEmpty()) return null
        val number = WHOLE_NUMBER.matchEntire(cell)?.groupValues?.get(1)?.toIntOrNull()
        return number ?: fail("cannot read number \"$cell\"")
    }

    fun fail(problem: String): Nothing = throw HevyCsvException("line $line: $problem")

    private companion object {
        // Stricter than toDouble(), which also takes "NaN" and "5f".
        val DECIMAL = Regex("-?[0-9]+(?:\\.[0-9]+)?")
        val WHOLE_NUMBER = Regex("(-?[0-9]+)(?:\\.0+)?")

        // The names are spelled out because locale data differs between Java versions and Android.
        val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            .withIndex().associate { (index, name) -> index + 1L to name }

        // It is not known which of the two Hevy writes for September.
        val LONG_SEPTEMBER = mapOf(9L to "Sept")

        /** For example "9 Nov 2026, 07:05". */
        val DATE_FORMAT: DateTimeFormatter = DateTimeFormatterBuilder()
            .appendValue(ChronoField.DAY_OF_MONTH, 1, 2, SignStyle.NOT_NEGATIVE)
            .appendLiteral(' ')
            .optionalStart().appendText(ChronoField.MONTH_OF_YEAR, LONG_SEPTEMBER).optionalEnd()
            .optionalStart().appendText(ChronoField.MONTH_OF_YEAR, MONTHS).optionalEnd()
            .appendLiteral(' ')
            .appendValue(ChronoField.YEAR, 4)
            .appendLiteral(", ")
            .appendValue(ChronoField.HOUR_OF_DAY, 2)
            .appendLiteral(':')
            .appendValue(ChronoField.MINUTE_OF_HOUR, 2)
            .toFormatter(Locale.ENGLISH)
            .withResolverStyle(ResolverStyle.STRICT)
    }
}

/** Reads RFC 4180 text whose first record is the header. Every row has at least as many fields as the header. */
internal fun readCsv(text: String): CsvTable {
    val reader = CsvReader(text.removePrefix("\uFEFF"))
    val header = reader.nextRecord()?.fields.orEmpty()
    val rows = generateSequence { reader.nextRecord() }
        .onEach { if (it.fields.size < header.size) it.fail("expected ${header.size} fields but found ${it.fields.size}") }
    return CsvTable(header, rows)
}

private class CsvReader(private val text: String) {
    private var position = 0
    private var line = 1

    /** The next record that is not a blank line, or null at the end of the text. */
    fun nextRecord(): CsvRow? {
        while (atLineBreak()) takeLineBreak()
        if (atEnd()) return null
        val startLine = line
        val fields = mutableListOf(nextField(startLine))
        while (!atEnd() && text[position] == ',') {
            position++
            fields += nextField(startLine)
        }
        if (atLineBreak()) takeLineBreak()
        return CsvRow(startLine, fields)
    }

    private fun nextField(startLine: Int): String =
        if (!atEnd() && text[position] == '"') quotedField(startLine) else bareField()

    private fun bareField(): String {
        val start = position
        while (!atFieldEnd()) position++
        return text.substring(start, position)
    }

    private fun quotedField(startLine: Int): String {
        position++
        val value = StringBuilder()
        while (!atEnd()) {
            when {
                atLineBreak() -> value.append(takeLineBreak())
                text[position] != '"' -> value.append(text[position++])
                text.startsWith("\"\"", position) -> {
                    value.append('"')
                    position += 2
                }
                else -> {
                    position++
                    if (!atFieldEnd()) throw HevyCsvException("line $startLine: unexpected text after a quoted field")
                    return value.toString()
                }
            }
        }
        throw HevyCsvException("line $startLine: quoted field is never closed")
    }

    private fun atEnd() = position >= text.length

    private fun atLineBreak() = !atEnd() && (text[position] == '\n' || text[position] == '\r')

    private fun atFieldEnd() = atEnd() || atLineBreak() || text[position] == ','

    /** Moves past one line break: \n, \r\n or a lone \r. */
    private fun takeLineBreak(): String {
        val lineBreak = if (text.startsWith("\r\n", position)) "\r\n" else text[position].toString()
        position += lineBreak.length
        line++
        return lineBreak
    }
}
