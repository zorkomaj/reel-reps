package com.example.reel_reps.rest

import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.rest.RestState
import com.example.reel_reps.data.ExerciseRepository
import com.example.reel_reps.data.NOW
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.MetaEntity
import com.example.reel_reps.data.inMemoryDatabase
import com.example.reel_reps.data.setsOf
import com.example.reel_reps.ui.workout.FinishResult
import com.example.reel_reps.ui.workout.WorkoutViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RestTimerTest {
    private lateinit var db: AppDatabase
    private lateinit var workouts: WorkoutRepository
    private lateinit var scope: CoroutineScope
    private lateinit var writes: WriteQueue
    private val alarms = FakeRestAlarms()
    private val notifier = FakeRestNotifier()
    private lateinit var exercises: ExerciseRepository
    private lateinit var bench: String
    private val viewModels = mutableListOf<WorkoutViewModel>()
    private var workoutId = 0L

    /** Two exercises of the workout in progress, and the first set of each. */
    private var first = 0L
    private var second = 0L
    private var setId = 0L
    private var secondSetId = 0L

    @Volatile
    private var now = NOW

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        workouts = WorkoutRepository(db)
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        writes = WriteQueue(scope)
        exercises = ExerciseRepository(db)
        runBlocking {
            bench = exercises.createCustom("Bench", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
            startWorkout()
        }
    }

    private suspend fun startWorkout() {
        workoutId = workouts.start(null, "Today", NOW)
        first = workouts.addExercise(workoutId, bench, NOW)
        second = workouts.addExercise(workoutId, bench, NOW)
        setId = workouts.setsOf(workoutId, first).first().id
        secondSetId = workouts.setsOf(workoutId, second).first().id
        for (id in listOf(setId, secondSetId)) workouts.updateSet(id, 45.0, 10, null)
    }

    /** As with a full disk. */
    private fun failEveryDelete(fail: Boolean = true) = db.openHelper.writableDatabase.execSQL(
        if (fail) "CREATE TRIGGER no_delete BEFORE DELETE ON meta BEGIN SELECT RAISE(ABORT, 'no'); END" else "DROP TRIGGER no_delete",
    )

    private fun viewModel(timer: RestTimer) =
        WorkoutViewModel(workouts, exercises, writes, timer) { now }.also { viewModels += it }

    @After
    fun tearDown() {
        // A query still running when the database closes would crash the test process.
        runBlocking {
            viewModels.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() }
            scope.coroutineContext.job.cancelAndJoin()
        }
        db.close()
    }

    /** As the app makes it when its process starts, once the stored rest has been read. */
    private suspend fun timer() = RestTimer(db, writes, alarms, notifier) { now }.also { settle() }

    private suspend fun settle() = writes.addAndAwait {}

    /** As after the process was killed; [forced] also takes what the system held for the app. */
    private suspend fun restarted(forced: Boolean = false): RestTimer {
        if (forced) {
            alarms.cancel()
            notifier.cancelAll()
        }
        return timer()
    }

    /** Like the tick of the first set of the exercise [id], unless not [ticked]. */
    private suspend fun RestTimer.started(totalSec: Int = 90, id: Long = first, ticked: Boolean = true) =
        writes.addAndAwait {
            val set = if (id == first) setId else secondSetId
            if (ticked) workouts.setDone(set, now)
            start(totalSec, id, set)
        }

    @Test
    fun startStoresEndTime() = runTest {
        val timer = timer()
        assertTrue(timer.started())
        assertEquals(RestState(NOW + 90_000, 90, first, setId), timer.state.value)
        assertEquals(timer.state.value, restarted().state.value)
    }

    /** A tick that waits in the queue does not make the rest longer. */
    @Test
    fun startCountsFromTheGivenTime() = runTest {
        val timer = timer()
        now = NOW + 4_000
        writes.addAndAwait { timer.start(90, first, setId, nowMs = NOW) }
        assertEquals(NOW + 90_000, timer.state.value?.endsAtMs)
        assertEquals(NOW + 90_000 to 86_000L, notifier.countdown)
    }

    @Test
    fun remainingCountsDown() = runTest {
        val timer = timer()
        timer.started()
        assertEquals(listOf(90, 60, 1), listOf(0L, 30_000L, 89_500L).map { timer.remainingSec(NOW + it) })
        assertFalse(timer.isOver(NOW + 89_500))
    }

    @Test
    fun remainingNeverNegative() = runTest {
        val timer = timer()
        timer.started()
        assertEquals(0, timer.remainingSec(NOW + 90_000 + 10 * 60_000))
        assertTrue(timer.isOver(NOW + 90_000 + 10 * 60_000))
    }

    @Test
    fun restoredFromStorageByANewInstance() = runTest {
        timer().started()
        now = NOW + 30_000
        val restored = restarted()
        assertEquals(RestState(NOW + 90_000, 90, first, setId), restored.state.value)
        assertEquals(60, restored.remainingSec(now))
    }

    /** A force-stop takes the alarm and the notification away; the next start of the app sets both again. */
    @Test
    fun aRestoredRestIsAnnouncedAgain() = runTest {
        timer().started()
        now = NOW + 30_000
        restarted(forced = true)
        assertEquals(NOW + 90_000, alarms.atMs)
        assertEquals(NOW + 90_000 to 60_000L, notifier.countdown)
    }

    @Test
    fun anExpiredRestIsOverOnRestore() = runTest {
        timer().started()
        now = NOW + 90_000 + 3_600_000
        val restored = restarted(forced = true)
        assertEquals(RestState(NOW + 90_000, 90, first, setId), restored.state.value)
        assertTrue(restored.isOver(now))
        assertEquals(0, restored.remainingSec(now))
        assertNull("an alarm for the past", alarms.atMs)
        assertNull("a countdown below zero", notifier.countdown)
    }

    @Test
    fun aRestSeenToBeOverIsCleared() = runTest {
        val timer = timer()
        timer.started()
        now = NOW + 90_000
        timer.onAlarm()
        timer.seen(timer.state.value!!)
        settle()
        assertNull(timer.state.value)
        assertTrue("the notice stays for the owner to tap", notifier.over)
        assertNull(restarted().state.value)
    }

    /** What the screen showed was the rest before. */
    @Test
    fun seeingAnOldRestLeavesTheNewOne() = runTest {
        val timer = timer()
        timer.started()
        val old = timer.state.value!!
        now = NOW + 90_000
        timer.started(id = second)
        timer.seen(old)
        settle()
        assertEquals(RestState(NOW + 180_000, 90, second, secondSetId), timer.state.value)
        assertEquals(NOW + 180_000, alarms.atMs)
    }

    @Test
    fun skipClears() = runTest {
        val timer = timer()
        timer.started()
        timer.skip()
        settle()
        assertNothingLeft(timer)
    }

    /** Also the notice of a rest that is over already. */
    @Test
    fun cancelTakesTheNoticeBack() = runTest {
        val timer = timer()
        timer.started()
        now = NOW + 90_000
        timer.onAlarm()
        assertTrue(notifier.over)
        writes.addAndAwait { timer.cancel() }
        assertNothingLeft(timer)
    }

    @Test
    fun secondStartReplacesTheFirst() = runTest {
        val timer = timer()
        timer.started()
        now = NOW + 20_000
        timer.started(totalSec = 60, id = second)
        assertEquals(RestState(NOW + 80_000, 60, second, secondSetId), timer.state.value)
        assertEquals(NOW + 80_000, alarms.atMs)
        assertEquals(NOW + 80_000 to 60_000L, notifier.countdown)
        assertEquals(timer.state.value, restarted().state.value)
    }

    @Test
    fun zeroSecondsDoesNotStart() = runTest {
        val timer = timer()
        assertFalse(timer.started(totalSec = 0))
        assertNothingLeft(timer)
    }

    @Test
    fun zeroSecondsLeavesARunningRest() = runTest {
        val timer = timer()
        timer.started()
        assertFalse(timer.started(totalSec = 0, id = second))
        assertEquals(RestState(NOW + 90_000, 90, first, setId), timer.state.value)
        assertEquals(NOW + 90_000, alarms.atMs)
    }

    @Test
    fun anAlarmIsScheduledForTheEndTime() = runTest {
        timer().started()
        assertEquals(NOW + 90_000, alarms.atMs)
    }

    @Test
    fun theAlarmTurnsTheCountdownIntoTheNotice() = runTest {
        val timer = timer()
        timer.started()
        assertEquals(NOW + 90_000 to 90_000L, notifier.countdown)
        now = NOW + 90_000
        timer.onAlarm()
        assertNull(notifier.countdown)
        assertTrue(notifier.over)
    }

    /** The system starts the app for the alarm: the stored rest has to be read before it is answered. */
    @Test
    fun theAlarmIsAnsweredByANewProcess() = runTest {
        timer().started()
        now = NOW + 90_000
        RestTimer(db, writes, alarms, notifier) { now }.onAlarm()
        assertTrue(notifier.over)
    }

    @Test
    fun anAlarmThatComesAfterTheEndOfItsRestSaysNothing() = runTest {
        val timer = timer()
        timer.started()
        timer.skip()
        now = NOW + 90_000
        timer.onAlarm()
        assertNothingLeft(timer)
    }

    @Test
    fun anAlarmThatComesTooEarlyIsSetAgain() = runTest {
        val timer = timer()
        timer.started()
        alarms.cancel()
        now = NOW + 60_000
        timer.onAlarm()
        assertFalse(notifier.over)
        assertEquals(NOW + 90_000, alarms.atMs)
    }

    @Test
    fun withoutPermissionTheRestStillRuns() = runTest {
        notifier.allowed = false
        val timer = timer()
        timer.started()
        assertEquals(RestState(NOW + 90_000, 90, first, setId), timer.state.value)
        assertNull(notifier.countdown)
    }

    @Test
    fun asksAboutNotificationsOnceEver() = runTest {
        notifier.allowed = false
        val timer = timer()
        assertFalse(timer.askAboutNotifications.value)
        timer.started()
        assertTrue(timer.askAboutNotifications.value)
        timer.notificationsAnswered()
        settle()
        assertFalse(timer.askAboutNotifications.value)
        timer.started()
        assertFalse(timer.askAboutNotifications.value)
        val next = restarted()
        next.started()
        assertFalse(next.askAboutNotifications.value)
    }

    @Test
    fun anAllowedRunningRestShowsItselfAtOnce() = runTest {
        notifier.allowed = false
        val timer = timer()
        timer.started()
        notifier.allowed = true
        now = NOW + 10_000
        timer.notificationsAnswered()
        settle()
        assertEquals(NOW + 90_000 to 80_000L, notifier.countdown)
    }

    @Test
    fun doesNotAskWhenNotificationsAreAllowed() = runTest {
        val timer = timer()
        timer.started()
        assertFalse(timer.askAboutNotifications.value)
    }

    /** Killed between the two writes of a finish. */
    @Test
    fun aRestWithoutAWorkoutIsNotBroughtBack() = runTest {
        timer().started()
        workouts.discard(workoutId)
        assertNothingLeft(restarted())
        assertNull(db.metaDao().get("rest"))
    }

    /** What a finish leaves behind if the row could not be deleted. */
    @Test
    fun aRestOfAnotherWorkoutIsNotBroughtBack() = runTest {
        timer().started()
        workouts.discard(workoutId)
        startWorkout()
        assertNothingLeft(restarted())
    }

    /** The process died between the two writes of an un-tick, or of a removal. */
    @Test
    fun aRestWhoseSetIsNotDoneAnyMoreIsNotBroughtBack() = runTest {
        timer().started()
        workouts.setDone(setId, null)
        assertNothingLeft(restarted())
        timer().started()
        workouts.removeSet(setId)
        assertNothingLeft(restarted())
    }

    /** What a restored backup does: from another thread, and the rows of the rest are gone. */
    @Test
    fun skippingIsSafeAfterEveryRowWasReplaced() = runTest {
        val timer = timer()
        timer.started()
        db.workoutDao().deleteAll()
        startWorkout()
        withContext(Dispatchers.IO) { timer.skip() }
        settle()
        assertNothingLeft(timer)
        timer.started()
        assertEquals(RestState(NOW + 90_000, 90, first, setId), timer.state.value)
    }

    @Test
    fun aRowThatCannotBeDeletedDoesNotKeepTheRest() = runTest {
        val timer = timer()
        timer.started()
        failEveryDelete()
        writes.addAndAwait { timer.cancel() }
        assertNothingShown(timer)
        assertNotNull("the row really stayed", db.metaDao().get("rest"))
        failEveryDelete(false)
        timer.started()
        now = NOW + 90_000
        timer.onAlarm()
        failEveryDelete()
        timer.seen(timer.state.value!!)
        settle()
        assertNull(timer.state.value)
        assertNull(alarms.atMs)
    }

    @Test
    fun aFinishOrDiscardIsReportedWellWithoutTheDelete() = runTest {
        for (finish in listOf(true, false)) {
            val timer = timer()
            val viewModel = viewModel(timer)
            if (finish) viewModel.tick(setId) else timer.started(ticked = false)
            settle()
            assertNotNull(timer.state.value)
            failEveryDelete()
            if (finish) assertEquals(FinishResult.Finished(1, workoutId), viewModel.finish()) else assertTrue(viewModel.discard())
            assertNull(workouts.observeInProgress().first())
            assertNothingShown(timer)
            failEveryDelete(false)
            startWorkout()
            assertNothingLeft(restarted())
        }
    }

    /** By an hour, in the middle of the rest: it would last an hour longer. */
    @Test
    fun aClockSetBackEndsTheRestOnRestore() = runTest {
        timer().started()
        now = NOW - 3_600_000
        assertNothingLeft(restarted())
    }

    @Test
    fun aClockSetBackEndsTheRestWhenTheAlarmComes() = runTest {
        val timer = timer()
        timer.started()
        now = NOW - 3_600_000
        timer.onAlarm()
        assertNothingLeft(timer)
    }

    @Test
    fun aStoredRestThatCannotBeReadIsDropped() = runTest {
        for (text in listOf("", "soon", "{}")) {
            db.metaDao().put(MetaEntity("rest", text))
            assertNothingLeft(restarted())
            assertNull(db.metaDao().get("rest"))
        }
    }

    @Test
    fun finishingTheWorkoutCancelsTheRest() = runTest {
        val timer = timer()
        val viewModel = viewModel(timer)
        viewModel.tick(setId)
        settle()
        assertEquals(180, timer.state.value?.totalSec)
        viewModel.finish()
        assertNothingLeft(timer)
    }

    private suspend fun assertNothingLeft(timer: RestTimer) {
        assertNothingShown(timer)
        assertNull("stored", db.metaDao().get("rest"))
    }

    private fun assertNothingShown(timer: RestTimer) {
        assertNull(timer.state.value)
        assertNull("alarm", alarms.atMs)
        assertNull("countdown", notifier.countdown)
        assertFalse("notice", notifier.over)
    }
}
