package com.example.reel_reps

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ManifestTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun requestsNoInternetPermission() {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS)
        assertFalse((info.requestedPermissions ?: emptyArray()).contains(android.Manifest.permission.INTERNET))
    }

    /** The rest timer's two, the steps, and nothing for a restart of the phone, which ends a rest. */
    @Test
    fun requestsExactAlarmsNotificationsAndStepsOnly() {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS)
        assertEquals(
            setOf(
                android.Manifest.permission.USE_EXACT_ALARM,
                android.Manifest.permission.POST_NOTIFICATIONS,
                "android.permission.health.READ_STEPS",
            ),
            info.requestedPermissions.orEmpty().filter { it.startsWith("android.permission.") }.toSet(),
        )
    }

    @Test
    fun noOtherAppCanEndARest() {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_RECEIVERS)
        val receiver = info.receivers.orEmpty().single { it.name.endsWith(".RestAlarmReceiver") }
        assertFalse(receiver.exported)
    }

    @Test
    fun cloudBackupIsOff() {
        assertEquals(0, ctx.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }
}
