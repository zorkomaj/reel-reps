package com.example.reel_reps

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.core.view.WindowCompat
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.AppShell

class MainActivity : ComponentActivity() {
    private var isDemo = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.enableEdgeToEdge(window)
        // The bars lie on ink and on wood: light icons, and no veil over the wood.
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        window.isNavigationBarContrastEnforced = false

        // Decided by this launch's own intent, never by anything that outlives it.
        val demo = DemoMode.launchFor(intent, this)
        isDemo = demo != null
        val container = (application as ReelRepsApplication).container
        setContent {
            PixelGridProvider {
                PixelOverlayHost {
                    if (demo == null) AppShell(container) else Demo(demo)
                }
            }
        }
    }

    /**
     * A demo ends when it leaves the screen. Left in its task, the launcher icon would bring it back,
     * and sets logged then would go to the demo's file instead of the owner's.
     */
    override fun onStop() {
        super.onStop()
        if (isDemo && !isChangingConfigurations) finishAndRemoveTask()
    }
}

@Composable
private fun Demo(demo: DemoLaunch) {
    val container by produceState<AppContainer?>(initialValue = null, demo) { value = demo.prepare() }
    container?.let { demo.sheet?.invoke() ?: AppShell(it, demo.openAt) }
}
