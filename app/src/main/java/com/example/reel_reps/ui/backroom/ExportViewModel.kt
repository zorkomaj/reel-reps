package com.example.reel_reps.ui.backroom

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.strong.StrongLayout
import com.example.reel_reps.data.ExportJobs
import com.example.reel_reps.data.ExportState
import com.example.reel_reps.data.WorkoutRepository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * What the owner has chosen on the Export page. It is kept in [saved], because the system may end
 * the app while its picker is open.
 */
class ExportViewModel(
    private val jobs: ExportJobs,
    workouts: WorkoutRepository,
    private val clock: () -> Long,
    private val zone: ZoneId,
    private val saved: SavedStateHandle,
) : ViewModel() {
    val job: StateFlow<ExportState> = jobs.state

    /** Null until the database has answered. */
    val state: StateFlow<ExportUiState?> = combine(
        workouts.observeFinished(),
        saved.getStateFlow<Long?>(FROM, null),
        saved.getStateFlow(ONLY_HERE, true),
        saved.getStateFlow(OTHER_LAYOUT, false),
    ) { finished, from, onlyHere, otherLayout ->
        exportUiState(finished, from?.let(LocalDate::ofEpochDay), onlyHere, otherLayout, zone)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val today: LocalDate get() = Instant.ofEpochMilli(clock()).atZone(zone).toLocalDate()

    fun setFrom(day: LocalDate) {
        saved[FROM] = day.toEpochDay()
    }

    fun setOnlyLoggedHere(on: Boolean) {
        saved[ONLY_HERE] = on
    }

    fun setOtherLayout(on: Boolean) {
        saved[OTHER_LAYOUT] = on
    }

    fun export(document: Uri) = jobs.export(
        document,
        // Without a chosen date nothing is too early: the page shows the date of the first workout then.
        fromMs = saved.get<Long>(FROM)?.let { startOf(LocalDate.ofEpochDay(it), zone) },
        onlyLoggedHere = saved[ONLY_HERE] ?: true,
        layout = if (saved[OTHER_LAYOUT] ?: false) StrongLayout.COMMA else StrongLayout.SEMICOLON,
        zone = zone,
    )

    override fun onCleared() = jobs.leave()

    companion object {
        private const val FROM = "from"
        private const val ONLY_HERE = "only logged here"
        private const val OTHER_LAYOUT = "other layout"

        fun factory(
            container: AppContainer,
            clock: () -> Long = System::currentTimeMillis,
            zone: ZoneId = ZoneId.systemDefault(),
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ExportViewModel(container.exportJobs, container.workouts, clock, zone, createSavedStateHandle())
            }
        }
    }
}
