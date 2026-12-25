package com.example.reel_reps.ui.records

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.FittingText
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.shell.BackButton
import com.example.reel_reps.ui.shell.ScreenFrame

/** Every record of one exercise with its date, opened from its card. */
@Composable
fun ExerciseRecordsScreen(vm: ExerciseRecordsViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    ScreenFrame(
        title = state?.name.orEmpty(),
        stripe = AwningStripe.Records,
        trailing = { BackButton(onBack) },
        signMaxWidth = SIGN_BESIDE_BACK,
    ) {
        val shown = state ?: return@ScreenFrame
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = LIST_TOP.dp, bottom = LIST_BOTTOM.dp)) {
            if (shown.card == null) {
                item { NothingLogged() }
                return@LazyColumn
            }
            item(key = "trend") { TrendPlate(shown.card) }
            item(key = "records") { FactPlate(shown.facts) }
            if (shown.repsAtWeights.isEmpty()) return@LazyColumn
            item(key = "heading") {
                PixelText(
                    "Most reps at each weight",
                    PixelType.m,
                    Modifier.artColumn().padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
                )
            }
            val rows = shown.repsAtWeights
            itemsIndexed(rows, key = { _, row -> "at ${row.weight}" }) { index, row ->
                RepsRow(row, first = index == 0, last = index == rows.lastIndex)
            }
        }
    }
}

@Composable
private fun TrendPlate(card: RecordCard) = Box(
    Modifier.artColumn().padding(start = PLATE_SIDE.dp, end = PLATE_SIDE.dp, bottom = 20.dp),
) {
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(bottom = 8.dp)) {
            TitleBar(card.name)
            Column(Modifier.padding(start = 10.dp, top = 8.dp, end = 10.dp)) {
                Headline(card.figure, maxWidth = 2 * PAGE_CHART_WIDTH)
                PixelText(card.figureLabel, PixelType.s.copy(color = Pal.brown), Modifier.padding(top = 4.dp), maxLines = 1)
                Trend(card.chart, card.since, Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        }
    }
}

/** The fact list of UI spec 2.18, with the date under each label. */
@Composable
private fun FactPlate(facts: List<Fact>) = Box(
    Modifier.artColumn().padding(start = PLATE_SIDE.dp, end = PLATE_SIDE.dp, bottom = 18.dp),
) {
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            facts.forEachIndexed { index, fact ->
                if (index > 0) Divider()
                FactRow(fact)
            }
        }
    }
}

@Composable
private fun Divider() = Spacer(Modifier.fillMaxWidth().height(2.dp).background(Pal.sand))

@Composable
private fun FactRow(fact: Fact) = Row(
    Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {},
    verticalAlignment = Alignment.CenterVertically,
) {
    val dim = PixelType.s.copy(color = Pal.brown)
    Column(Modifier.weight(1f)) {
        PixelText(fact.label, dim, maxLines = 1)
        PixelText(fact.date, dim, maxLines = 1)
    }
    Column(horizontalAlignment = Alignment.End) {
        PixelText(fact.value, PixelType.m, maxLines = 1)
        if (fact.set != null) PixelText(fact.set, dim, maxLines = 1)
    }
}

@Composable
private fun RepsRow(row: RepsAtWeight, first: Boolean, last: Boolean) = Box(
    Modifier.artColumn().padding(horizontal = PLATE_SIDE.dp),
) {
    Column(Modifier.plateSlice(first, last).padding(horizontal = 12.dp)) {
        if (!first) Divider()
        Row(
            Modifier.fillMaxWidth().height(44.dp).semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FittingText(listOf(row.weight to PixelType.m, row.weight to PixelType.s), Modifier.weight(1.2f))
            FittingText(listOf(row.reps to PixelType.m, row.reps to PixelType.s), Modifier.weight(1f))
            // A share of its own, so that the repetitions line up whatever the date's width.
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                PixelText(row.date, PixelType.s.copy(color = Pal.brown), maxLines = 1)
            }
        }
    }
}
