package com.example.reel_reps.ui.exercises

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.data.ExerciseRepository
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.ExerciseChoice
import com.example.reel_reps.data.db.ExerciseEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** What a search found: [used] before, the latest first, and all the [others] by name. */
data class FoundExercises(
    val query: String,
    val group: MuscleGroup?,
    val used: List<ExerciseChoice>,
    val others: List<ExerciseChoice>,
) {
    val nothing: Boolean get() = used.isEmpty() && others.isEmpty()
}

/**
 * The library to choose from. It is read once and again only when it changes; typing searches the
 * list in memory, off the main thread. Settings are written through [writes], in turn with the
 * changes to a workout in progress, which can set the same note.
 */
class ExercisePickerViewModel(
    private val exercises: ExerciseRepository,
    private val writes: WriteQueue,
) : ViewModel() {
    val query = TextFieldState()

    private val _group = MutableStateFlow<MuscleGroup?>(null)

    /** Null for all of them. */
    val group: StateFlow<MuscleGroup?> = _group.asStateFlow()

    private val library: StateFlow<List<ExerciseChoice>?> =
        exercises.observeByLastUse().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Null until the library has been read. */
    val found: StateFlow<FoundExercises?> =
        combine(library.filterNotNull(), snapshotFlow { query.text.toString().trim() }, group) { all, query, group ->
            val (used, others) = all
                .filter { (group == null || it.grp == group) && matchesSearch(it.name, query) }
                .partition { it.lastDoneAtMs != null }
            FoundExercises(query, group, used, others)
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun show(group: MuscleGroup?) {
        _group.value = group
    }

    /** Why a new exercise cannot have this name, or null if it can. */
    fun problemWith(name: String): String? = nameProblem(name, library.value.orEmpty().map { it.name })

    suspend fun create(name: String, group: MuscleGroup, kind: SetKind): String =
        writes.addAndAwait { exercises.createCustom(name.trim(), group, kind) }

    /** As it is after every write asked for before this. */
    suspend fun get(id: String): ExerciseEntity? = writes.addAndAwait { exercises.get(id) }

    fun saveSettings(id: String, restSec: Int, note: String) = writes.add {
        exercises.setRestSec(id, restSec)
        exercises.setSettingsNote(id, note.trim())
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { ExercisePickerViewModel(container.exercises, container.workoutWrites) }
        }
    }
}
