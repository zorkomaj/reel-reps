package com.example.reel_reps.ui.journal

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.sprite.SpriteLook
import com.example.reel_reps.core.sprite.Tone
import com.example.reel_reps.data.game.JournalSlot
import com.example.reel_reps.ui.fish.FishBox
import com.example.reel_reps.ui.fish.FishImages
import com.example.reel_reps.ui.fish.FishSprite
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.ProgressBar
import com.example.reel_reps.ui.pixel.RarityLook
import com.example.reel_reps.ui.pixel.SmallStamps
import com.example.reel_reps.ui.pixel.TypeToken
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.box
import com.example.reel_reps.ui.pixel.insetFrame
import com.example.reel_reps.ui.pixel.look
import com.example.reel_reps.ui.pixel.notchedOutline
import com.example.reel_reps.ui.pixel.plate
import com.example.reel_reps.ui.shell.PAGE_BOTTOM
import com.example.reel_reps.ui.shell.PAGE_TOP
import com.example.reel_reps.ui.shell.ScreenFrame

private const val TABS_IN_A_ROW = 4
private const val TILES_IN_A_ROW = 3

/** UI spec 3.5. [onOpenFish] is given the id of a species. */
@Composable
fun JournalScreen(vm: JournalViewModel, onOpenFish: (speciesId: String) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    ScreenFrame("Journal", AwningStripe.Journal, trailing = { state?.let { Collected(it.collected) } }) {
        val journal = state ?: return@ScreenFrame
        DrawAhead(journal.slots)
        val rows = remember(journal.slots) { journal.slots.chunked(TILES_IN_A_ROW) }
        LazyColumn(
            Modifier.fillMaxSize(),
            // Remembered only once there is something to scroll, or the place would be lost on the way back.
            state = rememberLazyListState(),
            contentPadding = PaddingValues(top = PAGE_TOP.dp, bottom = PAGE_BOTTOM.dp),
        ) {
            item(key = "tabs", contentType = "tabs") { Tabs(journal, vm::show) }
            item(key = "water", contentType = "water") { WaterPlate(journal) }
            items(rows, key = { it.first().species.no }, contentType = { "tiles" }) { row ->
                Row(
                    Modifier.artColumn().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for (slot in row) Tile(slot) { onOpenFish(slot.species.id) }
                }
            }
        }
    }
}

private val JournalSlot.look: SpriteLook
    get() = if (caught) SpriteLook(shiny = shiny) else SpriteLook(silhouette = Tone.wood)

/** Draws the whole water once, off the main thread, so that tiles are ready when they scroll in. */
@Composable
private fun DrawAhead(slots: List<JournalSlot>) = LaunchedEffect(slots) {
    for (slot in slots) FishImages.fitOrNull(slot.species, FishBox.JOURNAL, slot.look)
}

/** The plate at the right of the awning: UI spec 2.2. */
@Composable
private fun Collected(text: String) = Row(
    Modifier.height(36.dp).plate().padding(horizontal = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    PixelSprite(PixelIcons.icon(Icon.fishS), scale = 2)
    PixelText(text, PixelType.s, maxLines = 1)
}

@Composable
private fun Tabs(journal: JournalUiState, onShow: (Water) -> Unit) = Column(
    Modifier.artColumn().selectableGroup().padding(start = 14.dp, end = 14.dp, bottom = 16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    for (row in journal.tabs.chunked(TABS_IN_A_ROW)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (tab in row) Tab(tab, selected = tab.water == journal.water) { onShow(tab.water) }
        }
    }
}

/** UI spec 2.14. A choice within the screen, like the filters of Records: only destinations are tabs. */
@Composable
private fun Tab(tab: JournalTab, selected: Boolean, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    Column(
        Modifier
            .size(90.dp, 48.dp)
            .selectable(selected, interactions, indication = null, role = Role.RadioButton, onClick = onClick)
            .drawBehind {
                notchedOutline(if (focused) Pal.navy else Pal.ink, 2)
                drawRect(if (selected) Pal.pine else Pal.tan)
                val strip = 4.dp.toPx()
                val top = if (selected) 0f else size.height - strip
                drawRect(if (selected) Pal.ink else Pal.clay, Offset(0f, top), Size(size.width, strip))
            },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val style = PixelType.style(TypeToken.S, 18).copy(color = if (selected) Pal.white else Pal.ink)
        PixelText(tab.name, style, maxLines = 1)
        PixelText(tab.feeder, style, maxLines = 1)
    }
}

@Composable
private fun WaterPlate(journal: JournalUiState) = Box(
    Modifier.artColumn().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
) {
    PixelPanel(Modifier.fillMaxWidth().height(90.dp)) {
        Column(Modifier.padding(start = 12.dp, top = 8.dp, end = 12.dp)) {
            Row(
                Modifier.fillMaxWidth().height(48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    PixelText(journal.title, PixelType.m, Modifier.semantics { heading() }, maxLines = 1)
                    PixelText(journal.subtitle, PixelType.s.copy(color = Pal.brown), maxLines = 1)
                }
                Row(Modifier.semantics(mergeDescendants = true) {}) {
                    val large = PixelType.xl
                    val small = PixelType.l
                    val drop = PixelType.baselineUnits(large) - PixelType.baselineUnits(small)
                    PixelText("${journal.caught}", large, maxLines = 1)
                    PixelText(" / ${journal.total}", small, Modifier.offset(y = drop.dp), maxLines = 1)
                }
            }
            ProgressBar(journal.progress, Modifier.padding(top = 10.dp).fillMaxWidth())
        }
    }
}

/** UI spec 2.16. */
@Composable
private fun Tile(slot: JournalSlot, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val rarity = slot.species.rarity.look
    val description = slotDescription(slot)
    Box(
        Modifier
            .size(120.dp, 112.dp)
            .clickable(interactions, indication = null, onClickLabel = "Open its page", role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .drawBehind { if (slot.caught) caughtTile(rarity, focused) else emptyTile(focused) },
    ) {
        Box(Modifier.padding(top = 18.dp).size(120.dp, 66.dp), contentAlignment = Alignment.Center) {
            FishSprite(slot.species, FishBox.JOURNAL, slot.look)
        }
        PixelText(
            slotNumber(slot.species.no),
            PixelType.s.copy(color = if (slot.caught) rarity.number else Pal.ink),
            Modifier
                .clearAndSetSemantics {}
                .then(
                    if (slot.caught) Modifier.drawBehind { drawRect(rarity.frame) } else Modifier.offset(2.dp, 4.dp),
                )
                .padding(start = 7.dp, end = 6.dp),
            maxLines = 1,
        )
        Pips(slot.species.rarity.ordinal + 1, slot, Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp))
        SmallStamps(
            slot.caught,
            slot.shiny,
            slot.trophy,
            Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
        )
    }
}

private fun DrawScope.caughtTile(rarity: RarityLook, focused: Boolean) {
    box(Pal.wood, 0, 6)
    notchedOutline(if (focused) Pal.navy else Pal.ink, 2)
    drawRect(Pal.white)
    insetFrame(rarity.frame, 4)
}

private fun DrawScope.emptyTile(focused: Boolean) {
    notchedOutline(if (focused) Pal.navy else Pal.clay, 2)
    drawRect(Pal.peach)
    drawRect(Pal.tan, size = Size(size.width, 4.dp.toPx()))
}

/** One bar for each step of rarity. */
@Composable
private fun Pips(count: Int, slot: JournalSlot, modifier: Modifier) {
    val color = if (slot.caught) slot.species.rarity.look.frame else Pal.wood
    Box(
        modifier.size((count * 6 - 2).dp, 8.dp).drawBehind {
            for (i in 0 until count) drawRect(color, Offset((i * 6).dp.toPx(), 0f), Size(4.dp.toPx(), size.height))
        },
    )
}
