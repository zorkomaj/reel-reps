package com.example.reel_reps.ui.backroom

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import java.util.UUID

/** Shared by the pickers of one page, of which only one is open at a time. */
class PickerTurn {
    /** The key of the picker that has not answered yet. */
    internal var openKey: String? = null
}

/** The system's own picker for one contract. */
class DocumentPicker<I>(
    /** Whether the phone has turned out to have no picker. */
    val isMissing: Boolean,
    /** Does nothing until every picker of the page has answered. */
    val open: (I) -> Unit,
)

private class LauncherHolder<I> {
    var launcher: ActivityResultLauncher<I>? = null
}

/**
 * Like `rememberLauncherForActivityResult`, but a picker that is open when the page goes is still
 * heard: it may have created a file by then. [onPicked] must therefore not need the page.
 */
@Composable
fun <I> rememberDocumentPicker(
    contract: ActivityResultContract<I, Uri?>,
    turn: PickerTurn,
    onPicked: (Uri) -> Unit,
): DocumentPicker<I> {
    val registry = checkNotNull(LocalActivityResultRegistryOwner.current).activityResultRegistry
    // Kept when Android makes the page anew behind the picker: the answer is delivered by this key.
    val key = rememberSaveable { UUID.randomUUID().toString() }
    val currentOnPicked by rememberUpdatedState(onPicked)
    val holder = remember { LauncherHolder<I>() }
    var isMissing by remember { mutableStateOf(false) }

    DisposableEffect(registry, key, contract) {
        var pageIsGone = false
        val launcher = registry.register(key, contract) { document ->
            turn.openKey = null
            if (pageIsGone) holder.launcher?.unregister()
            if (document != null) currentOnPicked(document)
        }
        holder.launcher = launcher
        onDispose {
            pageIsGone = true
            if (turn.openKey != key) launcher.unregister()
        }
    }
    return DocumentPicker(isMissing) { input ->
        if (turn.openKey == null) {
            turn.openKey = key
            try {
                holder.launcher?.launch(input)
                isMissing = false
            } catch (_: ActivityNotFoundException) {
                turn.openKey = null
                isMissing = true
            }
        }
    }
}

internal const val NO_PICKER = "This phone has no app to pick files with."
