package com.example.reel_reps.ui.tank

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.data.game.TankFish
import com.example.reel_reps.data.game.TankState
import com.example.reel_reps.ui.fish.FishBox
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.TypeToken
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.box
import com.example.reel_reps.ui.pixel.notchedOutline
import com.example.reel_reps.ui.pixel.plate
import com.example.reel_reps.ui.shell.PAGE_BOTTOM
import com.example.reel_reps.ui.shell.PAGE_TOP
import com.example.reel_reps.ui.shell.ScreenFrame

private const val COLUMNS = 4

/** UI spec 3.7. [onOpenFish] is given the id of a species, [onPick] a place to fill or change. */
@Composable
fun TankScreen(vm: TankViewModel, onOpenFish: (speciesId: String) -> Unit, onPick: (place: Int) -> Unit) {
    val tank by vm.state.collectAsStateWithLifecycle()
    val swimmers by vm.swimmers.collectAsStateWithLifecycle()
    ScreenFrame("Aquarium", AwningStripe.Aquarium, trailing = { tank?.let { PlacesPlate(it) } }) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .artColumn()
                .padding(start = 16.dp, top = PAGE_TOP.dp, end = 16.dp, bottom = PAGE_BOTTOM.dp),
        ) {
            PixelPanel { TankScene(swimmers) }
            tank?.let { Favourites(it, onOpenFish, onPick) }
        }
    }
}

/** UI spec 2.2: the plate at the right of the awning. */
@Composable
private fun PlacesPlate(tank: TankState) = Box(
    Modifier.height(36.dp).plate().padding(horizontal = 10.dp),
    contentAlignment = Alignment.Center,
) {
    PixelText(placesText(tank), PixelType.s, maxLines = 1)
}

/**
 * The mockup's grid. The button below it is not in the mockup, where nothing says how a fish leaves
 * the tank: after it, a tap on a favourite opens the picker for its place in place of its page.
 */
@Composable
private fun Favourites(tank: TankState, onOpenFish: (String) -> Unit, onPick: (Int) -> Unit) {
    var changing by rememberSaveable { mutableStateOf(false) }
    val inPlace = remember(tank) { tank.fish.associateBy { it.place } }
    val changeable = changing && inPlace.isNotEmpty()

    fun pick(place: Int) {
        changing = false
        onPick(place)
    }

    Row(
        Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelText("Favourites", PixelType.m, Modifier.semantics { heading() }, maxLines = 1)
        PixelText(if (changeable) "tap one to change" else "drawn to scale", PixelType.s.copy(color = Pal.brown), maxLines = 1)
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (row in (0 until tank.places).chunked(COLUMNS)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (place in row) {
                    val fish = inPlace[place]
                    when {
                        fish == null -> EmptyPlace(place) { pick(place) }
                        changeable -> Favourite(fish, "Change", changing = true) { pick(place) }
                        else -> Favourite(fish, "Open its page", changing = false) { onOpenFish(fish.species.id) }
                    }
                }
            }
        }
    }
    if (inPlace.isNotEmpty()) {
        PixelButton(
            if (changeable) "Done" else "Change favourites",
            onClick = { changing = !changing },
            Modifier.fillMaxWidth().padding(top = 26.dp),
        )
    }
}

/** UI spec 2.19. Yellow, like what is chosen elsewhere, while a tap changes it. */
@Composable
private fun Favourite(fish: TankFish, onClickLabel: String, changing: Boolean, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    Column(
        Modifier
            .size(86.dp, 72.dp)
            .clickable(interactions, indication = null, onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = catchDescription(fish.species, fish.catch) }
            .drawBehind {
                box(Pal.wood, 0, 6)
                notchedOutline(if (focused) Pal.navy else Pal.ink, 2)
                box(if (changing) Pal.yellow else Pal.white, 0, 0)
            }
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FittedFish(fish.species, FishBox.FAVOURITE, fish.catch.shiny, atBottom = true)
        Spacer(Modifier.height(4.dp))
        PixelText(lengthText(fish.catch.lengthMm), PixelType.style(TypeToken.S, lineHeight = 16), maxLines = 1)
    }
}

@Composable
private fun EmptyPlace(place: Int, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    Box(
        Modifier
            .size(86.dp, 72.dp)
            .clickable(interactions, indication = null, onClickLabel = "Pick a fish", role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Empty place ${place + 1}" }
            .drawBehind {
                notchedOutline(if (focused) Pal.navy else Pal.clay, 2)
                box(Pal.peach, 0, 0)
                drawRect(Pal.tan, size = Size(size.width, 4.dp.toPx()))
            }
            .padding(bottom = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        PixelText("+", PixelType.l.copy(color = Pal.brown), Modifier.clearAndSetSemantics {}, maxLines = 1)
    }
}
