package com.example.reel_reps

import androidx.room.withTransaction
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.first

private const val MINUTE_MS = 60_000L

/** Sample finished workouts, for a demo's own container only. */
internal object DemoRecords {
    const val LAT_PULLDOWN = "rr_lat_pulldown_cable"
    private const val HEAVY_LEG_PRESS = "rr_horizontal_leg_press_machine"
    private const val SHOULDER_PRESS = "machine_shoulder_military_press"

    /** One of the mockup's cards: the estimate after each workout, and the sets of the last one. */
    private class Card(val exerciseId: String, val estimates: List<Int>, val lastSets: List<SetPerf>)

    /**
     * The cards of UI spec 6.1. Its numbers do not always follow from each other. Where they do not,
     * the estimates are kept, because the chart is drawn from them, and the sets give way.
     */
    suspend fun sample(container: AppContainer) = container.database.withTransaction {
        val benchPress = container.custom("Bench Press (Dumbbell)", MuscleGroup.CHEST)
        val legPress = container.custom("Leg Press Horizontal (Machine)", MuscleGroup.LEGS)
        val legExtension = container.custom("Leg Extension (Machine)", MuscleGroup.LEGS)
        val push = Card(benchPress, listOf(40, 42, 45, 44, 49, 52, 55), listOf(kg(45.0, 8), kg(43.5, 10)))
        val pull = Card(LAT_PULLDOWN, listOf(52, 55, 58, 60, 63, 66, 70), listOf(kg(55.0, 9), kg(50.0, 13)))
        val press = Card(legPress, listOf(110, 118, 124, 131, 140, 146, 153), listOf(kg(120.0, 10), kg(110.0, 12)))
        val extension = Card(legExtension, listOf(48, 50, 54, 55, 59, 61, 64), listOf(kg(50.0, 10), kg(45.0, 13)))
        val shoulders = Card(SHOULDER_PRESS, listOf(30, 33, 34, 37, 39, 41, 42), listOf(kg(35.0, 8), kg(30.0, 12)))

        // The newest first, which is the order of the cards.
        val days = listOf(
            "Push day" to listOf(push),
            "Pull day" to listOf(pull),
            "Legs day" to listOf(press, extension),
            "Shoulder day" to listOf(shoulders),
        )
        val now = ZonedDateTime.now()
        val last = now.minusDays(1).with(LocalTime.of(18, 22))
        val first = last.withYear(if (now.monthValue > 5) now.year else now.year - 1).withMonth(5).withDayOfMonth(20)
        val rounds = push.estimates.size
        for (round in 0..rounds) {
            val pushDay = first.plusDays(ChronoUnit.DAYS.between(first, last) * round / rounds)
            days.withIndex().reversed().forEach { (daysBefore, day) ->
                val (title, cards) = day
                val endedAtMs = pushDay.minusDays(daysBefore.toLong()).toInstant().toEpochMilli()
                val exercises = cards.map { card ->
                    // Ten reps at three quarters of the estimate give exactly the estimate.
                    val sets = card.estimates.getOrNull(round)?.let { List(3) { _ -> kg(it * .75, 10) } } ?: card.lastSets
                    Exercise(card.exerciseId, sets.map { SetType.NORMAL to it })
                }
                container.log(title, endedAtMs, minutes = 44 + 7 * (round % 4) + 2 * daysBefore, exercises)
            }
        }
    }

    /** With one more workout on top, which has sets of every kind, a warm-up and notes, and an easier one before it. */
    suspend fun sampleAndMixedDay(container: AppContainer) {
        sample(container)
        val easier = listOf(
            Exercise("pushups", listOf(SetType.NORMAL to SetPerf(SetKind.BODYWEIGHT_REPS, reps = 18))),
            Exercise("rr_assisted_dip_machine", listOf(SetType.NORMAL to SetPerf(SetKind.ASSISTED, 30.0, 12))),
            Exercise("plank", listOf(SetType.NORMAL to SetPerf(SetKind.TIMED, durationSec = 90))),
            Exercise(HEAVY_LEG_PRESS, listOf(SetType.NORMAL to kg(160.0, 8))),
        )
        container.log("Full body", System.currentTimeMillis() - 40L * 24 * 60 * MINUTE_MS, minutes = 48, easier)
        val exercises = listOf(
            Exercise(
                "machine_bench_press",
                listOf(SetType.WARMUP to kg(25.0, 12), SetType.NORMAL to kg(45.0, 10), SetType.NORMAL to kg(47.5, 8)),
                note = "Seat one notch higher than last time",
            ),
            Exercise(
                "pullups",
                listOf(
                    SetType.NORMAL to SetPerf(SetKind.BODYWEIGHT_REPS, weightKg = 5.0, reps = 6),
                    SetType.NORMAL to SetPerf(SetKind.BODYWEIGHT_REPS, reps = 9),
                ),
            ),
            Exercise("pushups", listOf(SetType.NORMAL to SetPerf(SetKind.BODYWEIGHT_REPS, reps = 25))),
            Exercise("rr_assisted_dip_machine", List(2) { SetType.NORMAL to SetPerf(SetKind.ASSISTED, 25.0 - 5 * it, 8) }),
            Exercise("plank", List(2) { SetType.NORMAL to SetPerf(SetKind.TIMED, durationSec = 120 - 10 * it) }),
            Exercise(HEAVY_LEG_PRESS, listOf(SetType.NORMAL to kg(180.0, 8))),
        )
        val workoutId = container.log("Full body", System.currentTimeMillis() - 5 * MINUTE_MS, minutes = 65, exercises)
        container.workouts.setWorkoutNote(workoutId, "Quiet evening, every machine was free")
    }

    suspend fun newestWorkout(container: AppContainer): Long = container.workouts.observeFinished().first().first().id

    private class Exercise(val id: String, val sets: List<Pair<SetType, SetPerf>>, val note: String = "")

    private fun kg(weightKg: Double, reps: Int) = SetPerf(SetKind.WEIGHT_REPS, weightKg, reps)

    private suspend fun AppContainer.custom(name: String, group: MuscleGroup) =
        exercises.createCustom(name, group, SetKind.WEIGHT_REPS)

    /** Exercises further down the list are done a little earlier, so that the cards keep their order. */
    private suspend fun AppContainer.log(title: String, endedAtMs: Long, minutes: Int, exercises: List<Exercise>): Long =
        database.withTransaction {
            val workoutId = workouts.start(routineId = null, title, endedAtMs - minutes * MINUTE_MS)
            exercises.forEachIndexed { index, exercise ->
                val entryId = workouts.addExercise(workoutId, exercise.id, endedAtMs)
                val prefilled = workouts.get(workoutId)!!.exercises.single { it.entry.id == entryId }.sets
                for (set in prefilled) workouts.removeSet(set.id)
                for ((type, perf) in exercise.sets) {
                    val setId = workouts.addSet(entryId, type, endedAtMs)
                    workouts.updateSet(setId, perf.weightKg, perf.reps, perf.durationSec)
                    workouts.setDone(setId, endedAtMs - index * MINUTE_MS)
                }
                workouts.setNote(entryId, exercise.note)
            }
            workouts.finish(workoutId, endedAtMs)
            workoutId
        }
}
