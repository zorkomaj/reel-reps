package com.example.reel_reps.ui.records

import com.example.reel_reps.core.logging.NumberEntry
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** Not taken from the system, which writes some of them differently from one version to the next. */
private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

private val ZonedDateTime.monthName get() = MONTHS[monthValue - 1]

private fun Long.at(zone: ZoneId) = Instant.ofEpochMilli(this).atZone(zone)

/** `24 Dec 2026`, the same in every language. */
fun dateText(atMs: Long, zone: ZoneId): String = atMs.at(zone).run { "$dayOfMonth $monthName $year" }

/** `May`, or `May 2025` when it would be taken for the last one. */
fun monthText(atMs: Long, nowMs: Long, zone: ZoneId): String {
    val then = atMs.at(zone)
    val isLastOne = then.plusMonths(11).isAfter(nowMs.at(zone))
    return if (isLastOne) then.monthName else "${then.monthName} ${then.year}"
}

/** `24 kg × 8`, `+5 kg × 10`, `12 reps` or `40 s`. */
fun setText(p: SetPerf): String {
    val reps = p.reps ?: 0
    val weight = p.weightKg ?: 0.0
    return when (p.kind) {
        SetKind.WEIGHT_REPS, SetKind.ASSISTED -> "${NumberEntry.formatKg(weight)} kg × $reps"
        SetKind.BODYWEIGHT_REPS -> if (weight == 0.0) repsText(reps) else "+${NumberEntry.formatKg(weight)} kg × $reps"
        SetKind.TIMED -> "${p.durationSec ?: 0} s"
    }
}

fun repsText(reps: Int): String = if (reps == 1) "1 rep" else "$reps reps"

/** The weight that a number of reps belongs to: `45 kg`, `+5 kg` or `Bodyweight`. */
fun weightText(kind: SetKind, kg: Double): String = when {
    kind != SetKind.BODYWEIGHT_REPS -> "${NumberEntry.formatKg(kg)} kg"
    kg == 0.0 -> "Bodyweight"
    else -> "+${NumberEntry.formatKg(kg)} kg"
}

/** The number an exercise is known by, and its unit. An estimate is not given to the gram. */
data class Figure(val number: String, val unit: String) {
    override fun toString() = "$number $unit"
}

fun figureOf(kind: SetKind, value: Double): Figure = when (kind) {
    SetKind.WEIGHT_REPS -> Figure(BigDecimal.valueOf(value).setScale(0, RoundingMode.HALF_UP).toPlainString(), "kg")
    SetKind.BODYWEIGHT_REPS -> Figure("${value.toInt()}", if (value == 1.0) "rep" else "reps")
    SetKind.TIMED -> Figure("${value.toInt()}", "s")
    SetKind.ASSISTED -> Figure(NumberEntry.formatKg(value), "kg")
}

fun figureLabel(kind: SetKind): String = when (kind) {
    SetKind.WEIGHT_REPS -> "Est. 1 rep max"
    SetKind.BODYWEIGHT_REPS -> "Most reps"
    SetKind.TIMED -> "Longest hold"
    SetKind.ASSISTED -> "Least assistance"
}
