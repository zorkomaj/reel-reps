package com.example.reel_reps.ui.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.core.sprite.SpriteLook
import com.example.reel_reps.ui.fish.FishBox
import com.example.reel_reps.ui.fish.FishSprite
import com.example.reel_reps.ui.history.WorkoutPlate
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.Chip
import com.example.reel_reps.ui.pixel.FittingText
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelHeaderButton
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelMap
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.insetFrame
import com.example.reel_reps.ui.pixel.noTapsAtFirst
import com.example.reel_reps.ui.records.ForwardArrow
import com.example.reel_reps.ui.records.LIST_BOTTOM
import com.example.reel_reps.ui.records.LIST_TOP
import com.example.reel_reps.ui.records.PLATE_SIDE
import com.example.reel_reps.ui.records.TitleBar
import com.example.reel_reps.ui.shell.ScreenFrame

/** What was done, met and caught in the workout just finished. */
@Composable
fun WorkoutSummaryScreen(
    vm: WorkoutSummaryViewModel,
    stripe: AwningStripe,
    onOpenFish: (speciesId: String) -> Unit,
    onBack: () -> Unit,
) = ScreenFrame(
    title = "Workout done",
    stripe = stripe,
    // Where Finish was a moment ago: the second tap of a double tap must not close the page unread.
    trailing = { Box(Modifier.noTapsAtFirst()) { PixelHeaderButton("Done", onBack) } },
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val shown = state ?: return@ScreenFrame
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = LIST_TOP.dp, bottom = LIST_BOTTOM.dp)) {
        when (shown) {
            SummaryUiState.Gone -> item(key = "gone") { GonePlate() }
            is SummaryUiState.Finished -> {
                item(key = "figures") { WorkoutPlate(shown.figures, content = { Lifted(shown.lifted) }) }
                val brought = shown.brought ?: return@LazyColumn
                if (!brought.hasCasts) return@LazyColumn
                item(key = "bests") { BestsPlate(brought) }
                item(key = "caught") { CaughtPlate(brought, onOpenFish) }
                if (brought.weeks.isNotEmpty()) item(key = "weeks") { WeeksPlate(brought.weeks) }
            }
        }
    }
}

@Composable
private fun GonePlate() = Plate {
    Column(Modifier.padding(16.dp)) {
        PixelText("This workout is no longer here", PixelType.m)
        PixelText("It was deleted, or a restored backup does not have it.", PixelType.s.copy(color = Pal.brown))
    }
}

/** The room that a [WorkoutPlate] leaves below its figures. */
private const val BELOW_FIGURES = 8

/** Below the figures, one line for each exercise. The last one ends where the plate does. */
@Composable
private fun Lifted(rows: List<LiftedRow>) {
    if (rows.isEmpty()) return
    val reachDown = Modifier.layout { measurable, constraints ->
        val rowsBelow = measurable.measure(constraints)
        layout(rowsBelow.width, rowsBelow.height - BELOW_FIGURES.dp.roundToPx()) { rowsBelow.place(0, 0) }
    }
    Column(reachDown.padding(top = 8.dp)) {
        rows.forEach { row ->
            Line(Pal.sand)
            NamedValue(row.name, row.sets)
        }
    }
}

@Composable
private fun BestsPlate(brought: Brought) = Plate {
    PlateTitle("Your bests")
    val records = brought.records
    val beaten = brought.beaten
    if (records.isNotEmpty()) Bests("New record", records, Pal.amber, PixelIcons.icon(Icon.cupS))
    if (records.isNotEmpty() && beaten.isNotEmpty()) Line(Pal.ink)
    if (beaten.isNotEmpty()) Bests("Beat your best", beaten, Pal.leaf, PixelIcons.icon(Icon.fishS))
    val none = records.isEmpty() && beaten.isEmpty()
    if (!none && brought.matched > 0) Line(Pal.ink)
    if (none || brought.matched > 0) PlateNote(matchedText(brought.matched))
}

/** In the colours that the set table gives these sets. */
@Composable
private fun Bests(title: String, rows: List<BestRow>, ground: Color, icon: PixelMap) {
    Row(
        Modifier.fillMaxWidth().height(24.dp).background(Pal.sand).padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelSprite(icon, scale = 1)
        PixelText(title, PixelType.s, Modifier.weight(1f), maxLines = 1)
        PixelText("× ${rows.size}", PixelType.s, maxLines = 1)
    }
    rows.forEach { row ->
        Line(Pal.ink)
        NamedValue(row.exercise, row.value, Modifier.background(ground))
    }
}

@Composable
private fun CaughtPlate(brought: Brought, onOpenFish: (speciesId: String) -> Unit) = Plate {
    PlateTitle("Caught", count = brought.catches.size)
    brought.catches.forEachIndexed { index, row ->
        if (index > 0) Line(Pal.peach)
        Catch(row, onOpen = { onOpenFish(row.species.id) })
    }
    if (brought.catchNote != null) {
        if (brought.catches.isNotEmpty()) Line(Pal.peach)
        PlateNote(brought.catchNote)
    }
}

/** A creel cell, UI spec 2.12, as large as a favourite, with what is worth knowing beside it. */
@Composable
private fun Catch(row: CatchRow, onOpen: () -> Unit) = Row(
    Modifier
        .fillMaxWidth()
        .clickable(
            interactionSource = null,
            indication = null,
            onClickLabel = "Open fish page",
            role = Role.Button,
            onClick = onOpen,
        )
        .padding(horizontal = 10.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Box(
        Modifier.size(88.dp, 52.dp).drawBehind {
            drawRect(Pal.sand)
            insetFrame(Pal.clay, 2)
        },
        contentAlignment = Alignment.Center,
    ) {
        FishSprite(row.species, FishBox.FAVOURITE, SpriteLook(shiny = row.shiny))
    }
    Column(Modifier.weight(1f)) {
        FittingText(listOf(PixelType.m, PixelType.s).map { row.species.name to it })
        Row(
            Modifier.padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelText(row.length, PixelType.s.copy(color = Pal.brown), maxLines = 1)
            if (row.isNew) Chip("New", ground = Pal.yellow)
            if (row.shiny) Chip("Shiny", ground = Pal.yellow)
            if (row.trophy) Chip("Trophy", ground = Pal.yellow)
        }
    }
    ForwardArrow(Pal.brown)
}

@Composable
private fun WeeksPlate(rows: List<WeeksRow>) = Plate {
    PlateTitle("Weeks kept up")
    rows.forEachIndexed { index, row ->
        if (index > 0) Line(Pal.peach)
        NamedValue("${row.water.title} · ${row.water.feeder}", weeksText(row.weeks))
    }
}

@Composable
private fun Plate(content: @Composable () -> Unit) = Box(
    Modifier.artColumn().padding(start = PLATE_SIDE.dp, end = PLATE_SIDE.dp, bottom = 20.dp),
) {
    PixelPanel(Modifier.fillMaxWidth()) { Column { content() } }
}

@Composable
private fun PlateTitle(title: String, count: Int = 0) = Box(Modifier.semantics(mergeDescendants = true) { heading() }) {
    TitleBar(title) {
        if (count > 0) PixelText("$count", PixelType.s.copy(color = Pal.sand), maxLines = 1)
    }
}

@Composable
private fun PlateNote(text: String) =
    PixelText(text, PixelType.s.copy(color = Pal.brown), Modifier.padding(horizontal = 10.dp, vertical = 8.dp))

@Composable
private fun NamedValue(name: String, value: String, modifier: Modifier = Modifier) = Row(
    Modifier.fillMaxWidth().then(modifier).heightIn(min = 36.dp).padding(horizontal = 10.dp, vertical = 4.dp).semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    PixelText(name, PixelType.s, Modifier.weight(1f))
    PixelText(value, PixelType.m, maxLines = 1)
}

@Composable
private fun Line(color: Color) = Spacer(Modifier.fillMaxWidth().height(2.dp).background(color))
