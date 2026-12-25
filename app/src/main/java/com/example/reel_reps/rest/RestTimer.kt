package com.example.reel_reps.rest

import android.util.Log
import com.example.reel_reps.core.rest.RestState
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.MetaEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

/**
 * The rest between two sets: a stored end time, one alarm for that time and a notification. Nothing
 * runs meanwhile, so the app may be closed or killed.
 *
 * It changes only in [writes], the queue of the workout's own changes. That keeps it in step with the
 * tick, finish or discard that causes the change, whatever else is waiting.
 */
class RestTimer(
    private val db: AppDatabase,
    private val writes: WriteQueue,
    private val alarms: RestAlarms,
    private val notifier: RestNotifier,
    private val clock: () -> Long,
) {
    private val meta = db.metaDao()
    private val _state = MutableStateFlow<RestState?>(null)
    private val _askAboutNotifications = MutableStateFlow(false)

    /** The rest that is running, or is over and not yet [seen]. */
    val state: StateFlow<RestState?> = _state.asStateFlow()

    /** Whether to ask the owner to allow notifications: once ever, at the first rest without them. */
    val askAboutNotifications: StateFlow<Boolean> = _askAboutNotifications.asStateFlow()

    init {
        writes.add { restore() }
    }

    /**
     * Starts the rest after the set [setId] at [nowMs] in place of the one before. Without any seconds
     * it does nothing and returns false: that exercise has no rest timer. Only to be called from
     * within a queued write.
     */
    suspend fun start(totalSec: Int, workoutExerciseId: Long, setId: Long, nowMs: Long = clock()): Boolean {
        val rest = RestState.startingAt(nowMs, totalSec, workoutExerciseId, setId) ?: return false
        meta.put(MetaEntity(REST_KEY, Json.encodeToString(rest)))
        _state.value = rest
        announce(rest)
        if (!notifier.allowed && meta.get(ASKED_KEY) == null) _askAboutNotifications.value = true
        return true
    }

    /** Ends the rest and takes back all it has shown. Only to be called from within a queued write. */
    suspend fun cancel() {
        notifier.cancelAll()
        _askAboutNotifications.value = false
        forget()
    }

    /** Ends the rest if the tick of [setId] started it. Only to be called from within a queued write. */
    suspend fun cancelAfter(setId: Long) {
        if (_state.value?.setId == setId) cancel()
    }

    /** The owner does not want to wait any longer. */
    fun skip() = writes.add { cancel() }

    /**
     * Ends a rest that has not begun: it would last too long, and its alarm would come as late. Decided
     * by the time when its turn comes, so that a rest begun meanwhile goes on.
     */
    fun clockSetBack() = writes.add { if (_state.value?.hasBegun(clock()) == false) cancel() }

    /** The app has shown that [rest] is over. The notification about it stays until it is tapped. */
    fun seen(rest: RestState) = writes.add { if (_state.value == rest) forget() }

    /** Asked only once, whatever the answer. The rest that led to the question may show itself now. */
    fun notificationsAnswered() {
        _askAboutNotifications.value = false
        writes.add {
            meta.put(MetaEntity(ASKED_KEY, "true"))
            _state.value?.let(::showCountdown)
        }
    }

    /** The alarm has gone off. Returns when its notification is out. */
    suspend fun onAlarm() = writes.addAndAwait {
        val rest = _state.value
        when {
            rest == null -> Unit // ended while the alarm was on its way
            isOver(clock()) -> notifier.showOver()
            !rest.hasBegun(clock()) -> cancel()
            else -> alarms.schedule(rest.endsAtMs) // the phone's clock was set back a little
        }
    }

    /** 0 without a rest. */
    fun remainingSec(nowMs: Long): Int = _state.value?.remainingSec(nowMs) ?: 0

    fun isOver(nowMs: Long): Boolean = _state.value?.isOver(nowMs) ?: true

    /**
     * Brings back the rest that was stored. The system drops the alarm and the notification of an app
     * that was stopped by force, so both are set again. A rest without its done set in the workout in
     * progress is what is left if a finish, an un-tick or a removal was cut short. One that has not
     * begun would last too long.
     */
    private suspend fun restore() {
        val stored = meta.get(REST_KEY) ?: return
        val rest = try {
            Json.decodeFromString<RestState>(stored)
        } catch (_: IllegalArgumentException) {
            null
        }
        val exercises = db.workoutDao().observeInProgress().first()?.exercises.orEmpty()
        val belongs = exercises.any { exercise ->
            exercise.entry.id == rest?.workoutExerciseId &&
                exercise.sets.any { it.id == rest.setId && it.doneAtMs != null }
        }
        if (rest == null || !belongs || !rest.hasBegun(clock())) return cancel()
        _state.value = rest
        if (!rest.isOver(clock())) announce(rest)
    }

    private fun announce(rest: RestState) {
        alarms.schedule(rest.endsAtMs)
        showCountdown(rest)
    }

    private fun showCountdown(rest: RestState) {
        val leftMs = rest.endsAtMs - clock()
        if (leftMs > 0) notifier.showCountdown(rest.endsAtMs, leftMs)
    }

    /**
     * The row goes last, and may stay if it cannot be deleted: the finish that ends the rest is done
     * by then and must not be reported as failed. [restore] keeps the row out of the next workout.
     */
    private suspend fun forget() {
        alarms.cancel()
        notifier.cancelCountdown()
        _state.value = null
        try {
            meta.delete(REST_KEY)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Could not delete the rest", e)
        }
    }

    private companion object {
        const val TAG = "ReelReps"
        const val REST_KEY = "rest"
        const val ASKED_KEY = "asked_about_notifications"
    }
}
