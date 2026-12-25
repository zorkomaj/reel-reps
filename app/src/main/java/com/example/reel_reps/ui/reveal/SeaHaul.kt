package com.example.reel_reps.ui.reveal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.sprite.SpriteLook
import com.example.reel_reps.data.game.RevealedFish
import com.example.reel_reps.ui.fish.FishBox
import com.example.reel_reps.ui.fish.FishImages
import com.example.reel_reps.ui.fish.FishSprite
import com.example.reel_reps.ui.pixel.ButtonVariant
import com.example.reel_reps.ui.pixel.ClearFocusBehind
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.OverlayGround
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelOverlay
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.TapGate
import com.example.reel_reps.ui.pixel.TypeToken
import com.example.reel_reps.ui.pixel.box
import com.example.reel_reps.ui.pixel.insetFrame
import com.example.reel_reps.ui.pixel.look
import com.example.reel_reps.ui.pixel.noTapsWhileShut
import com.example.reel_reps.ui.pixel.notchedOutline
import com.example.reel_reps.ui.shell.LocalRevealHold

private const val BANNER = "From the sea"

/** The banner comes down once the panel is there. */
private const val BANNER_MS = 250
private const val END_MS = BANNER_MS + 300

private const val COLUMNS = 3
private const val CELL_WIDTH = 104
private const val CELL_GAP = 14

/** Shows all catches from steps that were not seen yet, in one panel. */
@Composable
fun SeaHaul(container: AppContainer) {
    val vm: RevealViewModel = viewModel(factory = RevealViewModel.factory(container))
    val next by vm.next.collectAsStateWithLifecycle()
    val fish = (next as? Reveal.OfHaul)?.fish ?: return
    if (LocalRevealHold.current.held) return
    val played = rememberPlayed(END_MS)
    PixelOverlay(holdsReveals = false) { HaulPanel(fish, played, onClose = { vm.close(fish) }) }
}

@Composable
private fun HaulPanel(fish: List<RevealedFish>, played: MutableIntState, onClose: () -> Unit) {
    val panelY by remember(played) { derivedStateOf { RevealTimeline.panelY(played.intValue) } }
    val bannerY by remember(played) { derivedStateOf { RevealTimeline.bannerY(played.intValue, BANNER_MS) } }
    val gate = remember { TapGate() }
    Play(played, END_MS)
    ClearFocusBehind()
    OverlayGround(BANNER, onBack = { gate.once(onClose) }, contentAlignment = Alignment.TopStart) {
        RevealPanel(BANNER, panelY, bannerY) {
            // The banner reaches 30 units into the panel.
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 40.dp, end = 16.dp, bottom = 20.dp)) {
                PixelText(haulTitle(fish.size), PixelType.l, Modifier.semantics { heading() }, maxLines = 1)
                PixelText(haulNote(fish.size), PixelType.s.copy(color = Pal.brown), Modifier.padding(top = 4.dp))
                Column(
                    Modifier
                        .padding(top = 12.dp)
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        // For the outlines and shadows of the first and the last row.
                        .padding(top = 2.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(CELL_GAP.dp),
                ) {
                    for (row in fish.chunked(COLUMNS)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP.dp)) {
                            for (one in row) key(one.catch.id) { HaulCell(one) }
                        }
                    }
                }
                PixelButton(
                    "Take them in",
                    onClick = { gate.once(onClose) },
                    Modifier.padding(top = 16.dp).fillMaxWidth().noTapsWhileShut(gate),
                    ButtonVariant.Go,
                )
            }
        }
    }
}

/** Framed in its rarity like a tile of the journal, with the length below like a favourite. */
@Composable
private fun HaulCell(fish: RevealedFish) {
    val frame = fish.species.rarity.look.frame
    val look = SpriteLook(shiny = fish.catch.shiny)
    // Tried here first, because FishSprite has no answer to an animal that cannot be drawn. It finds the drawing kept.
    val canBeDrawn by produceState(false, fish.species, look) {
        value = orNull("draw ${fish.species.id}") { FishImages.fit(fish.species, FishBox.FAVOURITE, look) } != null
    }
    Box(
        Modifier
            .size(CELL_WIDTH.dp, 88.dp)
            .clearAndSetSemantics { contentDescription = haulFishText(fish) }
            .drawBehind {
                box(Pal.wood, 0, 6)
                notchedOutline(Pal.ink, 2)
                box(Pal.white, 0, 0)
                insetFrame(frame, 4)
            },
    ) {
        if (canBeDrawn) {
            FishSprite(fish.species, FishBox.FAVOURITE, look, Modifier.align(Alignment.TopCenter).padding(top = 22.dp))
        }
        if (fish.isNew) {
            Box(Modifier.height(20.dp).background(Pal.yellow).padding(start = 7.dp, end = 6.dp)) {
                PixelText("New", PixelType.s, maxLines = 1)
            }
        }
        if (fish.catch.shiny) {
            PixelSprite(PixelIcons.icon(Icon.starS), scale = 2, Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp))
        }
        PixelText(
            "${lengthNumber(fish.catch.lengthMm)} cm",
            PixelType.style(TypeToken.S, lineHeight = 16),
            Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
            maxLines = 1,
        )
    }
}
