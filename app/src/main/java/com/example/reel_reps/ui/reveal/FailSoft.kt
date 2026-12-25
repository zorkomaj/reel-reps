package com.example.reel_reps.ui.reveal

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.retryWhen

// A fish must never keep the owner out of the logger: what fails in the game is logged and left out.

private const val TRY_AGAIN_MS = 60_000L

internal fun logWarning(message: String, cause: Throwable?) {
    Log.w("ReelReps", message, cause)
}

/** Does not fail when [what] cannot be read, but says nothing new until a later try works. */
internal fun <T> Flow<T>.triedAgain(what: String, warn: (String, Throwable?) -> Unit = ::logWarning): Flow<T> =
    retryWhen { cause, _ ->
        if (cause !is Exception || cause is CancellationException) return@retryWhen false
        warn("Could not read $what", cause)
        delay(TRY_AGAIN_MS)
        true
    }

/** Null if [block] fails. */
internal suspend fun <T : Any> orNull(
    what: String,
    warn: (String, Throwable?) -> Unit = ::logWarning,
    block: suspend () -> T,
): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    warn("Could not $what", e)
    null
}
