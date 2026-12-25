package com.example.reel_reps.rest

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.reel_reps.data.targetContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The real alarm and the real notifications, as the system holds them. */
@RunWith(AndroidJUnit4::class)
class RestOutsideTest {
    private val context = targetContext()
    private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val notifier = AndroidRestNotifier(context)

    @Before
    fun allowNotifications() =
        automation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)

    @After
    fun cleanUp() {
        AndroidRestAlarms(context).cancel()
        notifier.cancelAll()
    }

    /** Our pending alarms as `dumpsys alarm` lists them, one text each. */
    private fun pendingAlarms(): List<String> {
        val dump = ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand("dumpsys alarm"))
            .use { it.readBytes().decodeToString() }
        return dump.substringAfter("pending alarms").split(Regex("(?=(?:RTC|ELAPSED)(?:_WAKEUP)? #\\d+: )"))
            .drop(1).filter { it.lineSequence().first().contains(" ${context.packageName}}") }
            .filter { "RestAlarmReceiver" in it }
    }

    private val soon get() = System.currentTimeMillis() + 3_600_000

    @Test
    fun theAlarmIsExactAndSecondReplacesFirst() {
        val alarms = AndroidRestAlarms(context)
        alarms.schedule(soon)
        alarms.schedule(soon + 60_000)
        val alarm = pendingAlarms().single()
        assertTrue(alarm, alarm.startsWith("RTC_WAKEUP"))
        assertTrue(alarm, Regex("window=0\\b").containsMatchIn(alarm))
        alarms.cancel()
        assertEquals(emptyList<String>(), pendingAlarms())
    }

    @Test
    fun withoutTheRightToBeExactItIsStillSet() {
        AndroidRestAlarms(context, canBeExact = { false }).schedule(soon)
        val alarm = pendingAlarms().single()
        assertFalse(alarm, Regex("window=0\\b").containsMatchIn(alarm))
    }

    private fun shown(id: Int): Notification? = manager.activeNotifications.find { it.id == id }?.notification

    /** The service takes a moment to list or drop one. */
    private fun waitFor(what: String, condition: () -> Boolean) {
        val deadline = android.os.SystemClock.uptimeMillis() + 10_000
        while (!condition()) {
            check(android.os.SystemClock.uptimeMillis() < deadline) { "never: $what" }
            Thread.yield()
        }
    }

    @Test
    fun theCountdownCountsDownToTheEnd() {
        val end = soon
        notifier.showCountdown(end, 3_600_000)
        waitFor("countdown") { shown(COUNTDOWN_ID) != null }
        val shown = shown(COUNTDOWN_ID)!!
        assertEquals("Rest", shown.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(end, shown.`when`)
        for (extra in listOf(
            Notification.EXTRA_SHOW_CHRONOMETER, Notification.EXTRA_CHRONOMETER_COUNT_DOWN, Notification.EXTRA_SHOW_WHEN,
        )) assertTrue(extra, shown.extras.getBoolean(extra))
        assertEquals(3_600_000, shown.timeoutAfter)
        assertEquals(Notification.CATEGORY_STOPWATCH, shown.category)
        assertEquals(Notification.VISIBILITY_PUBLIC, shown.visibility)
        assertTrue(shown.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertOpensTheApp(shown)
        assertSilent(COUNTDOWN_CHANNEL, NotificationManager.IMPORTANCE_LOW)
    }

    @Test
    fun theNoticeReplacesTheCountdownAndIsSilent() {
        notifier.showCountdown(soon, 3_600_000)
        waitFor("countdown") { shown(COUNTDOWN_ID) != null }
        notifier.showOver()
        waitFor("notice alone") { shown(OVER_ID) != null && shown(COUNTDOWN_ID) == null }
        val shown = shown(OVER_ID)!!
        assertEquals("Rest over", shown.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(Notification.CATEGORY_REMINDER, shown.category)
        assertEquals(Notification.VISIBILITY_PUBLIC, shown.visibility)
        assertFalse(shown.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertOpensTheApp(shown)
        assertSilent(OVER_CHANNEL, NotificationManager.IMPORTANCE_HIGH)

        notifier.showCountdown(soon, 3_600_000)
        waitFor("countdown alone") { shown(OVER_ID) == null && shown(COUNTDOWN_ID) != null }
        notifier.cancelAll()
        waitFor("nothing") { shown(OVER_ID) == null && shown(COUNTDOWN_ID) == null }
    }

    private fun assertOpensTheApp(notification: Notification) {
        val tap = notification.contentIntent
        assertNotNull(tap)
        assertTrue(tap.isActivity && tap.isImmutable)
        assertEquals(context.packageName, tap.creatorPackage)
    }

    private fun assertSilent(channelId: String, importance: Int) {
        val channel = manager.getNotificationChannel(channelId)
        assertEquals(importance, channel.importance)
        assertFalse(channel.shouldVibrate())
        if (importance >= NotificationManager.IMPORTANCE_DEFAULT) assertNull(channel.sound)
    }
}
