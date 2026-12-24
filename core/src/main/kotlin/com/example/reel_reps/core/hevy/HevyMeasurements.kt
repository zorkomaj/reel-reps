package com.example.reel_reps.core.hevy

import java.time.ZoneId

/** One measured value. [metric] is the column's name in the export, for example "weight_kg". */
data class MeasurementRow(val atMs: Long, val metric: String, val value: Double)

/** Reads Hevy's measurements export: a date column, and one column per metric. */
object HevyMeasurements {
    /** One row per filled-in cell, in file order. The file's dates are local times in [zone]. */
    fun parse(text: String, zone: ZoneId): List<MeasurementRow> {
        val table = readCsv(text)
        val date = table.column("date")
        val metrics = table.header.withIndex().filter { it.index != date }
        return table.rows.flatMap { row ->
            val atMs = row.epochMs(date, zone)
            metrics.mapNotNull { (column, metric) ->
                row.decimal(column)?.let { MeasurementRow(atMs, metric, it) }
            }
        }
    }
}
