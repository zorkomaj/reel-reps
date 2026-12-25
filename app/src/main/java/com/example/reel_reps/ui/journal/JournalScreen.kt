package com.example.reel_reps.ui.journal

import androidx.compose.runtime.Composable
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.shell.ScreenFrame

/** UI spec 3.5. [onOpenFish] is given the id of a species. */
@Composable
fun JournalScreen(vm: JournalViewModel, onOpenFish: (speciesId: String) -> Unit) = ScreenFrame("Journal", AwningStripe.Journal)
