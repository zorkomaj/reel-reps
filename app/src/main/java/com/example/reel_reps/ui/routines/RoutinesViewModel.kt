package com.example.reel_reps.ui.routines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.RoutineRepository
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.RoutineWithExercises
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class RoutineCard(val id: Long, val name: String, val exercises: Int, val sets: Int)

/**
 * The list of routines. Changes go through [writes], the same queue that starts a workout, so that a
 * workout started right after a change has it.
 */
class RoutinesViewModel(private val routines: RoutineRepository, private val writes: WriteQueue) : ViewModel() {
    /** Null until the database has answered. */
    val cards: StateFlow<List<RoutineCard>?> = routines.observeAll()
        .map { all -> all.map { it.card() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** An empty [name] changes nothing. */
    fun rename(id: Long, name: String) {
        if (name.isNotBlank()) writes.add { routines.rename(id, name.trim()) }
    }

    fun duplicate(id: Long) = writes.add { routines.duplicate(id) }

    fun delete(id: Long) = writes.add { routines.delete(id) }

    /** One place up or down. The order is read in turn, so that quick taps add up. */
    fun move(id: Long, up: Boolean) = writes.add {
        val ids = routines.observeAll().first().map { it.routine.id }
        routines.reorder(ids.moved(ids.indexOf(id), up))
    }

    private fun RoutineWithExercises.card() =
        RoutineCard(routine.id, routine.name, exercises.size, exercises.sumOf { it.entry.targetSets })

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { RoutinesViewModel(container.routines, container.workoutWrites) }
        }
    }
}

/** The list with the item at [index] one place [up] or down. At the end of the list nothing moves. */
internal fun <T> List<T>.moved(index: Int, up: Boolean): List<T> {
    val to = if (up) index - 1 else index + 1
    if (index !in indices || to !in indices) return this
    return toMutableList().apply { add(to, removeAt(index)) }
}
