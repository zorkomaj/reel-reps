package com.example.reel_reps.ui.records

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.PRESS_DEPTH
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.box
import com.example.reel_reps.ui.pixel.buttonFace
import com.example.reel_reps.ui.pixel.notchedOutline
import com.example.reel_reps.ui.shell.ScreenFrame

/** The filters in the mockup's order. Null is all of them. */
private val FILTERS = listOf(
    null, MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.LEGS, MuscleGroup.SHOULDERS, MuscleGroup.ARMS, MuscleGroup.CORE,
)

/** UI spec 3.8, with a switch in the awning between the records and the [history] of workouts. */
@Composable
fun RecordsScreen(
    vm: RecordsViewModel,
    onOpenExercise: (exerciseId: String) -> Unit,
    startWithHistory: Boolean = false,
    history: @Composable () -> Unit,
) {
    var showHistory by rememberSaveable { mutableStateOf(startWithHistory) }
    ScreenFrame(
        title = "Records",
        stripe = AwningStripe.Records,
        trailing = {
            Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SwitchButton("Records", selected = !showHistory) { showHistory = false }
                SwitchButton("History", selected = showHistory) { showHistory = true }
            }
        },
    ) {
        if (showHistory) history() else RecordList(vm, onOpenExercise)
    }
}

/** A header button that stays down, in the colours of a selected filter, while its side is shown. */
@Composable
private fun SwitchButton(text: String, selected: Boolean, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val shift = if (selected) PRESS_DEPTH else 0
    Box(
        Modifier
            .height(36.dp)
            .selectable(selected, interactions, indication = null, role = Role.RadioButton, onClick = onClick)
            .buttonFace(
                ground = if (selected) Pal.ink else Pal.white,
                highlight = if (selected) Pal.ink else Pal.white,
                underside = Pal.mist,
                sunk = selected,
                shift = shift,
                focused = focused,
            )
            .offset(y = shift.dp)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        PixelText(text, PixelType.s.copy(color = if (selected) Pal.yellow else Pal.ink), maxLines = 1)
    }
}

@Composable
private fun RecordList(vm: RecordsViewModel, onOpenExercise: (String) -> Unit) {
    val state = vm.state.collectAsStateWithLifecycle().value ?: return
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = LIST_TOP.dp, bottom = LIST_BOTTOM.dp)) {
        if (state.nothingLogged) {
            item { NothingLogged() }
            return@LazyColumn
        }
        item(key = "filters") { FilterStrip(state.filter, vm::show) }
        if (state.cards.isEmpty()) item { NoRecordsInGroup() }
        items(state.cards, key = { it.exerciseId }) { card -> CardPlate(card) { onOpenExercise(card.exerciseId) } }
    }
}

/** From one edge of the window to the other. It scrolls sideways. */
@Composable
private fun FilterStrip(current: MuscleGroup?, onSelect: (MuscleGroup?) -> Unit) {
    val metrics = LocalPixelMetrics.current
    val side = with(LocalDensity.current) { metrics.columnLeftPx.toDp() } + 16.dp
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = side),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (group in FILTERS) {
            val name = group?.name?.lowercase()?.replaceFirstChar(Char::uppercase) ?: "All"
            Filter(name, selected = group == current) { onSelect(group) }
        }
    }
}

/** UI spec 2.15. A touch counts over the strip's whole height. */
@Composable
private fun Filter(text: String, selected: Boolean, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    Box(
        Modifier
            .selectable(selected, interactions, indication = null, role = Role.RadioButton, onClick = onClick)
            .padding(top = 6.dp, bottom = 16.dp)
            .height(36.dp)
            .drawBehind {
                notchedOutline(if (focused) Pal.navy else Pal.ink, 2)
                box(if (selected) Pal.ink else Pal.tan, 0, 0)
                val strip = 4.dp.toPx()
                if (!selected) drawRect(Pal.clay, Offset(0f, size.height - strip), Size(size.width, strip))
            }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        PixelText(text, PixelType.s.copy(color = if (selected) Pal.yellow else Pal.ink), maxLines = 1)
    }
}

@Composable
private fun CardPlate(card: RecordCard, onClick: () -> Unit) = Box(
    Modifier.artColumn().padding(start = PLATE_SIDE.dp, end = PLATE_SIDE.dp, bottom = 20.dp),
) {
    PixelPanel(
        Modifier.fillMaxWidth().clickable(null, null, onClickLabel = "Show all records", role = Role.Button, onClick = onClick),
    ) {
        Column(Modifier.padding(bottom = 8.dp)) {
            TitleBar(card.name)
            Row(
                Modifier.padding(start = 10.dp, top = 8.dp, end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(Modifier.width(FIGURE_WIDTH.dp)) {
                    // Both may reach into the gap before the chart.
                    Headline(card.figure, maxWidth = FIGURE_WIDTH + 10)
                    PixelText(card.figureLabel, PixelType.s.copy(color = Pal.brown), Modifier.padding(top = 4.dp), maxLines = 1)
                }
                Trend(card.chart, card.since, Modifier.width((TrendArt.WIDTH * 2).dp))
            }
            Row(
                Modifier.padding(start = 10.dp, top = 8.dp, end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                card.heaviest?.let { Captioned(it.label, it.text, Modifier.weight(1f)) }
                Captioned("Best set", card.bestSet, Modifier.weight(1f))
            }
        }
    }
}

private const val FIGURE_WIDTH = 118

@Composable
private fun NoRecordsInGroup() = Box(Modifier.artColumn().padding(horizontal = PLATE_SIDE.dp)) {
    PixelPanel(Modifier.fillMaxWidth()) {
        PixelText("No records for this group yet", PixelType.s, Modifier.padding(16.dp))
    }
}
