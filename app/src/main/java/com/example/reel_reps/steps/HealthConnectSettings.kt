package com.example.reel_reps.steps

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.health.connect.HealthConnectManager
import android.util.Log
import androidx.health.connect.client.HealthConnectClient

/** Opens this app's access in Health Connect or, failing that, its first page. False if the phone lets the app open neither. */
fun openHealthConnect(context: Context): Boolean {
    val pages = listOf(
        Intent(HealthConnectManager.ACTION_MANAGE_HEALTH_PERMISSIONS).putExtra(Intent.EXTRA_PACKAGE_NAME, context.packageName),
        Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS),
    )
    return pages.any { page ->
        try {
            context.startActivity(page)
            true
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No page for ${page.action}", e)
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to open ${page.action}", e)
            false
        }
    }
}

private const val TAG = "ReelReps"
