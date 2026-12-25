package com.example.reel_reps.ui.measurements

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.data.MeasurementsImportResult
import com.example.reel_reps.data.db.MeasurementEntity
import com.example.reel_reps.ui.backroom.Paragraph
import com.example.reel_reps.ui.backroom.Plate
import com.example.reel_reps.ui.backroom.ProblemPlate
import com.example.reel_reps.ui.backroom.WorkingPlate
import com.example.reel_reps.ui.backroom.rememberFilePicker
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.FilterStrip
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelDialog
import com.example.reel_reps.ui.pixel.PixelIconButton
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.records.dateText
import com.example.reel_reps.ui.shell.PAGE_BOTTOM
import com.example.reel_reps.ui.shell.PAGE_TOP
import com.example.reel_reps.ui.shell.SubPageFrame

/** Everything measured, newest first: of all kinds, or of the one that is chosen. */
@Composable
fun MeasurementsScreen(vm: MeasurementsViewModel, stripe: AwningStripe, onBack: () -> Unit) {
    val all by vm.all.collectAsStateWithLifecycle()
    val import by vm.import.collectAsStateWithLifecycle()
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<MeasurementEntity?>(null) }
    val pickFile = rememberFilePicker(vm::import, vm::noPicker)

    SubPageFrame("Measurements", stripe, onBack) {
        val stored = all ?: return@SubPageFrame
        val kinds = remember(stored) { kindsOf(stored.map { it.metric }) }
        val labels = remember(kinds) { metricLabels(kinds) }
        // The last value of a kind can be deleted while the kind is chosen.
        val kind = chosen?.takeIf { it in kinds }
        val shown = remember(stored, kind) { if (kind == null) stored else stored.filter { it.metric == kind } }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = PAGE_TOP.dp, bottom = PAGE_BOTTOM.dp)) {
            item(key = "buttons") {
                Column(
                    Modifier.artColumn().padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    val free = import != MeasurementsImport.Running
                    PixelButton("+ Add measurement", { adding = true }, Modifier.fillMaxWidth())
                    PixelButton("Import measurements", pickFile, Modifier.fillMaxWidth(), enabled = free)
                }
            }
            item(key = "import") { ImportOutcome(import) }
            if (stored.isEmpty()) {
                item(key = "none") {
                    Plate("No measurements yet") {
                        Paragraph("Add one by hand, or import Hevy's measurements file.")
                    }
                }
            }
            if (kinds.size > 1) {
                item(key = "kinds") {
                    FilterStrip(listOf(null to "All") + kinds.map { it to labels.getValue(it) }, kind, { chosen = it })
                }
            }
            items(shown, key = { it.id }, contentType = { "measurement" }) { row ->
                MeasurementRow(row, dateText(row.atMs, vm.zone), onDelete = { deleting = row })
            }
        }
    }

    if (adding) {
        AddMeasurementDialog(
            kinds = remember { enterableMetrics(all.orEmpty().map { it.metric }) },
            today = remember { vm.today },
            lastValue = { metric -> all?.firstOrNull { it.metric == metric }?.value },
            onSave = { metric, value, date ->
                // A second tap can come before the dialog is gone.
                if (adding) vm.add(metric, value, date)
                adding = false
            },
            onDismiss = { adding = false },
        )
    }
    deleting?.let { row ->
        PixelDialog(
            title = "Delete measurement?",
            message = "${metricLabel(row.metric)} ${valueText(row.metric, row.value)} of ${dateText(row.atMs, vm.zone)} is deleted for good.",
            confirmText = "Delete",
            onConfirm = {
                vm.delete(row.id)
                deleting = null
            },
            dismissText = "Keep",
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun ImportOutcome(import: MeasurementsImport) {
    when (import) {
        MeasurementsImport.None -> Unit
        MeasurementsImport.Running -> Column(Modifier.padding(bottom = 20.dp)) { WorkingPlate("Importing") }
        is MeasurementsImport.Refused -> ProblemPlate(import.problem)
        is MeasurementsImport.Done -> Column(Modifier.padding(bottom = 20.dp)) {
            Plate("Import done") { Paragraph(outcomeText(import.result)) }
        }
    }
}

internal fun outcomeText(result: MeasurementsImportResult): String {
    val stored = if (result.stored == 1) "1 value stored." else "${result.stored} values stored."
    return when (result.leftOut) {
        0 -> stored
        1 -> "$stored 1 left out, because it was negative."
        else -> "$stored ${result.leftOut} left out, because they were negative."
    }
}

@Composable
private fun MeasurementRow(row: MeasurementEntity, date: String, onDelete: () -> Unit) {
    val label = metricLabel(row.metric)
    val value = valueText(row.metric, row.value)
    Column(Modifier.artColumn().padding(horizontal = 12.dp)) {
        Row(
            // The button's outline lies outside of it, and ends where the line below ends.
            Modifier.fillMaxWidth().padding(top = 9.dp, end = 4.dp, bottom = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                PixelText(value, PixelType.m)
                PixelText("$label · $date", PixelType.s.copy(color = Pal.brown))
            }
            PixelIconButton(Icon.cross, "Delete $label $value, $date", onDelete)
        }
        Spacer(Modifier.fillMaxWidth().height(2.dp).background(Pal.tan))
    }
}
