package com.example.reel_reps.ui.measurements

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.hevy.HevyCsvException
import com.example.reel_reps.data.MeasurementRepository
import com.example.reel_reps.data.MeasurementsImportResult
import com.example.reel_reps.data.TOO_LARGE
import com.example.reel_reps.data.UnreadableFileException
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.MeasurementEntity
import com.example.reel_reps.data.readPickedText
import com.example.reel_reps.data.refusal
import com.example.reel_reps.ui.backroom.NO_PICKER
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface MeasurementsImport {
    data object None : MeasurementsImport
    data object Running : MeasurementsImport
    data class Done(val result: MeasurementsImportResult) : MeasurementsImport
    data class Refused(val problem: String) : MeasurementsImport
}

/**
 * All measurements, newest first. Changes are written through [writes], in turn with an import,
 * which runs in [appScope] and so is finished also when the page is left.
 */
class MeasurementsViewModel(
    private val measurements: MeasurementRepository,
    private val writes: WriteQueue,
    private val appScope: CoroutineScope,
    private val importFile: suspend (String, ZoneId) -> MeasurementsImportResult,
    private val read: suspend (Uri) -> String,
    private val clock: () -> ZonedDateTime = ZonedDateTime::now,
) : ViewModel() {
    /** Null until they have been read. */
    val all: StateFlow<List<MeasurementEntity>?> =
        measurements.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _import = MutableStateFlow<MeasurementsImport>(MeasurementsImport.None)
    val import: StateFlow<MeasurementsImport> = _import.asStateFlow()

    val zone: ZoneId get() = clock().zone

    val today: LocalDate get() = clock().toLocalDate()

    fun add(metric: String, value: Double, date: LocalDate) {
        val atMs = measuredAtMs(date, clock())
        writes.add { measurements.upsert(atMs, metric, value) }
    }

    fun delete(id: Long) = writes.add { measurements.delete(id) }

    fun noPicker() {
        _import.value = MeasurementsImport.Refused(NO_PICKER)
    }

    fun import(file: Uri) {
        if (_import.value == MeasurementsImport.Running) return
        _import.value = MeasurementsImport.Running
        appScope.launch {
            _import.value = try {
                MeasurementsImport.Done(importFile(read(file), zone))
            } catch (e: CancellationException) {
                throw e
            } catch (e: UnreadableFileException) {
                MeasurementsImport.Refused(e.message)
            } catch (e: HevyCsvException) {
                MeasurementsImport.Refused(refusal(e, "measurements"))
            } catch (e: Exception) {
                // True: all values are written in one transaction.
                Log.e("ReelReps", "Could not import measurements", e)
                MeasurementsImport.Refused("Could not import. Nothing was changed.")
            } catch (_: OutOfMemoryError) {
                MeasurementsImport.Refused(TOO_LARGE)
            }
        }
    }

    companion object {
        fun factory(container: AppContainer, files: ContentResolver): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MeasurementsViewModel(
                    container.measurements,
                    container.workoutWrites,
                    container.applicationScope,
                    { text, zone -> container.hevyImporter.importMeasurements(text, zone) },
                    files::readPickedText,
                )
            }
        }
    }
}
