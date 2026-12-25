package com.example.reel_reps

import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.data.ImportState
import com.example.reel_reps.data.Resolution
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first

/** A made-up Hevy file and made-up measurements, for a demo's own container only. */
internal object DemoImport {
    private const val HEADER = "title,start_time,end_time,description,exercise_title,superset_id,exercise_notes," +
        "set_index,set_type,weight_kg,reps,distance_km,duration_seconds,rpe"

    /** Two exercises that nobody has, and one set with a value that the app does not keep. */
    private val FILE = (
        listOf(HEADER) +
            sets("Harbour day", 9, "Chest Press (Machine)", "Lat Pulldown (Cable)", "Net Haul (Dock)") +
            sets("Pier day", 11, "Seated Row (Machine)", "Anchor Carry", "Lateral Raise (Machine)") +
            sets("Harbour day", 13, "Chest Press (Machine)", "Lat Pulldown (Cable)", rpe = "8")
        ).joinToString("\n")

    private fun sets(title: String, day: Int, vararg exercises: String, rpe: String = "") = exercises.flatMapIndexed { at, name ->
        (0..2).map { index ->
            val lastRpe = if (at == exercises.lastIndex && index == 2) rpe else ""
            "$title,\"$day Nov 2026, 07:05\",\"$day Nov 2026, 08:00\",,$name,,,$index,normal,30,10,,,$lastRpe"
        }
    }

    suspend fun preview(container: AppContainer) {
        container.hevyImport.open { FILE }
        container.hevyImport.state.first { it is ImportState.Choosing }
    }

    suspend fun result(container: AppContainer) {
        startImport(container)
        container.hevyImport.state.first { it is ImportState.Done }
    }

    /** Stays at work for as long as the demo is open. */
    suspend fun working(container: AppContainer) {
        container.workoutWrites.add { awaitCancellation() }
        startImport(container)
    }

    suspend fun failed(container: AppContainer) {
        container.database.openHelper.writableDatabase
            .execSQL("CREATE TRIGGER broken BEFORE INSERT ON set_entry BEGIN SELECT RAISE(ABORT, 'demo'); END")
        startImport(container)
        container.hevyImport.state.first { it is ImportState.Choosing && it.problem != null }
    }

    private suspend fun startImport(container: AppContainer) {
        preview(container)
        container.hevyImport.answer("Net Haul (Dock)", Resolution.CreateCustom(MuscleGroup.BACK, SetKind.WEIGHT_REPS))
        container.hevyImport.answer("Anchor Carry", Resolution.CreateCustom(MuscleGroup.CORE, SetKind.WEIGHT_REPS))
        container.hevyImport.state.first { it is ImportState.Choosing && it.canImport }
        container.hevyImport.import()
    }

    suspend fun measurements(container: AppContainer) {
        val rows = listOf(
            Triple("weight_kg", 78.4, 1L), Triple("waist_cm", 83.0, 1L), Triple("weight_kg", 78.9, 8L),
            Triple("fat_percent", 17.5, 8L), Triple("weight_kg", 79.6, 15L),
        )
        for ((metric, value, daysAgo) in rows) {
            val at = LocalDate.now().minusDays(daysAgo).atTime(LocalTime.NOON).atZone(ZoneId.systemDefault())
            container.measurements.upsert(at.toInstant().toEpochMilli(), metric, value)
        }
    }
}
