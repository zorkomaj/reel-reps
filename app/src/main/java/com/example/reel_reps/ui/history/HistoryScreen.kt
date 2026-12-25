package com.example.reel_reps.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelPanelButton
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.records.Captioned
import com.example.reel_reps.ui.records.ForwardArrow
import com.example.reel_reps.ui.records.LIST_BOTTOM
import com.example.reel_reps.ui.records.LIST_TOP
import com.example.reel_reps.ui.records.NothingLogged
import com.example.reel_reps.ui.records.PLATE_SIDE
import com.example.reel_reps.ui.records.TitleBar

/** The History side of the Records screen: every finished workout, newest first. */
@Composable
fun HistoryList(vm: HistoryViewModel, onOpen: (workoutId: Long) -> Unit) {
    val rows = vm.rows.collectAsStateWithLifecycle().value ?: return
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = LIST_TOP.dp, bottom = LIST_BOTTOM.dp)) {
        if (rows.isEmpty()) item { NothingLogged() }
        items(rows, key = { it.workoutId }) { row ->
            WorkoutPlate(row, onOpen = { onOpen(row.workoutId) })
        }
    }
}

/** A workout in figures, with [content] below them. With [onOpen] it is a button, and has an arrow beside the date. */
@Composable
internal fun WorkoutPlate(
    row: HistoryRow,
    onOpen: (() -> Unit)? = null,
    content: @Composable () -> Unit = {},
) = Box(Modifier.artColumn().padding(start = PLATE_SIDE.dp, end = PLATE_SIDE.dp, bottom = 20.dp)) {
    val figures = @Composable {
        Column(Modifier.padding(bottom = 8.dp)) {
            TitleBar(row.title) {
                PixelText(row.date, PixelType.s.copy(color = Pal.sand), maxLines = 1)
                if (onOpen != null) ForwardArrow(Pal.sand)
            }
            Row(
                Modifier.padding(start = 10.dp, top = 8.dp, end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Captioned("Time", row.duration, Modifier.weight(1f))
                Captioned("Volume", row.volume, Modifier.weight(1.3f))
                Captioned("Sets", row.sets, Modifier.weight(.7f))
            }
            content()
        }
    }
    if (onOpen == null) {
        PixelPanel(Modifier.fillMaxWidth(), figures)
    } else {
        PixelPanelButton(onOpen, onClickLabel = "Open workout", Modifier.fillMaxWidth(), figures)
    }
}
