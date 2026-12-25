package com.example.reel_reps.steps

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.ScreenFrame
import com.example.reel_reps.ui.shell.sandGround

/** Opened by Health Connect, to say why the app reads steps. */
class StepsRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.enableEdgeToEdge(window)
        setContent {
            PixelGridProvider {
                PixelOverlayHost {
                    Box(Modifier.fillMaxSize().sandGround()) { ScreenFrame("Steps", AwningStripe.Today) }
                }
            }
        }
    }
}
