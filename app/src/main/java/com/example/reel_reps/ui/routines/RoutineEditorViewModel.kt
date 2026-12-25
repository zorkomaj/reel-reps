package com.example.reel_reps.ui.routines

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.data.ExerciseRepository
import com.example.reel_reps.data.RoutineRepository
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.ExerciseEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal const val MIN_SETS = 1
internal const val MAX_SETS = 10
private const val DEFAULT_SETS = 3

/** What a routine with exercises is called until the owner names it. */
private const val NAMELESS = "My routine"

/** One exercise of the routine. [key] tells two entries of the same exercise apart. */
data class RoutineItem(val key: Long, val exerciseId: String, val name: String, val group: MuscleGroup, val sets: Int)

/**
 * One routine being edited. Every change is saved as it is made, through [writes]. A new routine is
 * in the database only while it has a name or an exercise.
 */
class RoutineEditorViewModel(
    routineId: Long?,
    private val routines: RoutineRepository,
    private val exercises: ExerciseRepository,
    private val writes: WriteQueue,
    savedState: SavedStateHandle,
) : ViewModel() {
    val isNew = routineId == null

    val name = TextFieldState()

    private val _items = MutableStateFlow<List<RoutineItem>?>(null)

    /** Null until the routine has been read. */
    val items: StateFlow<List<RoutineItem>?> = _items.asStateFlow()

    /** A new routine gets its id with its first change, and keeps it if the system ends the app. */
    private val id = MutableStateFlow(savedState.get<Long>(ID) ?: routineId)

    private data class Draft(val name: String, val items: List<Pair<String, Int>>)

    private var requested = Draft("", emptyList())
    private var nextKey = 0L

    /** Stands in while the name is empty, or it would be stored cut down to its first letter. */
    private var spareName = NAMELESS

    /** What the database has. After loading, only queued writes touch it. */
    private var storedItems = emptyList<Pair<String, Int>>()

    init {
        viewModelScope.launch {
            load()
            launch { id.collect { savedState[ID] = it } }
            snapshotFlow { name.text.toString() }.collect { save() }
        }
    }

    private suspend fun load() {
        val wanted = id.value
        // In turn, so that a rename just asked for in the list is already there.
        val found = wanted?.let {
            writes.addAndAwait { routines.observeAll().first().find { it.routine.id == wanted } }
        }
        if (found == null) {
            id.value = null
        } else {
            spareName = found.routine.name
            name.setTextAndPlaceCursorAtEnd(found.routine.name)
        }
        val items = found?.exercises.orEmpty().map { it.exercise.asItem(it.entry.targetSets) }
        storedItems = items.map { it.exerciseId to it.sets }
        requested = Draft(name.text.trim().toString(), storedItems)
        _items.value = items
    }

    /** At the end of the list. */
    fun add(exerciseId: String) {
        viewModelScope.launch {
            // Asked for in turn: the exercise may have been made a moment ago.
            val exercise = writes.addAndAwait { exercises.get(exerciseId) } ?: return@launch
            items.filterNotNull().first()
            change { it + exercise.asItem(DEFAULT_SETS) }
        }
    }

    fun remove(key: Long) = change { items -> items.filter { it.key != key } }

    fun move(key: Long, up: Boolean) = change { items -> items.moved(items.indexOfFirst { it.key == key }, up) }

    fun changeSets(key: Long, by: Int) = change { items ->
        items.map { if (it.key == key) it.copy(sets = (it.sets + by).coerceIn(MIN_SETS, MAX_SETS)) else it }
    }

    private fun change(edit: (List<RoutineItem>) -> List<RoutineItem>) {
        _items.value = edit(_items.value ?: return)
        save()
    }

    private fun save() {
        val items = _items.value ?: return
        val draft = Draft(name.text.trim().toString(), items.map { it.exerciseId to it.sets })
        if (draft == requested) return
        requested = draft
        writes.add { store(draft) }
    }

    private suspend fun store(draft: Draft) {
        val existing = id.value
        if (isNew && draft.name.isEmpty() && draft.items.isEmpty()) {
            existing?.let { routines.delete(it) }
            id.value = null
            storedItems = emptyList()
            return
        }
        val name = draft.name.ifEmpty { spareName }
        val stored = existing ?: routines.create(name).also { id.value = it }
        if (existing != null) routines.rename(stored, name)
        if (draft.items != storedItems) {
            routines.setExercises(stored, draft.items)
            storedItems = draft.items
        }
    }

    /** The last letter typed may not have been seen by the collector yet. */
    override fun onCleared() = save()

    private fun ExerciseEntity.asItem(sets: Int) = RoutineItem(nextKey++, id, name, grp, sets)

    companion object {
        private const val ID = "routine id"

        fun factory(container: AppContainer, routineId: Long?): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RoutineEditorViewModel(
                    routineId,
                    container.routines,
                    container.exercises,
                    container.workoutWrites,
                    createSavedStateHandle(),
                )
            }
        }
    }
}
