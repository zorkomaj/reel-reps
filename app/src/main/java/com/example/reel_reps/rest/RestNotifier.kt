package com.example.reel_reps.rest

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.reel_reps.MainActivity
import com.example.reel_reps.R

internal const val COUNTDOWN_ID = 1
internal const val OVER_ID = 2
internal const val COUNTDOWN_CHANNEL = "rest_countdown"
internal const val OVER_CHANNEL = "rest_timer"

/** What a rest shows outside the app. Never a sound, never a vibration: the owner wants none. */
interface RestNotifier {
    /** Whether the owner lets the app show notifications. If not, showing does nothing. */
    val allowed: Boolean

    /** Counts down to [endsAtMs], which is [durationMs] from now. Takes the place of either notification. */
    fun showCountdown(endsAtMs: Long, durationMs: Long)

    /** Takes the place of the countdown. */
    fun showOver()

    fun cancelCountdown()

    fun cancelAll()
}

class AndroidRestNotifier(private val context: Context) : RestNotifier {
    private val manager = context.getSystemService(NotificationManager::class.java)

    override val allowed: Boolean get() = manager.areNotificationsEnabled()

    /** The system does the counting, and takes it away at the end, whether the app is running or not. */
    override fun showCountdown(endsAtMs: Long, durationMs: Long) {
        manager.cancel(OVER_ID)
        val channel = NotificationChannel(COUNTDOWN_CHANNEL, "Rest countdown", NotificationManager.IMPORTANCE_LOW)
        post(COUNTDOWN_ID, channel) {
            setContentTitle("Rest")
            setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            setWhen(endsAtMs)
            setShowWhen(true)
            setUsesChronometer(true)
            setChronometerCountDown(true)
            setTimeoutAfter(durationMs)
            setOngoing(true)
            setSilent(true)
        }
    }

    /**
     * A banner without a sound. It comes from the channel's importance, which cannot be changed once
     * the channel is there; setSilent() would keep the banner away.
     */
    override fun showOver() {
        manager.cancel(COUNTDOWN_ID)
        val channel = NotificationChannel(OVER_CHANNEL, "Rest timer", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null)
            enableVibration(false)
        }
        post(OVER_ID, channel) {
            setContentTitle("Rest over")
            setCategory(NotificationCompat.CATEGORY_REMINDER)
            setAutoCancel(true)
        }
    }

    override fun cancelCountdown() = manager.cancel(COUNTDOWN_ID)

    override fun cancelAll() {
        manager.cancel(COUNTDOWN_ID)
        manager.cancel(OVER_ID)
    }

    private fun post(id: Int, channel: NotificationChannel, content: NotificationCompat.Builder.() -> Unit) {
        if (!allowed) return
        manager.createNotificationChannel(channel) // changes nothing if it is there already
        val notification: Notification = NotificationCompat.Builder(context, channel.id)
            .setSmallIcon(R.drawable.ic_rest)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openWorkout())
            .apply(content)
            .build()
        manager.notify(id, notification)
    }

    private fun openWorkout(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).putExtra(MainActivity.OPEN_WORKOUT, true),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
