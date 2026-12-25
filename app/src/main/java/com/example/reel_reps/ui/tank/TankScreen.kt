package com.example.reel_reps.ui.tank

import androidx.compose.runtime.Composable
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.shell.ScreenFrame

/** UI spec 3.7. [onOpenFish] is given the id of a species, [onPick] a place to fill or change. */
@Composable
fun TankScreen(vm: TankViewModel, onOpenFish: (speciesId: String) -> Unit, onPick: (place: Int) -> Unit) = ScreenFrame("Aquarium", AwningStripe.Aquarium)
