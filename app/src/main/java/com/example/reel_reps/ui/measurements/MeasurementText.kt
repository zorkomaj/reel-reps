package com.example.reel_reps.ui.measurements

import com.example.reel_reps.core.logging.NumberEntry
import com.example.reel_reps.ui.pixel.KeypadMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Kinds are stored under the column names of Hevy's export, so that both sources make one series. */
const val BODYWEIGHT = "weight_kg"

private val KNOWN = listOf(
    BODYWEIGHT, "fat_percent", "neck_cm", "shoulder_cm", "chest_cm", "waist_cm", "hips_cm",
    "left_bicep_cm", "right_bicep_cm", "left_thigh_cm", "right_thigh_cm", "left_calf_cm", "right_calf_cm",
)

/** What a column name ends with, and the unit that this means. */
private val UNITS = mapOf("_kg" to "kg", "_lbs" to "lb", "_cm" to "cm", "_in" to "in", "_percent" to "%")

private fun suffixOf(metric: String): String? = UNITS.keys.firstOrNull { metric.endsWith(it) }

/** `Left bicep` for `left_bicep_cm`. */
internal fun metricLabel(metric: String): String = when (val name = metric.removeSuffix(suffixOf(metric).orEmpty())) {
    "weight" -> "Bodyweight"
    "fat" -> "Body fat"
    else -> name.replace('_', ' ').trim().replaceFirstChar { it.uppercase() }.ifEmpty { "(no name)" }
}

/** What to call each of [kinds] where they stand side by side. */
internal fun metricLabels(kinds: Collection<String>): Map<String, String> {
    val used = kinds.groupingBy(::metricLabel).eachCount()
    return kinds.associateWith { kind ->
        val label = metricLabel(kind)
        if (used.getValue(label) == 1) label else listOfNotNull(label, UNITS[suffixOf(kind)]).joinToString(" ")
    }
}

/** `80.5 kg`. A column without a known unit has none. */
internal fun valueText(metric: String, value: Double): String =
    listOfNotNull(NumberEntry.formatKg(value), UNITS[suffixOf(metric)]).joinToString(" ")

internal fun keypadFor(metric: String): KeypadMode = when (suffixOf(metric)) {
    "_kg" -> KeypadMode.BodyKg
    "_cm" -> KeypadMode.Cm
    "_percent" -> KeypadMode.Percent
    "_lbs" -> KeypadMode.Lb
    "_in" -> KeypadMode.Inch
    else -> KeypadMode.NoUnit
}

/** [stored] kinds in the order they are shown in, each once. */
internal fun kindsOf(stored: Collection<String>): List<String> =
    stored.distinct().sortedWith(compareBy({ !isBodyweight(it) }, ::metricLabel, { it }))

/** Kinds with the same key read as the same thing. */
private fun sameKey(metric: String): String = metricLabel(metric).lowercase()

internal fun isBodyweight(metric: String): Boolean = sameKey(metric) == sameKey(BODYWEIGHT)

/**
 * What can be added by hand: the [stored] kinds, then the usual ones. The names of the usual ones are
 * a guess at Hevy's. Where a stored kind reads the same, only that one is offered: it is the same thing.
 * So there is always one that [isBodyweight].
 */
internal fun enterableMetrics(stored: Collection<String>): List<String> {
    val kinds = kindsOf(stored)
    val taken = kinds.map(::sameKey).toSet()
    return kinds + KNOWN.filter { sameKey(it) !in taken }
}

/**
 * A measurement of today was made [now], to the minute like Hevy's. For another day only the date
 * is asked: it counts for noon, and a second value for that day replaces the first.
 */
internal fun measuredAtMs(date: LocalDate, now: ZonedDateTime): Long {
    val at = if (date == now.toLocalDate()) now.truncatedTo(ChronoUnit.MINUTES) else date.atTime(LocalTime.NOON).atZone(now.zone)
    return at.toInstant().toEpochMilli()
}
