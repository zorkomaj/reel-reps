package com.example.reel_reps.ui.measurements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.reel_reps.core.logging.NumberEntry
import com.example.reel_reps.ui.exercises.Choices
import com.example.reel_reps.ui.pixel.FormBox
import com.example.reel_reps.ui.pixel.FormLabel
import com.example.reel_reps.ui.pixel.FormProblem
import com.example.reel_reps.ui.pixel.Keypad
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelForm
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.records.dateText
import java.time.LocalDate
import java.time.ZoneOffset

private enum class Part { KIND, VALUE, DATE }

/** Each part is asked in place of the form, which keeps what it holds meanwhile. */
@Composable
internal fun AddMeasurementDialog(
    kinds: List<String>,
    today: LocalDate,
    lastValue: (metric: String) -> Double?,
    onSave: (metric: String, value: Double, date: LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val labels = remember(kinds) { metricLabels(kinds) }
    var metric by remember { mutableStateOf(kinds.first(::isBodyweight)) }
    var value by remember { mutableStateOf<Double?>(null) }
    var date by remember { mutableStateOf(today) }
    var part by remember { mutableStateOf<Part?>(null) }
    var valueMissing by remember { mutableStateOf(false) }
    val close = { part = null }
    when (part) {
        Part.KIND -> KindForm(kinds, labels::getValue, metric, onDismiss = close) {
            // Kilograms are no centimetres.
            if (it != metric) value = null
            metric = it
            close()
        }
        Part.VALUE -> Keypad(
            mode = keypadFor(metric),
            initial = NumberEntry.formatKg(value ?: lastValue(metric) ?: 0.0),
            onDone = {
                value = NumberEntry.parseKg(it)
                valueMissing = false
                close()
            },
            onDismiss = close,
            accepts = { typed -> NumberEntry.parseKg(typed).let { it != null && it > 0 } },
        )
        Part.DATE -> DateForm(date, today, onDismiss = close) {
            date = it
            close()
        }
        null -> PixelForm(
            title = "Add measurement",
            confirmText = "Save",
            onConfirm = { value?.let { onSave(metric, it, date) } ?: run { valueMissing = true } },
            onDismiss = onDismiss,
        ) {
            FormLabel("What was measured")
            FormBox("What was measured", labels.getValue(metric)) { part = Part.KIND }
            FormLabel("Value")
            FormBox("Value", value?.let { valueText(metric, it) } ?: "Tap to enter") { part = Part.VALUE }
            FormProblem(if (valueMissing) "Enter a value." else null)
            FormLabel("Date")
            FormBox("Date", if (date == today) "Today, ${dateText(date)}" else dateText(date)) { part = Part.DATE }
        }
    }
}

@Composable
private fun KindForm(
    kinds: List<String>,
    label: (String) -> String,
    chosen: String,
    onDismiss: () -> Unit,
    onChoose: (String) -> Unit,
) {
    var kind by remember { mutableStateOf(chosen) }
    PixelForm("What was measured", "Choose", { onChoose(kind) }, onDismiss) {
        FormLabel("The value has the unit of its kind")
        Choices(kinds, perRow = 2, kind, label) { kind = it }
    }
}

/** One row of buttons each for the day, the month and the year. It never goes past [today]. */
@Composable
private fun DateForm(chosen: LocalDate, today: LocalDate, onDismiss: () -> Unit, onUse: (LocalDate) -> Unit) {
    var date by remember { mutableStateOf(chosen) }
    PixelForm("Date", "Use", { onUse(date) }, onDismiss) {
        PixelText(dateText(date), PixelType.l, Modifier.padding(top = 10.dp), maxLines = 1)
        for (step in DateStep.entries) {
            FormLabel(step.label)
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                val name = step.label.lowercase()
                StepButton("−", "One $name earlier", enabled = step.moved(date, -1, today) != date) {
                    date = step.moved(date, -1, today)
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    PixelText(step.partOf(dateText(date)), PixelType.m, maxLines = 1)
                }
                StepButton("+", "One $name later", enabled = step.moved(date, 1, today) != date) {
                    date = step.moved(date, 1, today)
                }
            }
        }
    }
}

@Composable
private fun StepButton(sign: String, description: String, enabled: Boolean, onClick: () -> Unit) = PixelButton(
    text = sign,
    onClick = onClick,
    modifier = Modifier.size(56.dp, 48.dp).semantics { contentDescription = description },
    enabled = enabled,
    sidePadding = 0.dp,
)

/** `24 Dec 2026`, as everywhere in the app. */
private fun dateText(date: LocalDate): String =
    dateText(date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(), ZoneOffset.UTC)
