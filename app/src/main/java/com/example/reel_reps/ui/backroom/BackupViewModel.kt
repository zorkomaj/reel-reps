package com.example.reel_reps.ui.backroom

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.BackupJobs
import com.example.reel_reps.data.BackupState
import com.example.reel_reps.data.WorkoutRepository
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One visit to the Backup page. The work itself is done by [jobs], which outlive it. */
class BackupViewModel(
    private val jobs: BackupJobs,
    workouts: WorkoutRepository,
    private val clock: () -> Long,
    val zone: ZoneId,
) : ViewModel() {
    val state: StateFlow<BackupState> = jobs.state

    /** The title of the workout in progress in the app, which a restore would replace. */
    val workoutInProgress: StateFlow<String?> =
        workouts.observeInProgress().map { it?.workout?.title }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun suggestedName() = backupFileName(Instant.ofEpochMilli(clock()).atZone(zone).toLocalDate())

    fun save(document: Uri) = jobs.save(document)

    fun read(document: Uri) = jobs.read(document)

    fun ask() = jobs.ask()

    fun keep() = jobs.keep()

    fun restore() = jobs.restore()

    override fun onCleared() = jobs.leave()

    companion object {
        fun factory(
            container: AppContainer,
            clock: () -> Long = System::currentTimeMillis,
            zone: ZoneId = ZoneId.systemDefault(),
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { BackupViewModel(container.backupJobs, container.workouts, clock, zone) }
        }
    }
}
