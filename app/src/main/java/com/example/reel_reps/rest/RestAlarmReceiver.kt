package com.example.reel_reps.rest

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.reel_reps.ReelRepsApplication
import kotlinx.coroutines.launch

/** The end of a rest. If the app was not running, the system has just started it for this. */
class RestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as ReelRepsApplication).container
        val result = goAsync()
        container.applicationScope.launch {
            try {
                container.restTimer.onAlarm()
            } finally {
                result.finish()
            }
        }
    }
}
