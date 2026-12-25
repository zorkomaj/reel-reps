package com.example.reel_reps

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.core.view.WindowCompat
import com.example.reel_reps.ui.pixel.Dest
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.AppShell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var isDemo = false

    /** Taps on a notification of the rest that the shell has yet to answer. */
    private val workoutRequests = Channel<Unit>(Channel.CONFLATED)
    private val workoutRequestFlow = workoutRequests.receiveAsFlow()

    /** What the shell on screen really works on. Only tests read it. */
    internal var shownContainer: AppContainer? = null
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Decided by this launch's own intent, never by anything that outlives it.
        val demo = DemoMode.launchFor(intent, this)
        isDemo = demo != null
        // A restored activity is where it was left, and has answered the tap that once started it.
        if (savedInstanceState == null) requestWorkout(intent)
        WindowCompat.enableEdgeToEdge(window)
        // The bars lie on ink and on wood: light icons, and no veil over the wood.
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        window.isNavigationBarContrastEnforced = false

        val container = (application as ReelRepsApplication).container
        setContent {
            PixelGridProvider {
                PixelOverlayHost {
                    if (demo == null) Shell(container, Dest.TODAY) else Demo(demo)
                }
            }
        }
    }

    /**
     * Called instead of starting a second activity, because the manifest says `singleTop`. An ordinary
     * launch of an ordinary activity changes nothing; a demo on either side starts afresh. A tap on a
     * notification of the rest opens the workout.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (isDemo || DemoMode.launchFor(intent, this) != null) startAfresh(intent) else requestWorkout(intent)
    }

    private fun requestWorkout(intent: Intent) {
        if (intent.getBooleanExtra(OPEN_WORKOUT, false)) workoutRequests.trySend(Unit)
    }

    /**
     * Android clears the task and starts [launch] in it. [finish] tells this activity so at once: a
     * demo's [onStop] must not remove the task, which is now the new activity's.
     */
    private fun startAfresh(launch: Intent) {
        startActivity(Intent(launch).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }

    /** A demo shows its own steps, and must not pay out the owner's. */
    override fun onStart() {
        super.onStart()
        if (!isDemo) (application as ReelRepsApplication).container.gameController.onAppShown()
    }

    /**
     * A demo ends when it leaves the screen. Left in its task, the launcher icon would bring it back,
     * and sets logged then would go to the demo's file instead of the owner's.
     */
    override fun onStop() {
        super.onStop()
        if (isDemo && !isFinishing && !isChangingConfigurations) finishAndRemoveTask()
    }

    @Composable
    private fun Demo(demo: DemoLaunch) {
        val container by produceState<AppContainer?>(initialValue = null, demo) {
            // A test's composition goes on in the thread that woke it, and navigation needs the main one.
            value = withContext(Dispatchers.Main) { demo.prepare() }
        }
        container?.let { demo.sheet?.invoke() ?: Shell(it, demo.openAt, demo.openPage) }
    }

    @Composable
    private fun Shell(container: AppContainer, openAt: Dest, openPage: (suspend (AppContainer) -> Any)? = null) {
        SideEffect { shownContainer = container }
        AppShell(container, openAt = openAt, openPage = openPage, workoutRequests = workoutRequestFlow)
    }

    companion object {
        /** An extra that asks for the Workout screen, if a workout is in progress. */
        internal const val OPEN_WORKOUT = "open_workout"
    }
}
