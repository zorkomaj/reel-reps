package com.example.reel_reps.ui.backroom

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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelForm
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.records.dateText
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WEEKDAY = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)

/** `24 Dec 2026`. */
internal fun shortDateText(day: LocalDate): String = dateText(startOf(day, ZoneOffset.UTC), ZoneOffset.UTC)

/**
 * Chooses a day, not after [latest], by stepping through days, months and years. Neither the kit nor
 * AndroidX without Material has a calendar, and the system's own dialog has the system's look.
 */
@Composable
fun DateForm(title: String, initial: LocalDate, latest: LocalDate, onDone: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    var day by remember { mutableStateOf(initial) }
    PixelForm(title, "Done", { onDone(day) }, onDismiss) {
        PixelText(
            "${WEEKDAY.format(day)} ${shortDateText(day)}",
            PixelType.l.copy(textAlign = TextAlign.Center),
            Modifier.fillMaxWidth().padding(top = 14.dp).semantics { liveRegion = LiveRegionMode.Polite },
            maxLines = 1,
        )
        for (part in DatePart.entries) {
            val earlier = part.step(day, -1, latest)
            val later = part.step(day, 1, latest)
            Row(Modifier.padding(start = 4.dp, top = 18.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                StepButton("−", "One ${part.label.lowercase()} earlier", earlier) { day = it }
                PixelText(part.label, PixelType.m.copy(textAlign = TextAlign.Center), Modifier.weight(1f), maxLines = 1)
                StepButton("+", "One ${part.label.lowercase()} later", later) { day = it }
            }
        }
    }
}

/** Disabled if there is no day [to] go to. */
@Composable
private fun StepButton(sign: String, description: String, to: LocalDate?, onStep: (LocalDate) -> Unit) = PixelButton(
    text = sign,
    onClick = { to?.let(onStep) },
    modifier = Modifier.size(72.dp, 48.dp).semantics { contentDescription = description },
    enabled = to != null,
    sidePadding = 0.dp,
)
