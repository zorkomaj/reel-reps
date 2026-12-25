package com.example.reel_reps.steps

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.SubPageList
import com.example.reel_reps.ui.shell.sandGround
import com.example.reel_reps.ui.shell.statusBarHeight
import com.example.reel_reps.ui.steps.PrivacyPlate
import com.example.reel_reps.ui.steps.RewardPlate

/** Opened by Health Connect, to say why the app reads steps. */
class StepsRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.enableEdgeToEdge(window)
        // The status bar lies on ink, and the navigation bar on sand: there is no bottom bar here.
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = true
        }
        setContent {
            PixelGridProvider {
                PixelOverlayHost {
                    Box(Modifier.fillMaxSize().sandGround()) {
                        SubPageList("Steps", AwningStripe.Today, onBack = ::finish) {
                            item { PrivacyPlate() }
                            item { RewardPlate() }
                        }
                        Spacer(Modifier.fillMaxWidth().height(statusBarHeight()).background(Pal.ink))
                    }
                }
            }
        }
    }
}
