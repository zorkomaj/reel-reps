package com.example.reel_reps

import android.app.Application
import android.content.pm.ApplicationInfo
import android.os.StrictMode
import android.util.Log
import com.example.reel_reps.steps.HealthConnectSteps
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class ReelRepsApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) logSlowMainThreadWork()
        container = AppContainer(this, stepSource = HealthConnectSteps(this))
        container.applicationScope.launch { seedLibrary() }
        container.restTimer // brings back a rest that is still running, with its alarm
        container.gameController.start()
    }

    private fun logSlowMainThreadWork() =
        StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())

    /** A failed seed leaves the library as it was and runs again on the next launch. */
    private suspend fun seedLibrary() {
        try {
            container.librarySeeder.seed()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Could not update the exercise library", e)
        }
    }

    private companion object {
        const val TAG = "ReelReps"
    }
}
