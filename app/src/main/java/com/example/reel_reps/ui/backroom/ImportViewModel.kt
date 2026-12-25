package com.example.reel_reps.ui.backroom

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.HevyImportSession
import com.example.reel_reps.data.ImportState
import com.example.reel_reps.data.Resolution
import com.example.reel_reps.data.UnreadableFileException
import com.example.reel_reps.data.readPickedText
import kotlinx.coroutines.flow.StateFlow

/** The import page's hold on the [session]. It lasts as long as the page, also below the exercise picker. */
class ImportViewModel(
    private val session: HevyImportSession,
    private val read: suspend (Uri) -> String,
) : ViewModel() {
    val state: StateFlow<ImportState> = session.state

    /** The title that an exercise is being picked for. */
    private var askedFor: String? = null

    fun open(file: Uri) = session.open { read(file) }

    fun noPicker() = session.open { throw UnreadableFileException(NO_PICKER) }

    fun askFor(title: String) {
        askedFor = title
    }

    /** Does nothing if the system ended the app under the picker: the file is gone with it. */
    fun picked(exerciseId: String) {
        askedFor?.let { answer(it, Resolution.UseExisting(exerciseId)) }
        askedFor = null
    }

    fun answer(title: String, answer: Resolution?) = session.answer(title, answer)

    fun import() = session.import()

    override fun onCleared() = session.leave()

    companion object {
        fun factory(container: AppContainer, files: ContentResolver): ViewModelProvider.Factory = viewModelFactory {
            initializer { ImportViewModel(container.hevyImport, files::readPickedText) }
        }
    }
}
