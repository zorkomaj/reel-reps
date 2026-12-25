package com.example.reel_reps.data

import androidx.room.withTransaction
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.RoutineEntity
import com.example.reel_reps.data.db.RoutineExerciseEntity
import com.example.reel_reps.data.db.RoutineWithExercises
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

    /** Workouts done with the routine stay, without a routine. */
    suspend fun delete(id: Long) = dao.delete(id)

    /** Puts a copy at the end of the list. Its name is cut where the addition would make it too long. */
    suspend fun duplicate(id: Long): Long = db.withTransaction {
        val original = requireNotNull(dao.get(id)) { "No routine $id" }
        val copyId = create(original.name.take(MAX_NAME_LENGTH - COPY.length).trimEnd() + COPY)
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
        val routineId = create(name)
        setExercises(routineId, items)
        routineId
    }

    companion object {
        /** What fits on the awning's sign. */
        const val MAX_NAME_LENGTH = 20

        private const val COPY = " (copy)"
    }
}
