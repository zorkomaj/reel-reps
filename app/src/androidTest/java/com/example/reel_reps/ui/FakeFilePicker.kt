package com.example.reel_reps.ui

import android.net.Uri
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat
import com.example.reel_reps.data.targetContext
import java.io.File

/** Stands in for the system's file picker, and answers at once with [picked]. Null is a cancel. */
class FakeFilePicker : ActivityResultRegistryOwner {
    var picked: Uri? = null
    var opened = 0
        private set

    override val activityResultRegistry = object : ActivityResultRegistry() {
        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?,
        ) {
            opened++
            dispatchResult(requestCode, picked)
        }
    }

    private val file = File(targetContext().cacheDir, "picked.csv")

    fun pick(text: String) {
        file.writeText(text)
        picked = Uri.fromFile(file)
    }

    fun pickAFileThatIsGone() {
        delete()
        picked = Uri.fromFile(file)
    }

    fun delete() {
        file.delete()
    }
}
