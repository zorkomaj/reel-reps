package com.example.reel_reps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.Awning
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.ButtonVariant
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelDialog
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.shell.sandGround
import com.example.reel_reps.ui.shell.statusBarHeight

/** The parts of the kit on one sheet, for looking at. */
@Composable
fun KitSheet(withDialog: Boolean) {
    var dialogOpen by remember { mutableStateOf(withDialog) }
    Column(
        Modifier.fillMaxSize().sandGround().padding(top = statusBarHeight()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AwningStripe.entries.forEach { Awning(it.name, it) }
        Column(
            Modifier.artColumn().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            PixelPanel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    PixelText("Plate", style = PixelType.m)
                    PixelText("Small text on a plate", style = PixelType.s)
                }
            }
            ButtonVariant.entries.forEach { variant ->
                PixelButton(variant.name, { dialogOpen = true }, Modifier.fillMaxWidth(), variant)
            }
            PixelButton("Disabled", {}, Modifier.fillMaxWidth(), enabled = false)
        }
    }
    if (dialogOpen) {
        PixelDialog(
            title = "Discard this workout?",
            message = "The sets you ticked today are deleted. This cannot be undone.",
            confirmText = "Discard",
            onConfirm = { dialogOpen = false },
            dismissText = "Keep it",
            onDismiss = { dialogOpen = false },
        )
    }
}
