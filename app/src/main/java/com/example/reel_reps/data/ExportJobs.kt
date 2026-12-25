package com.example.reel_reps.data

import android.net.Uri
import com.example.reel_reps.core.strong.StrongLayout
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the Export page is doing, or how the last export ended. */
sealed interface ExportState {
    data object Idle : ExportState
    data object Writing : ExportState
    data class Written(val name: String?, val workouts: Int) : ExportState

    /** Written, but it could not be read back. No success: the owner has to look at the file. */
    data object Unchecked : ExportState
    data class NotWritten(val fileLeft: Boolean, val olderLost: Boolean) : ExportState
}

/** Writes one export at a time, in [scope]: like [BackupJobs], whatever becomes of the page. */
class ExportJobs(
    private val exporter: WorkoutExporter,
    private val documents: Documents,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<ExportState>(ExportState.Idle)
    val state: StateFlow<ExportState> = _state.asStateFlow()

    /** Into a [document] that the picker has just created. While another export is under way, it is removed again. */
    fun export(document: Uri, fromMs: Long?, onlyLoggedHere: Boolean, layout: StrongLayout, zone: ZoneId) {
        val before = _state.value
        if (before == ExportState.Writing || !_state.compareAndSet(before, ExportState.Writing)) {
            scope.launch(Dispatchers.IO) { documents.discard(document) }
            return
        }
        scope.launch(Dispatchers.IO) {
            val stored = documents.store(document) { exporter.export(it, fromMs, onlyLoggedHere, layout, zone) }
            _state.value = when (stored) {
                is Stored.Done -> ExportState.Written(stored.name, stored.value)
                Stored.Unchecked -> ExportState.Unchecked
                is Stored.Failed -> ExportState.NotWritten(stored.fileLeft, stored.olderLost)
            }
        }
    }

    /** The page is gone: how the last export ended has been seen. */
    fun leave() = _state.update { if (it == ExportState.Writing) it else ExportState.Idle }
}
