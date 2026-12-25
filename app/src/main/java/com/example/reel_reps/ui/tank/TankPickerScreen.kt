package com.example.reel_reps.ui.tank

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.FilterStrip
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.shell.PAGE_BOTTOM
import com.example.reel_reps.ui.shell.PAGE_TOP
import com.example.reel_reps.ui.shell.SubPageFrame

/** The room above the filters, which is part of what they take touches in. */
private const val ABOVE_FILTERS = 6

/** Chooses a fish from all catches for one place of the tank. One that is tapped goes in at once. */
@Composable
fun TankPickerScreen(
    vm: TankPickerViewModel,
    stripe: AwningStripe,
    onBack: () -> Unit,
) = SubPageFrame("Pick a fish", stripe, onBack) {
    val state = vm.state.collectAsStateWithLifecycle().value ?: return@SubPageFrame
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = (PAGE_TOP - ABOVE_FILTERS).dp, bottom = PAGE_BOTTOM.dp),
    ) {
        state.current?.let { current ->
            item(key = "current") {
                CurrentFish(
                    current,
                    canSwap = !state.choosing,
                    onTakeOut = {
                        vm.takeOut()
                        onBack()
                    },
                    onSwap = vm::swap,
                )
            }
        }
        if (!state.choosing) return@LazyColumn
        if (state.nothing != null) {
            item(key = "nothing") { NothingToPick(state.nothing) }
            return@LazyColumn
        }
        item(key = "waters") { FilterStrip(state.waters, state.water, vm::show, above = ABOVE_FILTERS.dp) }
        items(state.rows, key = { it.catchId }, contentType = { "catch" }) { row ->
            CatchRow(row) {
                vm.put(row.catchId)
                onBack()
            }
        }
    }
}

/** What the place holds now, and what can be done with it. */
@Composable
private fun CurrentFish(row: PickerRow, canSwap: Boolean, onTakeOut: () -> Unit, onSwap: () -> Unit) =
    PixelPanel(Modifier.artColumn().padding(start = 16.dp, top = ABOVE_FILTERS.dp, end = 16.dp, bottom = 20.dp)) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 20.dp)) {
            CatchLine(row, Modifier.semantics(mergeDescendants = true) { contentDescription = row.description })
            Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                PixelButton("Take out", onTakeOut, Modifier.weight(1f))
                PixelButton("Swap", onSwap, Modifier.weight(1f), enabled = canSwap)
            }
        }
    }

/** Straight on the sand, like the rows of the exercise picker. */
@Composable
private fun CatchRow(row: PickerRow, onClick: () -> Unit) = Column(
    Modifier
        .artColumn()
        .clickable(
            interactionSource = null,
            indication = null,
            onClickLabel = "Put in the tank",
            role = Role.Button,
            onClick = onClick,
        )
        .semantics { contentDescription = row.description }
        .padding(horizontal = 12.dp),
) {
    CatchLine(row, Modifier.padding(vertical = 9.dp))
    Spacer(Modifier.fillMaxWidth().height(2.dp).background(Pal.tan))
}

@Composable
private fun CatchLine(row: PickerRow, modifier: Modifier) = Row(
    modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    FishThumbnail(row.species, row.shiny)
    Column(Modifier.weight(1f)) {
        PixelText(row.species.name, PixelType.m)
        PixelText(row.detail, PixelType.s.copy(color = Pal.brown))
    }
    if (row.shiny) PixelSprite(PixelIcons.icon(Icon.starS), scale = 2)
    if (row.trophy) PixelSprite(PixelIcons.icon(Icon.cupS), scale = 2)
}

@Composable
private fun NothingToPick(text: String) =
    PixelPanel(Modifier.artColumn().padding(start = 16.dp, top = ABOVE_FILTERS.dp, end = 16.dp, bottom = 28.dp)) {
        PixelText(text, PixelType.s, Modifier.fillMaxWidth().padding(16.dp))
    }
