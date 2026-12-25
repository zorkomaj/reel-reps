package com.example.reel_reps.data

import android.net.Uri
import android.util.Log
import com.example.reel_reps.core.backup.BackupFormatException
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the Backup page is doing, or how the last thing it did ended. */
sealed interface BackupState {
    data object Idle : BackupState

    data object Saving : BackupState
    data class Saved(val name: String?, val summary: BackupSummary) : BackupState

    /** Written, but it could not be read back. No success: the owner has to look at the file. */
    data object Unchecked : BackupState
    data class NotSaved(val fileLeft: Boolean, val olderLost: Boolean) : BackupState

    data object Reading : BackupState

    /**
     * A usable file, with the [sha256] of the content that [summary] describes. With [asking], the
     * owner is being asked whether it may replace everything.
     */
    data class Read(
        val document: Uri,
        val summary: BackupSummary,
        val sha256: String,
        val asking: Boolean = false,
    ) : BackupState

    /** The file cannot be used, and nothing has changed. */
    data class Refused(val reason: String) : BackupState

    data object Restoring : BackupState
    data class Restored(val result: RestoreResult) : BackupState
}

internal val BackupState.isBusy: Boolean
    get() = this == BackupState.Saving || this == BackupState.Reading || this == BackupState.Restoring

/**
 * Saves and restores backups, one thing at a time: a request while another is under way does nothing.
 * The work belongs to [scope], not to a page, so leaving the page neither stops nor repeats it.
 *
 * [prepare] runs before a file is judged, because a file may name exercises of the bundled library.
 * [onRestored] runs after every successful restore, before the app takes input again.
 */
class BackupJobs(
    private val backups: BackupManager,
    private val documents: Documents,
    private val scope: CoroutineScope,
    private val prepare: suspend () -> Unit,
    private val onRestored: suspend () -> Unit,
) {
    private val _state = MutableStateFlow<BackupState>(BackupState.Idle)
    val state: StateFlow<BackupState> = _state.asStateFlow()

    /** Into a [document] that the picker has just created. While anything else is under way, it is removed again. */
    fun save(document: Uri) {
        val started = start(BackupState.Saving) {
            val stored = documents.store(document) { out ->
                val content = ByteArrayOutputStream().also { backups.export(it) }.toByteArray()
                checkSize(content)
                out.write(content)
                // Proof that it can be restored. [store] sees to it that the file holds just this.
                backups.inspect(content.inputStream())
            }
            when (stored) {
                is Stored.Done -> BackupState.Saved(stored.name, stored.value)
                Stored.Unchecked -> BackupState.Unchecked
                is Stored.Failed -> BackupState.NotSaved(stored.fileLeft, stored.olderLost)
            }
        }
        if (!started) scope.launch(Dispatchers.IO) { documents.discard(document) }
    }

    fun read(document: Uri) {
        start(BackupState.Reading) {
            attempt("Could not prepare the library") { prepare() }
            refusingBadFiles {
                val content = contentOf(document)
                BackupState.Read(document, backups.inspect(content.inputStream()), sha256(content))
            }
        }
    }

    /** Asks whether the file that was read may replace everything. */
    fun ask() = _state.update { if (it is BackupState.Read) it.copy(asking = true) else it }

    /** The answer is no. The file can still be restored. */
    fun keep() = _state.update { if (it is BackupState.Read) it.copy(asking = false) else it }

    /** The answer is yes. Does nothing if the question was not asked. */
    fun restore() {
        val read = _state.value as? BackupState.Read ?: return
        if (!read.asking || !_state.compareAndSet(read, BackupState.Restoring)) return
        launch {
            val ended = refusingBadFiles {
                val content = contentOf(read.document)
                if (sha256(content) != read.sha256) {
                    throw BackupFormatException("This file has changed since you picked it. Pick it again.")
                }
                BackupState.Restored(backups.restore(content.inputStream()))
            }
            // Outside, because nothing that goes wrong here undoes the restore.
            if (ended is BackupState.Restored) attempt("Could not tidy up after a restore") { onRestored() }
            ended
        }
    }

    /** The page is gone: how the last thing ended has been seen. What is still under way goes on. */
    fun leave() = _state.update { if (it.isBusy) it else BackupState.Idle }

    /** Returns whether it did: only one thing is under way at a time. */
    private fun start(busy: BackupState, work: suspend () -> BackupState): Boolean {
        val before = _state.value
        val starts = !before.isBusy && _state.compareAndSet(before, busy)
        if (starts) launch(work)
        return starts
    }

    private fun launch(work: suspend () -> BackupState) {
        scope.launch(Dispatchers.IO) { _state.value = work() }
    }

    /** All of it, so that nothing is held open while the database is busy. */
    private fun contentOf(document: Uri): ByteArray =
        documents.openToRead(document).use { it.readNBytes(MAX_BYTES + 1) }.also(::checkSize)

    private fun checkSize(content: ByteArray) {
        if (content.size > MAX_BYTES) throw BackupFormatException("This file is not a backup: it is far too big.")
    }

    private fun sha256(content: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(content).toHexString()

    private suspend fun refusingBadFiles(use: suspend () -> BackupState): BackupState = try {
        use()
    } catch (e: CancellationException) {
        throw e
    } catch (e: BackupFormatException) {
        BackupState.Refused(e.message.orEmpty())
    } catch (e: OutOfMemoryError) {
        // Reading a file takes many times its size. A restore under way has been undone.
        Log.e(TAG, "No memory for a backup", e)
        BackupState.Refused("This file is too big for the app to read.")
    } catch (e: Exception) {
        Log.e(TAG, "Could not use a backup", e)
        val unreadable = e is IOException || e is SecurityException
        BackupState.Refused(if (unreadable) "This file could not be read." else "The app could not take this backup.")
    }

    private suspend fun attempt(failure: String, work: suspend () -> Unit) {
        try {
            work()
        } catch (e: Throwable) {
            // Only the end of the scope ends the job, not a cancellation from within [work].
            currentCoroutineContext().ensureActive()
            Log.e(TAG, failure, e)
        }
    }

    private companion object {
        const val TAG = "ReelReps"

        /** Years of workouts take a few million bytes. Anything can be picked, a film as well. */
        const val MAX_BYTES = 32 * 1024 * 1024
    }
}
