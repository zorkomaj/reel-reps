package com.example.reel_reps.rest

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** Wakes the app at the end of a rest. */
interface RestAlarms {
    /** Takes the place of an alarm set before. */
    fun schedule(atMs: Long)

    fun cancel()
}

/** One alarm of the system, which reaches [RestAlarmReceiver] even if the app is not running. */
class AndroidRestAlarms(
    private val context: Context,
    private val alarms: AlarmManager = context.getSystemService(AlarmManager::class.java),
    private val canBeExact: () -> Boolean = alarms::canScheduleExactAlarms,
) : RestAlarms {
    /** Late by some minutes at worst if the phone does not allow the app an exact alarm. */
    override fun schedule(atMs: Long) {
        if (canBeExact()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, alarm())
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, alarm())
        }
    }

    override fun cancel() = alarms.cancel(alarm())

    /** Always the same one, so that a second alarm replaces the first. */
    private fun alarm(): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, RestAlarmReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
