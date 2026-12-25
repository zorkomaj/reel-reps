package com.example.reel_reps.ui.tank

import androidx.compose.runtime.Composable
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.shell.SubPageFrame

/** Chooses a fish from all catches for one place of the tank. */
@Composable
fun TankPickerScreen(
    vm: TankPickerViewModel,
    stripe: AwningStripe,
    onBack: () -> Unit,
) = SubPageFrame("Pick a fish", stripe, onBack) {}
