package com.example.reel_reps.ui.journal

import android.os.Process
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.sprite.SpriteLook
import com.example.reel_reps.core.sprite.Tone
import com.example.reel_reps.ui.fish.FishBox
import com.example.reel_reps.ui.fish.FishImages
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.Chip
import com.example.reel_reps.ui.pixel.LargeStamp
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.LocalReducedMotion
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelGrid
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.RarityChip
import com.example.reel_reps.ui.pixel.Stamp
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.drawPixels
import com.example.reel_reps.ui.pixel.plate
import com.example.reel_reps.ui.pixel.toImageBitmap
import com.example.reel_reps.ui.shell.PAGE_BOTTOM
import com.example.reel_reps.ui.shell.PAGE_TOP
import com.example.reel_reps.ui.shell.SubPageFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** UI spec 4.1 and 4.7. */
private const val FRAME_MS = 83L
private const val STILL_SECONDS = 1.3

/** From this many characters on, a value is set small: UI spec 2.18. */
private const val LONG_VALUE = 24

/** UI spec 3.6. */
@Composable
fun FishPageScreen(
    vm: FishPageViewModel,
    stripe: AwningStripe,
    onBack: () -> Unit,
) = SubPageFrame("Fish page", stripe, onBack) {
    val answer = vm.state.collectAsStateWithLifecycle().value ?: return@SubPageFrame
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .artColumn()
            .padding(start = 16.dp, top = PAGE_TOP.dp, end = 16.dp, bottom = PAGE_BOTTOM.dp),
    ) {
        val page = answer.page
        if (page != null) {
            Page(page)
        } else {
            PixelPanel(Modifier.fillMaxWidth()) {
                PixelText("The journal does not know this animal", PixelType.s, Modifier.padding(16.dp))
            }
        }
    }
}

@Composable
private fun Page(page: FishPageUiState) {
    Stage(page)
    Row(Modifier.padding(top = 18.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelText(page.name, PixelType.l, Modifier.weight(1f).semantics { heading() })
        RarityChip(page.species.rarity, Modifier.padding(top = 4.dp))
    }
    PixelText(page.secondLine, PixelType.s.copy(color = Pal.brown), Modifier.padding(top = 4.dp))
    Row(Modifier.padding(top = 14.dp, bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LargeStamp(Stamp.CAUGHT, page.caughtStamp)
        LargeStamp(Stamp.SHINY, page.shinyStamp)
        LargeStamp(Stamp.TROPHY, page.trophyStamp)
    }
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            page.facts.forEachIndexed { index, fact ->
                if (index > 0) Spacer(Modifier.fillMaxWidth().height(2.dp).background(Pal.sand))
                FactRow(fact)
            }
        }
    }
    if (page.about != null) {
        PixelText(page.about, PixelType.s.copy(color = Pal.brown), Modifier.padding(top = 20.dp))
    }
}

/** UI spec 2.18. A value too wide for the row in its size is set small, on as many lines as it needs. */
@Composable
private fun FactRow(fact: Fact) = Row(
    Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {},
    // Half of the mockup's 12, which is a minimum: the letters are wider on some phones.
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    PixelText(fact.label, PixelType.s.copy(color = Pal.brown), maxLines = 1)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
        val style = if (fact.large) PixelType.l else PixelType.m
        val fits = fact.value.length < LONG_VALUE &&
            measurer.measure(fact.value, style, softWrap = false, maxLines = 1).size.width <= constraints.maxWidth
        if (fits) {
            PixelText(fact.value, style, maxLines = 1)
        } else {
            PixelText(fact.value, PixelType.s.copy(textAlign = TextAlign.End))
        }
    }
}

/** The animal in its water, or its shadow. Decorative: the name is right below it. */
@Composable
private fun Stage(page: FishPageUiState) {
    val pixelPx = PixelGrid.spritePx(FishBox.PAGE.scale, LocalPixelMetrics.current.artPx)
    val image by stageImage(page.species, page.caught, page.shiny)
    Box(
        Modifier
            .size((StageArt.WIDTH * 4).dp, (StageArt.HEIGHT * 4).dp)
            .plate()
            .drawBehind { drawPixels(image, IntOffset.Zero, pixelPx) },
    ) {
        Chip(page.number, Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 10.dp))
    }
}

/** Redrawn about 12 times a second while the page is visible, off the main thread. Once with reduced motion. */
@Composable
private fun stageImage(species: Species, caught: Boolean, shiny: Boolean): State<ImageBitmap> {
    val still = LocalReducedMotion.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    fun seconds() =
        if (still) STILL_SECONDS else (SystemClock.uptimeMillis() - Process.getStartUptimeMillis()) / 1_000.0
    val empty = remember { StageArt.frame(animal = null, shiny = false, seconds()).toImageBitmap() }
    return produceState(empty, species, caught, shiny, still, lifecycle) {
        val look = if (caught) SpriteLook(shiny = shiny) else SpriteLook(silhouette = Tone.navy)
        val animal = FishImages.fitOrNull(species, FishBox.PAGE, look)
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            do {
                value = withContext(Dispatchers.Default) { StageArt.frame(animal, shiny, seconds()).toImageBitmap() }
                delay(FRAME_MS)
            } while (!still)
        }
    }
}
