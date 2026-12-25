package com.example.reel_reps

import android.content.Context
import android.net.Uri
import com.example.reel_reps.data.BackupState
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** The Backup page with a file read and its question open. The file is a backup of the demo itself. */
internal object DemoFiles {
    suspend fun askToRestore(container: AppContainer, context: Context) {
        val file = File(context.cacheDir, "demo-backup.json")
        withContext(Dispatchers.IO) { file.outputStream().use { container.backupManager.export(it) } }
        container.backupJobs.read(Uri.fromFile(file))
        container.backupJobs.state.first { it is BackupState.Read || it is BackupState.Refused }
        container.backupJobs.ask()
    }
}
