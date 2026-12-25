package com.example.reel_reps.data.game

import android.util.Log
import com.example.reel_reps.core.game.GameConfig
import com.example.reel_reps.core.rest.RestState
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.rest.RestTimer
import com.example.reel_reps.steps.StepLook
import com.example.reel_reps.steps.StepSource
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Started once by the application on the owner's container, and by a demo that asks for it. */
class GameController(
    private val writer: GameWriter,
    private val writes: WriteQueue,
    private val restTimer: RestTimer,
    private val steps: StepSource,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
) {
    private val reading = Mutex()
    private var lastReadMs: Long? = null

    /** Rolls what was missed, then follows the rest: over lands with a full rest, ended early without. */
    fun start() {
        writes.add {
            writer.rollMissing()
            // The rest timer has brought back its rest by now. Without one there is nothing to wait for.
            if (restTimer.state.value == null) writer.landWaiting(fullRest = false)
        }
        scope.launch { followRest() }
    }

    /** Reads and settles steps if access is given; at most once a minute. */
    fun onAppShown() {
        scope.launch {
            try {
                reading.withLock { readSteps() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Could not read the steps", e)
            }
        }
    }

    private suspend fun followRest() {
        var last: RestState? = null
        restTimer.state.collectLatest { rest ->
            val ended = last
            last = rest
            if (rest != null) {
                // By the clock and not in one go: a delay stands still while the phone sleeps.
                while (!rest.isOver(clock())) delay((rest.endsAtMs - clock()).coerceIn(1, LOOK_AGAIN_MS))
                landAfter(rest, fullRest = true)
            } else if (ended != null) {
                landAfter(ended, fullRest = ended.isOver(clock()))
            }
        }
    }

    /** If a tick has started another rest meanwhile, it has landed the casts itself, and its own must wait. */
    private fun landAfter(rest: RestState, fullRest: Boolean) = writes.add {
        val current = restTimer.state.value
        if (current == null || current == rest) writer.landAfterRest(rest.setId, fullRest)
    }

    /**
     * Only a real reading counts for the minute and is settled. After an error, or without access, nothing is
     * written, and the next try is made at once.
     */
    private suspend fun readSteps() {
        val now = clock()
        if (lastReadMs?.let { now - it in 0 until MINUTE_MS } == true) return
        val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        val look = steps.look(today.minusDays(GameConfig.Default.averageDays - 1L), today)
        if (look !is StepLook.Days) return
        lastReadMs = now
        writes.add { writer.settleSteps(look.steps) }
    }

    private companion object {
        const val TAG = "ReelReps"
        const val MINUTE_MS = 60_000L
        const val LOOK_AGAIN_MS = 1_000L
    }
}
