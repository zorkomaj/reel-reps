package com.example.reel_reps.ui.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.data.db.ExerciseChoice
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.FilterStrip
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelIconButton
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelTextField
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.shell.PAGE_BOTTOM
import com.example.reel_reps.ui.shell.PAGE_TOP
import com.example.reel_reps.ui.shell.SubPageFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private val GROUP_FILTERS: List<Pair<MuscleGroup?, String>> =
    listOf(null to "All") + MuscleGroup.entries.map { it to it.label }

/**
 * The exercise library with its search. An exercise that is tapped, or newly made, is [onPicked].
 * Without [canCreate] nothing can be made here.
 */
@Composable
fun ExercisePickerScreen(
    vm: ExercisePickerViewModel,
    title: String,
    stripe: AwningStripe,
    onPicked: (String) -> Unit,
    onBack: () -> Unit,
    canCreate: Boolean = true,
) {
    val group by vm.group.collectAsStateWithLifecycle()
    val found by vm.found.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }

    SubPageFrame(title, stripe, onBack) {
        Column(Modifier.fillMaxSize()) {
            SearchRow(vm.query)
            // With the spec's 6 the touch areas of the filters and the search field would overlap.
            FilterStrip(GROUP_FILTERS, group, vm::show, above = 12.dp)
            found?.let { FoundList(it, onNew = { creating = true }.takeIf { canCreate }, onPicked, Modifier.weight(1f)) }
        }
    }
    if (creating) {
        NewExerciseDialog(
            initialName = found?.takeIf { it.nothing }?.query.orEmpty(),
            initialGroup = group,
            problemWith = vm::problemWith,
            onCreate = { name, itsGroup, kind ->
                // A second tap can come before the dialog is gone.
                if (creating) {
                    creating = false
                    // Navigation needs the main thread; the write queue answers from another one.
                    scope.launch(Dispatchers.Main) { onPicked(vm.create(name, itsGroup, kind)) }
                }
            },
            onDismiss = { creating = false },
        )
    }
}

@Composable
private fun SearchRow(query: TextFieldState) = Row(
    Modifier.artColumn().padding(start = 16.dp, top = PAGE_TOP.dp, end = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    PixelTextField(
        state = query,
        label = "Search exercises",
        maxLength = MAX_EXERCISE_NAME_LENGTH,
        modifier = Modifier.weight(1f),
        placeholder = "Search exercises",
        icon = Icon.glass,
        imeAction = ImeAction.Search,
    )
    if (query.text.isNotEmpty()) PixelIconButton(Icon.cross, "Clear search", onClick = { query.clearText() })
}

@Composable
private fun FoundList(found: FoundExercises, onNew: (() -> Unit)?, onPicked: (String) -> Unit, modifier: Modifier) {
    val list = rememberLazyListState()
    // A new search starts at its best answers, however far the last one was scrolled.
    LaunchedEffect(found.query, found.group) { list.scrollToItem(0) }
    LazyColumn(modifier.fillMaxWidth(), list, PaddingValues(top = 6.dp, bottom = PAGE_BOTTOM.dp)) {
        if (found.nothing) item(key = "nothing") { NothingFound(found, canCreate = onNew != null) }
        if (onNew != null) item(key = "new") {
            PixelButton(
                "+ New exercise",
                onNew,
                Modifier.artColumn().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
        }
        section("Used before", found.used, onPicked)
        section(if (found.used.isEmpty()) null else "Never used", found.others, onPicked)
    }
}

private fun LazyListScope.section(title: String?, exercises: List<ExerciseChoice>, onPicked: (String) -> Unit) {
    if (exercises.isEmpty()) return
    if (title != null) {
        item(key = title, contentType = "title") {
            PixelText(
                title,
                PixelType.s.copy(color = Pal.brown),
                Modifier.artColumn().padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 4.dp)
                    .semantics { heading() },
            )
        }
    }
    items(exercises, key = { "exercise ${it.id}" }, contentType = { "exercise" }) { exercise ->
        ExerciseRow(exercise.name, exercise.grp, "${exercise.grp.label} · ${exercise.kind.label.lowercase()}") {
            onPicked(exercise.id)
        }
    }
}

@Composable
private fun NothingFound(found: FoundExercises, canCreate: Boolean) =
    PixelPanel(Modifier.artColumn().padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 28.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            val where = found.group?.let { " in ${it.label}" }.orEmpty()
            val what = if (found.query.isEmpty()) "No exercises" else "Nothing called \"${found.query}\""
            PixelText("$what$where.", PixelType.s)
            if (canCreate) PixelText("You can add it yourself.", PixelType.s.copy(color = Pal.brown))
        }
    }
