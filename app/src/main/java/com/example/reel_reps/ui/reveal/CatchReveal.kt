package com.example.reel_reps.ui.reveal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.game.RevealedFish
import com.example.reel_reps.ui.pixel.ButtonVariant
import com.example.reel_reps.ui.pixel.Chip
import com.example.reel_reps.ui.pixel.ClearFocusBehind
import com.example.reel_reps.ui.pixel.FittingText
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.LocalReducedMotion
import com.example.reel_reps.ui.pixel.OverlayGround
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelGrid
import com.example.reel_reps.ui.pixel.PixelOverlay
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.RarityChip
import com.example.reel_reps.ui.pixel.TapGate
import com.example.reel_reps.ui.pixel.TypeToken
import com.example.reel_reps.ui.pixel.drawPixels
import com.example.reel_reps.ui.pixel.look
import com.example.reel_reps.ui.pixel.noTapsWhileShut
import com.example.reel_reps.ui.pixel.toImageBitmap
import com.example.reel_reps.ui.shell.LocalRevealHold

/** A tap this soon was meant for the screen that was there before, and skips nothing. */
private const val DEAF_MS = 350

/** The width of a digit's box in the font's ems: UI spec 1.5. */
private const val DIGIT_EM = 0.43f

/** UI spec 3.4: shows the oldest set catch that was not seen yet, over whichever screen is showing. */
@Composable
fun CatchReveal(container: AppContainer) {
    val vm: RevealViewModel = viewModel(factory = RevealViewModel.factory(container))
    val next by vm.next.collectAsStateWithLifecycle()
    val fish = (next as? Reveal.OfCatch)?.fish ?: return
    if (LocalRevealHold.current.held) return
    key(fish.catch.id) {
        val played = rememberPlayed(RevealTimeline.END_MS)
        PixelOverlay(holdsReveals = false) { CatchPanel(fish, played, onClose = { vm.close(listOf(fish)) }) }
    }
}

@Composable
private fun CatchPanel(fish: RevealedFish, played: MutableIntState, onClose: () -> Unit) {
    val moment by remember(played) { derivedStateOf { RevealTimeline.at(played.intValue) } }
    // Null until that was tried. If it fails, the rest is shown without a picture.
    val drawn by produceState<Drawn?>(null, fish.species, fish.catch.shiny) {
        value = Drawn(orNull("draw ${fish.species.id}") { CatchDrawings.of(fish.species, fish.catch.shiny) })
    }
    // With reduced motion the button is there at once, as it is after a skip.
    val still = LocalReducedMotion.current
    var skipped by remember { mutableStateOf(still) }
    // The tap that skips must not close as well when it turns out to be a double tap.
    val gate = remember(moment.button) { TapGate(openAtFirst = moment.button && !skipped) }

    fun skip() {
        if (played.intValue !in DEAF_MS until RevealTimeline.BUTTON_MS) return
        skipped = true
        played.intValue = RevealTimeline.END_MS
    }

    Play(played, RevealTimeline.END_MS, ready = drawn != null)
    ClearFocusBehind()
    val banner = bannerText(fish)
    OverlayGround(
        title = "$banner ${fish.species.name}",
        onBack = { if (moment.button) gate.once(onClose) else skip() },
        contentAlignment = Alignment.TopStart,
        onTap = ::skip,
    ) {
        RevealPanel(banner, moment.panelY, moment.bannerY) {
            Column {
                Stage(fish, moment.stage, drawn?.drawings)
                Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 20.dp)) {
                    Names(fish, Modifier.shownIf(moment.name))
                    LengthRow(fish, played, Modifier.padding(top = 12.dp).shownIf(moment.length))
                    FlowRow(
                        Modifier.padding(top = 14.dp).shownIf(moment.button),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        for (chip in chips(fish)) ResultChip(chip)
                    }
                    KeepLifting(moment.button, gate, onClose)
                }
            }
        }
    }
}

@Composable
private fun KeepLifting(shown: Boolean, gate: TapGate, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    // Only a keyboard gets to see this: in touch mode a button takes no focus.
    LaunchedEffect(shown) { if (shown) focus.requestFocus() }
    PixelButton(
        "Keep lifting",
        onClick = { gate.once(onClose) },
        Modifier
            .padding(top = 18.dp)
            .fillMaxWidth()
            .shownIf(shown)
            .then(if (shown) Modifier.noTapsWhileShut(gate) else Modifier)
            .focusRequester(focus),
        ButtonVariant.Go,
        // Until it is there, a tap in its place skips like any other.
        enabled = shown,
    )
}

/** 372 × 240 with the line at its bottom, which covers the last row of the art. */
@Composable
private fun Stage(fish: RevealedFish, step: StageStep, drawings: CatchDrawings?) {
    val seconds by artSeconds()
    val look = fish.species.rarity.look
    val shiny = fish.catch.shiny
    val pixelPx = PixelGrid.spritePx(4, LocalPixelMetrics.current.artPx)
    val image = remember(step, drawings, look, shiny, seconds) {
        CatchStageArt.paint(step, drawings, shiny, look.rayA, look.rayB, seconds).toImageBitmap()
    }
    Spacer(
        Modifier
            .size((CatchStageArt.WIDTH * 4).dp, (CatchStageArt.HEIGHT * 4).dp)
            .drawBehind {
                drawPixels(image, IntOffset.Zero, pixelPx)
                val line = 4.dp.toPx()
                drawRect(Pal.ink, Offset(0f, size.height - line), Size(size.width, line))
            },
    )
}

@Composable
private fun Names(fish: RevealedFish, modifier: Modifier) = Column(modifier) {
    val name = fish.species.name
    FittingText(
        listOf(name to PixelType.l, name to PixelType.m, name to PixelType.s),
        Modifier.fillMaxWidth().height(32.dp).semantics { heading() },
    )
    PixelText(
        secondName(fish.species),
        PixelType.s.copy(color = Pal.brown),
        Modifier.padding(top = 4.dp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun LengthRow(fish: RevealedFish, played: MutableIntState, modifier: Modifier) = Row(
    modifier.fillMaxWidth().height(58.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
) {
    CountedLength(fish.catch.lengthMm, played)
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RarityChip(fish.species.rarity)
        ResultChip(resultChip(fish))
    }
}

@Composable
private fun ResultChip(chip: ChipText) = Chip(chip.text, ground = if (chip.news) Pal.yellow else Pal.sand)

/** Every digit has a box of its own, so that the unit stays where it is while the number counts. */
@Composable
private fun CountedLength(lengthMm: Int, played: MutableIntState) {
    val number by remember(lengthMm, played) { derivedStateOf { RevealTimeline.countedLength(lengthMm, played.intValue) } }
    val largest = PixelType.xxl
    // Four digits as large as that would leave no room for the chips.
    val style = if (lengthNumber(lengthMm).length > 3) PixelType.style(TypeToken.XL, lineHeight = 52) else largest
    val unit = PixelType.style(TypeToken.L, lineHeight = 52)
    // All on the base line of the largest.
    val baseline = PixelType.baselineUnits(largest)
    val numberDrop = (baseline - PixelType.baselineUnits(style)).dp
    val unitDrop = (baseline - PixelType.baselineUnits(unit)).dp
    val spoken = "${lengthNumber(lengthMm)} cm"
    Row(
        Modifier
            .height(48.dp)
            // The line is higher than its box, and text cuts itself off where its constraints end.
            .wrapContentHeight(Alignment.Top, unbounded = true)
            .clearAndSetSemantics { text = AnnotatedString(spoken) },
    ) {
        for (char in number) {
            if (char.isDigit()) {
                Box(Modifier.width((DIGIT_EM * style.fontSize.value).dp), Alignment.TopCenter) {
                    PixelText("$char", style, Modifier.offset(y = numberDrop), maxLines = 1)
                }
            } else {
                PixelText("$char", style, Modifier.offset(y = numberDrop), maxLines = 1)
            }
        }
        PixelText(" cm", unit, Modifier.offset(y = unitDrop), maxLines = 1)
    }
}
