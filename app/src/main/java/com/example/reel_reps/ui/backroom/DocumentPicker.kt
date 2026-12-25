package com.example.reel_reps.ui.backroom

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** The system's own picker for one [contract]. */
class DocumentPicker<I>(
    /** Whether the phone has turned out to have no picker. */
    val isMissing: Boolean,
    /** Does nothing while the picker is already coming up. */
    val open: (I) -> Unit,
)

/** To be called on every composition of a page: Android hands a late answer to the page made anew. */
@Composable
fun <I> rememberDocumentPicker(contract: ActivityResultContract<I, Uri?>, onPicked: (Uri) -> Unit): DocumentPicker<I> {
    var isOpen by remember { mutableStateOf(false) }
    var isMissing by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(contract) { document ->
        isOpen = false
        if (document != null) onPicked(document)
    }
    return DocumentPicker(isMissing) { input ->
        if (!isOpen) {
            isOpen = true
            try {
                launcher.launch(input)
                isMissing = false
            } catch (_: ActivityNotFoundException) {
                isOpen = false
                isMissing = true
            }
        }
    }
}

internal const val NO_PICKER = "This phone has no app to pick files with."
