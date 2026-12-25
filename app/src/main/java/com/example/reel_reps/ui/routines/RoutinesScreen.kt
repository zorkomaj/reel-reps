package com.example.reel_reps.ui.routines

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.data.RoutineRepository
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.FormLabel
import com.example.reel_reps.ui.pixel.FormProblem
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelDialog
import com.example.reel_reps.ui.pixel.PixelForm
import com.example.reel_reps.ui.pixel.PixelIconButton
import com.example.reel_reps.ui.pixel.PixelMenu
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelTextField
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.shell.SubPageList

private enum class Ask { WHAT, NAME, DELETE }

/** Every routine on a plate. [onOpen] is given null for a new one. */
@Composable
fun RoutinesScreen(vm: RoutinesViewModel, stripe: AwningStripe, onOpen: (Long?) -> Unit, onBack: () -> Unit) {
    val cards by vm.cards.collectAsStateWithLifecycle()
    var asked by remember { mutableStateOf<Pair<RoutineCard, Ask>?>(null) }

    SubPageList("Routines", stripe, onBack) {
        val shown = cards ?: return@SubPageList
        item(key = "new") { PixelButton("+ New routine", { onOpen(null) }, onPage) }
        if (shown.isEmpty()) item(key = "none") { NoRoutines() }
        itemsIndexed(shown, key = { _, card -> card.id }) { index, card ->
            RoutinePlate(
                card = card,
                isFirst = index == 0,
                isLast = index == shown.lastIndex,
                onOpen = { onOpen(card.id) },
                onMove = { up -> vm.move(card.id, up) },
                onMore = { asked = card to Ask.WHAT },
            )
        }
    }
    asked?.let { (card, ask) ->
        val close = { asked = null }
        when (ask) {
            Ask.WHAT -> PixelMenu(
                title = card.name,
                options = listOf(
                    "Rename" to { asked = card to Ask.NAME },
                    "Duplicate" to {
                        // A second tap can come before the menu is gone.
                        if (asked != null) vm.duplicate(card.id)
                        close()
                    },
                    "Delete" to { asked = card to Ask.DELETE },
                ),
                dismissText = "Close",
                onDismiss = close,
            )
            Ask.NAME -> RenameDialog(card.name, onDismiss = close) {
                vm.rename(card.id, it)
                close()
            }
            Ask.DELETE -> PixelDialog(
                title = "Delete routine?",
                message = "${card.name} is deleted. Workouts done with it stay in your history.",
                confirmText = "Delete",
                onConfirm = {
                    vm.delete(card.id)
                    close()
                },
                dismissText = "Keep",
                onDismiss = close,
            )
        }
    }
}

private val onPage: Modifier
    @Composable get() = Modifier.artColumn().padding(horizontal = 16.dp)

@Composable
private fun RoutinePlate(
    card: RoutineCard,
    isFirst: Boolean,
    isLast: Boolean,
    onOpen: () -> Unit,
    onMove: (up: Boolean) -> Unit,
    onMore: () -> Unit,
) = PixelPanel(onPage) {
    Column(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(null, null, onClickLabel = "Edit", role = Role.Button, onClick = onOpen)
                .padding(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 10.dp),
        ) {
            PixelText(card.name, PixelType.m)
            PixelText(contentText(card.exercises, card.sets), PixelType.s.copy(color = Pal.brown))
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PixelButton("Edit", onOpen, Modifier.weight(1f).semantics { contentDescription = "Edit ${card.name}" })
            PixelButton("More", onMore, Modifier.weight(1f).semantics { contentDescription = "More for ${card.name}" })
            PixelIconButton(Icon.up, "Move ${card.name} up", { onMove(true) }, enabled = !isFirst)
            PixelIconButton(Icon.down, "Move ${card.name} down", { onMove(false) }, enabled = !isLast)
        }
    }
}

/** `3 exercises · 9 sets`. */
internal fun contentText(exercises: Int, sets: Int): String = when (exercises) {
    0 -> "No exercises yet"
    1 -> "1 exercise · ${setsText(sets)}"
    else -> "$exercises exercises · ${setsText(sets)}"
}

internal fun setsText(sets: Int): String = if (sets == 1) "1 set" else "$sets sets"

@Composable
private fun NoRoutines() = PixelPanel(onPage) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        PixelText("No routines yet", PixelType.m)
        PixelText("A routine is a list of exercises to start a workout with.", PixelType.s.copy(color = Pal.brown))
    }
}

@Composable
private fun RenameDialog(name: String, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    val typed = remember { TextFieldState(name) }
    val nameField = remember { FocusRequester() }
    var refused by remember { mutableStateOf(false) }
    val problem = if (refused && typed.text.isBlank()) "Give it a name." else null
    PixelForm(
        title = "Rename routine",
        confirmText = "Rename",
        onConfirm = { if (typed.text.isBlank()) refused = true else onRename(typed.text.toString()) },
        onDismiss = onDismiss,
        typedIntoFirst = nameField,
    ) {
        FormLabel("Name")
        PixelTextField(typed, "Name", RoutineRepository.MAX_NAME_LENGTH, Modifier.focusRequester(nameField), problem = problem)
        FormProblem(problem)
    }
}
