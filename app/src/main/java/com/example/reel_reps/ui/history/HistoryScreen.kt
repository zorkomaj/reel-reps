package com.example.reel_reps.ui.history

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelMap
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.records.Captioned
import com.example.reel_reps.ui.records.LIST_BOTTOM
import com.example.reel_reps.ui.records.LIST_TOP
import com.example.reel_reps.ui.records.NothingLogged
import com.example.reel_reps.ui.records.PLATE_SIDE
import com.example.reel_reps.ui.records.TitleBar

/** The arrow of the Back button, turned round. Kept, like every drawing of the kit. */
private val forward: PixelMap by lazy {
    val back = PixelIcons.icon(Icon.back, flat = true, mono = Pal.sand)
    PixelMap(back.width, back.height, IntArray(back.argb.size) { i ->
        back[back.width - 1 - i % back.width, i / back.width]
    })
}

/** The History side of the Records screen: every finished workout, newest first. */
@Composable
fun HistoryList(vm: HistoryViewModel, onOpen: (workoutId: Long) -> Unit) {
    val rows = vm.rows.collectAsStateWithLifecycle().value ?: return
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = LIST_TOP.dp, bottom = LIST_BOTTOM.dp)) {
        if (rows.isEmpty()) item { NothingLogged() }
        items(rows, key = { it.workoutId }) { row ->
            WorkoutPlate(
                row,
                Modifier.clickable(null, null, onClickLabel = "Open workout", role = Role.Button) { onOpen(row.workoutId) },
            ) { PixelSprite(forward, scale = 2) }
        }
    }
}

/** A workout in figures. [content] goes below them, [trailing] beside the date. */
@Composable
internal fun WorkoutPlate(
    row: HistoryRow,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {},
) = Box(Modifier.artColumn().padding(start = PLATE_SIDE.dp, end = PLATE_SIDE.dp, bottom = 20.dp)) {
    PixelPanel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(bottom = 8.dp)) {
            TitleBar(row.title) {
                PixelText(row.date, PixelType.s.copy(color = Pal.sand), maxLines = 1)
                trailing()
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
}
