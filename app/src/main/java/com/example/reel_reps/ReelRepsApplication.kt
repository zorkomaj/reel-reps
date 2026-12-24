package com.example.reel_reps

import android.app.Application
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReelRepsApplication : Application() {
    lateinit var container: AppContainer
        private set

    /** Work that lives as long as the process, off the main thread. */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        applicationScope.launch { seedLibrary() }
    }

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
