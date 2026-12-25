package com.example.reel_reps.ui.backroom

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.data.ImportPreview
import com.example.reel_reps.data.ImportResult
import com.example.reel_reps.data.ImportState
import com.example.reel_reps.data.Resolution
import com.example.reel_reps.data.TitleMatch
import com.example.reel_reps.ui.exercises.Choices
import com.example.reel_reps.ui.exercises.label
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.ButtonVariant
import com.example.reel_reps.ui.pixel.FormLabel
import com.example.reel_reps.ui.pixel.FormProblem
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelForm
import com.example.reel_reps.ui.pixel.PixelMenu
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.records.plateSlice
import com.example.reel_reps.ui.shell.PAGE_BOTTOM
import com.example.reel_reps.ui.shell.PAGE_TOP
import com.example.reel_reps.ui.shell.SubPageFrame

/** Between two plates. */
private const val GAP = 20

/** A long list of what is left out would push everything else off the page. */
private const val LINES_AT_FIRST = 4

private enum class Ask { WHAT, NEW }

/**
 * From Hevy's file to the workouts in the app: pick it, say what the unknown exercises are, import.
 * [onPickExercise] opens the exercise picker, whose answer goes to [ImportViewModel.picked].
 */
@Composable
fun ImportScreen(vm: ImportViewModel, stripe: AwningStripe, onPickExercise: () -> Unit, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var asked by remember { mutableStateOf<Pair<String, Ask>?>(null) }
    val pickFile = rememberFilePicker(vm::open, vm::noPicker)

    fun pickFor(title: String) {
        asked = null
        vm.askFor(title)
        onPickExercise()
    }

    SubPageFrame("Import from Hevy", stripe, onBack) {
        when (val now = state) {
            is ImportState.Idle -> Page { start(now.problem, pickFile) }
            is ImportState.Reading -> Page { item { WorkingPlate("Reading the file") } }
            is ImportState.Choosing -> {
                var showAll by rememberSaveable { mutableStateOf(false) }
                Page {
                    choosing(
                        now = now,
                        showAll = showAll,
                        onShowAll = { showAll = true },
                        onPick = ::pickFor,
                        onNew = { asked = it to Ask.NEW },
                        onChange = { asked = it to Ask.WHAT },
                        onImport = vm::import,
                        onPickFile = pickFile,
                    )
                }
            }
            is ImportState.Importing -> Page {
                item { WorkingPlate("Importing", "It goes on if you leave this page.") }
            }
            is ImportState.Done -> {
                var showAll by rememberSaveable { mutableStateOf(false) }
                Page { done(now.result, showAll, onShowAll = { showAll = true }, pickFile, onBack) }
            }
        }
    }

    val choosing = state as? ImportState.Choosing ?: return
    asked?.let { (title, ask) ->
        val close = { asked = null }
        when (ask) {
            Ask.WHAT -> PixelMenu(
                title = shownTitle(title),
                options = listOfNotNull(
                    "Pick one" to { pickFor(title) },
                    ("New one" to { asked = title to Ask.NEW }).takeIf { choosing.canCreate(title) },
                    ("Undo my answer" to {
                        vm.answer(title, null)
                        close()
                    }).takeIf { title in choosing.answers },
                ),
                dismissText = "Close",
                onDismiss = close,
            )
            Ask.NEW -> NewForTitleDialog(title, onDismiss = close) { group, kind ->
                vm.answer(title, Resolution.CreateCustom(group, kind))
                close()
            }
        }
    }
}

@Composable
private fun Page(content: LazyListScope.() -> Unit) = LazyColumn(
    Modifier.fillMaxSize(),
    contentPadding = PaddingValues(top = PAGE_TOP.dp, bottom = PAGE_BOTTOM.dp),
    content = content,
)

private val onPage: Modifier
    @Composable get() = Modifier.artColumn().padding(start = 16.dp, end = 16.dp, bottom = GAP.dp)

private fun LazyListScope.start(problem: String?, onPick: () -> Unit) {
    if (problem != null) item(key = "problem") { ProblemPlate(problem) }
    item(key = "how") {
        PagePlate("Your workouts from Hevy") {
            Paragraph("In Hevy, open Profile, Settings, Export & Import Data, and export your workouts. Then pick that file here.")
            Paragraph("You see what is in it first. Nothing is stored before you press Import.")
        }
    }
    item(key = "pick") { PixelButton("Pick a file", onPick, onPage, ButtonVariant.Go) }
}

private fun LazyListScope.choosing(
    now: ImportState.Choosing,
    showAll: Boolean,
    onShowAll: () -> Unit,
    onPick: (String) -> Unit,
    onNew: (String) -> Unit,
    onChange: (String) -> Unit,
    onImport: () -> Unit,
    onPickFile: () -> Unit,
) {
    val preview = now.preview
    val open = now.openTitles
    val matches = preview.matches.associateBy { it.title }
    if (now.problem != null) item(key = "problem") { PixelPanel(onPage) { ProblemLine(now.problem) } }
    item(key = "file") {
        PagePlate("In this file") {
            Paragraph("${counted(preview.workouts, "workout")}, ${counted(preview.sets, "set")}.")
            alreadyText(preview)?.let { Paragraph(it) }
        }
    }
    linesPlate("Left out", preview.warnings, showAll, onShowAll)
    linesPlate("At the same time as another", preview.overlapping, showAll, onShowAll)
    if (open.isNotEmpty()) item(key = "open") { Section("Which exercises are these?") }
    items(open, key = { "open $it" }, contentType = { "open" }) { title ->
        OpenTitlePlate(
            title = title,
            match = matches[title],
            onPick = { onPick(title) },
            onNew = if (now.canCreate(title)) ({ onNew(title) }) else null,
        )
    }
    item(key = "import") { ImportButton(now, onImport) }
    item(key = "another") { PixelButton("Pick another file", onPickFile, onPage) }
    val known = preview.matches.filter { it.title !in open }
    if (known.isNotEmpty()) item(key = "known") { Section("Found in your exercises. Tap one to change it.") }
    items(known, key = { "known ${it.title}" }, contentType = { "known" }) { match ->
        KnownTitleRow(match) { onChange(match.title) }
    }
}

private fun LazyListScope.done(
    result: ImportResult,
    showAll: Boolean,
    onShowAll: () -> Unit,
    onPick: () -> Unit,
    onBack: () -> Unit,
) {
    item(key = "result") {
        PagePlate("Import done") {
            Paragraph("${counted(result.workoutsAdded, "workout")} added, with ${counted(result.setsAdded, "set")}.")
            if (result.skipped > 0) {
                Paragraph(if (result.skipped == 1) "1 was here already and was skipped." else "${result.skipped} were here already and were skipped.")
            }
        }
    }
    linesPlate("Left out", result.warnings, showAll, onShowAll)
    item(key = "done") { PixelButton("Done", onBack, onPage, ButtonVariant.Go) }
    item(key = "another") { PixelButton("Import another file", onPick, onPage) }
}

/** One plate, drawn row by row: with [showAll] it can have hundreds of [lines]. */
private fun LazyListScope.linesPlate(title: String, lines: List<String>, showAll: Boolean, onShowAll: () -> Unit) {
    if (lines.isEmpty()) return
    val shown = if (showAll || lines.size <= LINES_AT_FIRST + 1) lines else lines.take(LINES_AT_FIRST)
    val more = shown.size < lines.size
    item(key = title) {
        PlateRow(first = true, last = false) {
            PixelText(title, PixelType.m, Modifier.padding(top = 8.dp).semantics { heading() })
        }
    }
    itemsIndexed(shown, key = { index, _ -> "$title $index" }, contentType = { _, _ -> "line" }) { index, line ->
        val last = !more && index == shown.lastIndex
        PlateRow(first = false, last = last) {
            PixelText(line, PixelType.s, Modifier.padding(top = 6.dp, bottom = if (last) 12.dp else 0.dp))
        }
    }
    if (more) {
        item(key = "$title more") {
            PlateRow(first = false, last = true) {
                PixelButton(
                    "Show all ${lines.size}",
                    onShowAll,
                    Modifier.fillMaxWidth().padding(start = 4.dp, top = 14.dp, end = 4.dp, bottom = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun PlateRow(first: Boolean, last: Boolean, content: @Composable () -> Unit) = Box(
    Modifier
        .artColumn()
        .padding(start = 16.dp, end = 16.dp, bottom = if (last) GAP.dp else 0.dp)
        .plateSlice(first, last)
        .padding(horizontal = 12.dp),
) { content() }

@Composable
private fun PagePlate(title: String, content: @Composable () -> Unit) =
    Box(Modifier.padding(bottom = GAP.dp)) { Plate(title, content = content) }

@Composable
internal fun ProblemPlate(problem: String) = PagePlate("Not imported") { FormProblem(problem) }

@Composable
private fun ProblemLine(text: String) =
    PixelText(text, PixelType.s.copy(color = Pal.wine), Modifier.fillMaxWidth().padding(12.dp))

@Composable
private fun Section(text: String) = PixelText(
    text,
    PixelType.s.copy(color = Pal.brown),
    Modifier.artColumn().padding(start = 14.dp, end = 14.dp, bottom = 12.dp).semantics { heading() },
)

/** A title that needed an answer. It stays here with the answer, which can still be changed. */
@Composable
private fun OpenTitlePlate(title: String, match: TitleMatch?, onPick: () -> Unit, onNew: (() -> Unit)?) = PixelPanel(onPage) {
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 16.dp)) {
        PixelText(shownTitle(title), PixelType.m)
        if (match == null) {
            PixelText("Not in your exercises", PixelType.s.copy(color = Pal.wine))
        } else {
            PixelText(becomes(match), PixelType.s.copy(color = Pal.brown))
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, top = 14.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            val pick = Modifier.weight(1f).semantics { contentDescription = "Pick an exercise for ${shownTitle(title)}" }
            PixelButton("Pick one", onPick, pick)
            if (onNew != null) {
                val new = Modifier.weight(1f).semantics { contentDescription = "New exercise for ${shownTitle(title)}" }
                PixelButton("New one", onNew, new)
            }
        }
    }
}

@Composable
private fun ImportButton(now: ImportState.Choosing, onImport: () -> Unit) = Column(onPage) {
    val open = now.preview.unmatchedTitles.size
    val why = when {
        now.checking -> if (now.outdated) "Checking the file again." else "Checking your answer."
        open == 1 -> "1 title still needs an answer."
        open > 1 -> "$open titles still need an answer."
        now.nothingNew -> "There is nothing new in this file."
        else -> null
    }
    PixelButton("Import", onImport, Modifier.fillMaxWidth(), ButtonVariant.Go, enabled = now.canImport)
    Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (why != null) PixelText(why, PixelType.s)
        PixelText(
            "A workout you deleted here comes back if you import the same file again.",
            PixelType.s.copy(color = Pal.brown),
        )
    }
}

/** On the sand, like the rows of the exercise picker. */
@Composable
private fun KnownTitleRow(match: TitleMatch, onClick: () -> Unit) = Column(
    Modifier
        .artColumn()
        .clickable(null, null, onClickLabel = "Change", role = Role.Button, onClick = onClick)
        .padding(horizontal = 12.dp),
) {
    PixelText(shownTitle(match.title), PixelType.m, Modifier.padding(top = 7.dp))
    PixelText(becomes(match), PixelType.s.copy(color = Pal.brown), Modifier.padding(bottom = 7.dp))
    Spacer(Modifier.fillMaxWidth().height(2.dp).background(Pal.tan))
}

/** Asks what [NewExerciseDialog][com.example.reel_reps.ui.exercises.NewExerciseDialog] asks, but for the name, which is Hevy's. */
@Composable
private fun NewForTitleDialog(title: String, onDismiss: () -> Unit, onUse: (MuscleGroup, SetKind) -> Unit) {
    var group by remember { mutableStateOf<MuscleGroup?>(null) }
    var kind by remember { mutableStateOf(SetKind.WEIGHT_REPS) }
    var groupMissing by remember { mutableStateOf(false) }
    PixelForm(
        title = "New exercise",
        confirmText = "Use",
        onConfirm = { group?.let { onUse(it, kind) } ?: run { groupMissing = true } },
        onDismiss = onDismiss,
    ) {
        FormLabel("Name")
        PixelText(shownTitle(title), PixelType.m)
        FormLabel("Muscle group")
        Choices(MuscleGroup.entries, perRow = 3, group, { it.label }) {
            group = it
            groupMissing = false
        }
        FormProblem(if (groupMissing) "Pick a muscle group." else null)
        FormLabel("What a set is")
        Choices(SetKind.entries, perRow = 2, kind, { it.label }) { kind = it }
    }
}

private fun shownTitle(title: String) = title.ifBlank { "(no name)" }

private fun becomes(match: TitleMatch): String {
    val name = if (match.exerciseId == null) "a new exercise" else match.exerciseName
    return "Becomes $name · ${match.kind.label.lowercase()}"
}

private fun alreadyText(preview: ImportPreview): String? = when {
    preview.alreadyImported == 0 -> null
    preview.alreadyImported == 1 -> "1 of them is here already and is skipped."
    else -> "${preview.alreadyImported} of them are here already and are skipped."
}

private fun counted(count: Int, noun: String): String = if (count == 1) "1 $noun" else "$count ${noun}s"
