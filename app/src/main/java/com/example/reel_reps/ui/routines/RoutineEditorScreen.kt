package com.example.reel_reps.ui.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.data.RoutineRepository
import com.example.reel_reps.ui.exercises.GroupThumbnail
import com.example.reel_reps.ui.exercises.label
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelIconButton
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelTextField
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.shell.SubPageList

/** A routine's name and its exercises in their order. There is no Save: every change is saved. */
@Composable
fun RoutineEditorScreen(
    vm: RoutineEditorViewModel,
    stripe: AwningStripe,
    onAddExercise: () -> Unit,
    onBack: () -> Unit,
) {
    val items by vm.items.collectAsStateWithLifecycle()
    SubPageList(if (vm.isNew) "New routine" else "Edit routine", stripe, onBack) {
        val shown = items ?: return@SubPageList
        item(key = "name") {
            Column(Modifier.artColumn().padding(horizontal = 16.dp)) {
                PixelText("Name", PixelType.s.copy(color = Pal.brown), Modifier.padding(bottom = 4.dp))
                PixelTextField(vm.name, "Name", RoutineRepository.MAX_NAME_LENGTH, placeholder = "Push day")
            }
        }
        itemsIndexed(shown, key = { _, item -> item.key }) { index, item ->
            RoutineItemPlate(
                item = item,
                isFirst = index == 0,
                isLast = index == shown.lastIndex,
                onSets = { by -> vm.changeSets(item.key, by) },
                onMove = { up -> vm.move(item.key, up) },
                onRemove = { vm.remove(item.key) },
            )
        }
        item(key = "add") {
            PixelButton("+ Add exercise", onAddExercise, Modifier.artColumn().padding(horizontal = 16.dp))
        }
    }
}

@Composable
private fun RoutineItemPlate(
    item: RoutineItem,
    isFirst: Boolean,
    isLast: Boolean,
    onSets: (by: Int) -> Unit,
    onMove: (up: Boolean) -> Unit,
    onRemove: () -> Unit,
) = PixelPanel(Modifier.artColumn().padding(horizontal = 16.dp)) {
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            GroupThumbnail(item.group)
            Column(Modifier.weight(1f)) {
                PixelText(item.name, PixelType.m)
                PixelText(item.group.label, PixelType.s.copy(color = Pal.brown))
            }
        }
        Row(
            Modifier.padding(start = 4.dp, top = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepButton("−", "One set less of ${item.name}", enabled = item.sets > MIN_SETS) { onSets(-1) }
            Box(Modifier.width(66.dp), contentAlignment = Alignment.Center) {
                PixelText(setsText(item.sets), PixelType.s, maxLines = 1)
            }
            StepButton("+", "One set more of ${item.name}", enabled = item.sets < MAX_SETS) { onSets(1) }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PixelIconButton(Icon.up, "Move ${item.name} up", { onMove(true) }, enabled = !isFirst)
                PixelIconButton(Icon.down, "Move ${item.name} down", { onMove(false) }, enabled = !isLast)
                PixelIconButton(Icon.cross, "Remove ${item.name}", onRemove)
            }
        }
    }
}

@Composable
private fun StepButton(sign: String, description: String, enabled: Boolean, onClick: () -> Unit) = PixelButton(
    text = sign,
    onClick = onClick,
    modifier = Modifier.size(44.dp, 48.dp).semantics { contentDescription = description },
    enabled = enabled,
    sidePadding = 0.dp,
)
