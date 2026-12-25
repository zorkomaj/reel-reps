package com.example.reel_reps.data

import androidx.room.withTransaction
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.RoutineEntity
import com.example.reel_reps.data.db.RoutineExerciseEntity
import com.example.reel_reps.data.db.RoutineWithExercises
import java.text.BreakIterator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoutineRepository(private val db: AppDatabase) {
    private val dao = db.routineDao()

    fun observeAll(): Flow<List<RoutineWithExercises>> = dao.observeAll().map { routines ->
        routines.map { routine -> routine.copy(exercises = routine.exercises.sortedBy { it.entry.position }) }
    }

    suspend fun create(name: String): Long = db.withTransaction {
        dao.insert(RoutineEntity(name = name, position = dao.nextPosition()))
    }

    suspend fun rename(id: Long, name: String) = dao.rename(id, name)

    /** The whole routine or nothing of it. Without an [id] it is a new one. Returns its id. */
    suspend fun save(id: Long?, name: String, items: List<Pair<String, Int>>): Long = db.withTransaction {
        if (id != null) rename(id, name)
        val routineId = id ?: create(name)
        setExercises(routineId, items)
        routineId
    }

    /** Workouts done with the routine stay, without a routine. */
    suspend fun delete(id: Long) = dao.delete(id)

    /** Puts a copy at the end of the list, under a name no other routine has. */
    suspend fun duplicate(id: Long): Long = db.withTransaction {
        val original = requireNotNull(dao.get(id)) { "No routine $id" }
        val copyId = create(copyName(original.name, taken = dao.names()))
        dao.insertExercises(dao.exercises(id).map { it.copy(id = 0, routineId = copyId) })
        copyId
    }

    /** Replaces the routine's exercises with [items], exercise id to target sets, in that order. */
    suspend fun setExercises(id: Long, items: List<Pair<String, Int>>) = db.withTransaction {
        dao.deleteExercises(id)
        dao.insertExercises(
            items.mapIndexed { index, (exerciseId, targetSets) ->
                RoutineExerciseEntity(
                    routineId = id,
                    exerciseId = exerciseId,
                    position = index,
                    targetSets = targetSets,
                )
            },
        )
    }

    suspend fun reorder(idsInOrder: List<Long>) = db.withTransaction {
        idsInOrder.forEachIndexed { index, id -> dao.setPosition(id, index) }
    }

    /** The target of each exercise is its number of NORMAL sets, and at least one. */
    suspend fun createFromWorkout(workoutId: Long, name: String): Long = db.withTransaction {
        val workout = requireNotNull(db.workoutDao().get(workoutId)) { "No workout $workoutId" }
        val items = workout.exercises.sortedBy { it.entry.position }.map { exercise ->
            exercise.entry.exerciseId to exercise.sets.count { it.type == SetType.NORMAL }.coerceAtLeast(1)
        }
        save(null, name, items)
    }

    companion object {
        /** What fits on the awning's sign. */
        const val MAX_NAME_LENGTH = 20
    }
}

private val COPY = Regex(""" \(copy( \d+)?\)$""")

/** `Push day (copy)`, or `Push day (copy 2)` if that is [taken], cut to the longest name allowed. */
internal fun copyName(name: String, taken: Collection<String>): String {
    val original = name.replace(COPY, "")
    return generateSequence(1) { it + 1 }
        .map { if (it == 1) " (copy)" else " (copy $it)" }
        .map { original.cutTo(RoutineRepository.MAX_NAME_LENGTH - it.length) + it }
        .first { it !in taken }
}

/** At most [max] long, and never ending inside what is read as one character. */
private fun String.cutTo(max: Int): String {
    if (length <= max) return this
    val characters = BreakIterator.getCharacterInstance().also { it.setText(this) }
    return take(if (characters.isBoundary(max)) max else characters.preceding(max)).trimEnd()
}
