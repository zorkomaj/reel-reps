package com.example.reel_reps.data

import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.completeWith
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * Runs writes one after the other in the order they were added, whoever added them, for as long as
 * [scope] lives. A write that fails is logged, and the ones after it still run.
 */
class WriteQueue(scope: CoroutineScope) {
    private val writes = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    private val worker = scope.launch {
        for (write in writes) {
            try {
                write()
            } catch (e: Exception) {
                // Only the end of the scope ends the queue, not a write that was cancelled by itself.
                currentCoroutineContext().ensureActive()
                Log.e(TAG, "Could not save a change", e)
            }
        }
    }

    init {
        worker.invokeOnCompletion { writes.cancel() }
    }

    fun add(write: suspend () -> Unit) {
        check(writes.trySend(write).isSuccess) { STOPPED }
    }

    /** Runs [write] in its turn, even if the caller is cancelled, and returns or throws what it does. */
    suspend fun <T> addAndAwait(write: suspend () -> T): T {
        val result = CompletableDeferred<T>()
        add { result.completeWith(runCatching { write() }) }
        val onStop = worker.invokeOnCompletion { result.completeExceptionally(IllegalStateException(STOPPED)) }
        try {
            return result.await()
        } finally {
            onStop.dispose()
        }
    }

    private companion object {
        const val TAG = "ReelReps"
        const val STOPPED = "The write queue has stopped"
    }
}
