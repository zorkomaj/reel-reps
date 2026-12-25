package com.example.reel_reps.ui.backroom

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Opens the system's file picker, which needs no permission. It shows every file: phones disagree
 * about the type of a CSV file, and one that is greyed out could not be picked at all. What was
 * picked is checked when it is read. Nothing happens if the owner comes back without a file.
 */
@Composable
fun rememberFilePicker(onPicked: (Uri) -> Unit, onNoPicker: () -> Unit): () -> Unit {
    // A second tap can come before the picker covers the button.
    var open by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(OpenDocument()) { uri: Uri? ->
        open = false
        if (uri != null) onPicked(uri)
    }
    return {
        if (!open) {
            open = true
            try {
                launcher.launch(arrayOf("*/*"))
            } catch (_: ActivityNotFoundException) {
                open = false
                onNoPicker()
            }
        }
    }
}
