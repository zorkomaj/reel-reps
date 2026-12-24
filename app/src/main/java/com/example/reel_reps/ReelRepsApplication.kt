package com.example.reel_reps

import android.app.Application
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
        applicationScope.launch { container.librarySeeder.seed() }
    }
}
