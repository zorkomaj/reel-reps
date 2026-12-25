package com.example.reel_reps.rest

import android.Manifest
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import com.example.reel_reps.data.targetContext

private val automation get() = InstrumentationRegistry.getInstrumentation().uiAutomation

fun allowNotifications() =
    automation.grantRuntimePermission(targetContext().packageName, Manifest.permission.POST_NOTIFICATIONS)

/** Our pending alarms as `dumpsys alarm` lists them, one text each. */
fun pendingRestAlarms(): List<String> {
    val dump = ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand("dumpsys alarm"))
        .use { it.readBytes().decodeToString() }
    return dump.substringAfter("pending alarms").split(Regex("(?=(?:RTC|ELAPSED)(?:_WAKEUP)? #\\d+: )"))
        .drop(1).filter { it.lineSequence().first().contains(" ${targetContext().packageName}}") }
        .filter { "RestAlarmReceiver" in it }
}
