package com.example.reel_reps.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.logging.NumberEntry
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.ui.pixel.FittingText
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.PRESS_DEPTH
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.TypeToken
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.buttonFace
import com.example.reel_reps.ui.pixel.numberFrame

/** The three numbers a set can have, each with its own box. */
enum class SetField { WEIGHT, REPS, SECONDS }

private const val SET_WIDTH = 32
private const val PREVIOUS_WIDTH = 82
private const val REPS_WIDTH = 82
private const val DONE_WIDTH = 56

/** The table of one exercise: UI spec 2.7. [currentSetId] is the row in play, [askSetId] the one that lacks a value. Without [onTick] the ticks only show. */
@Composable
fun SetTable(
    kind: SetKind,
    sets: List<SetRow>,
    water: String,
    currentSetId: Long?,
    askSetId: Long?,
    onOptions: (SetRow) -> Unit,
    onNumber: (SetRow, SetField) -> Unit,
    onTick: ((SetRow) -> Unit)?,
) = Column(Modifier.fillMaxWidth()) {
    TableHeadings(kind)
    for (set in sets) {
        // Without the key, removing a row would hand its fill to the next one.
        key(set.id) {
            SetTableRow(
                kind = kind,
                set = set,
                water = water,
                current = set.id == currentSetId,
                asked = set.id == askSetId,
                onOptions = { onOptions(set) },
                onNumber = { onNumber(set, it) },
                onTick = onTick?.let { { it(set) } },
            )
        }
    }
}

/** The columns that the headings and every row share. */
@Composable
private fun Columns(modifier: Modifier, content: @Composable RowScope.() -> Unit) = Row(
    modifier.artColumn().padding(horizontal = 9.dp),
    horizontalArrangement = Arrangement.spacedBy(7.dp),
    verticalAlignment = Alignment.CenterVertically,
    content = content,
)

@Composable
private fun TableHeadings(kind: SetKind) = Column(Modifier.fillMaxWidth().background(Pal.sand)) {
    Line(Pal.ink)
    Columns(Modifier) {
        Heading("Set", Modifier.width(SET_WIDTH.dp))
        Heading("Previous", Modifier.width(PREVIOUS_WIDTH.dp))
        val weight = when (kind) {
            SetKind.WEIGHT_REPS -> "KG"
            SetKind.BODYWEIGHT_REPS -> "+KG"
            SetKind.ASSISTED -> "Assist"
            SetKind.TIMED -> null
        }
        if (weight == null) Spacer(Modifier.weight(1f)) else Heading(weight, Modifier.weight(1f))
        Heading(if (kind == SetKind.TIMED) "Sec" else "Reps", Modifier.width(REPS_WIDTH.dp))
        Heading("Done", Modifier.width(DONE_WIDTH.dp))
    }
    Line(Pal.ink)
}

@Composable
private fun Heading(text: String, modifier: Modifier) =
    PixelText(text, PixelType.s.copy(textAlign = TextAlign.Center), modifier, maxLines = 1)

@Composable
private fun Line(color: Color) = Spacer(Modifier.fillMaxWidth().height(2.dp).background(color))

@Composable
private fun SetTableRow(
    kind: SetKind,
    set: SetRow,
    water: String,
    current: Boolean,
    asked: Boolean,
    onOptions: () -> Unit,
    onNumber: (SetField) -> Unit,
    onTick: (() -> Unit)?,
) {
    val record = set.outcome == Outcome.RECORD
    val ground = when {
        set.done && record -> Pal.amber
        set.done -> Pal.leaf
        current -> Pal.yellow
        else -> Pal.white
    }
    val boxGround = when {
        set.done -> null
        current -> Pal.white
        else -> Pal.sand
    }
    // Asked about a done set, it was an edit that was refused: its own values are complete.
    fun marked(field: SetField) = asked && (set.done || set.perf.lacks(field))
    Column(Modifier.fillMaxWidth().rowFill(set.done).background(ground)) {
        Columns(Modifier.padding(vertical = 6.dp).height(48.dp)) {
            PixelText(
                set.label,
                PixelType.style(TypeToken.L, lineHeight = 20).copy(textAlign = TextAlign.Center),
                Modifier
                    .width(SET_WIDTH.dp)
                    .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onOptions)
                    .semantics { contentDescription = "${setName(set.label)} options" },
                maxLines = 1,
            )
            val previousColor = if (set.done) Pal.ink else Pal.brown
            val previous = previousText(set.previous)
            FittingText(
                listOf(previous to PixelType.m.copy(color = previousColor), previous to PixelType.s.copy(color = previousColor)),
                Modifier.width(PREVIOUS_WIDTH.dp),
                Alignment.Center,
            )
            if (kind == SetKind.TIMED) {
                Spacer(Modifier.weight(1f))
                val seconds = "${set.perf.durationSec ?: ""}"
                NumberBox(set, "seconds", seconds, boxGround, marked(SetField.SECONDS), Modifier.width(REPS_WIDTH.dp)) {
                    onNumber(SetField.SECONDS)
                }
            } else {
                val weight = set.perf.weightKg?.let(NumberEntry::formatKg).orEmpty()
                NumberBox(set, "kg", weight, boxGround, marked(SetField.WEIGHT), Modifier.weight(1f)) {
                    onNumber(SetField.WEIGHT)
                }
                val reps = "${set.perf.reps ?: ""}"
                NumberBox(set, "reps", reps, boxGround, marked(SetField.REPS), Modifier.width(REPS_WIDTH.dp)) {
                    onNumber(SetField.REPS)
                }
            }
            TickButton(set, record, onTick)
        }
        if (set.outcome != null) OutcomeStrip(set.outcome, set.xp, set.landed, water)
        Line(if (set.done) Pal.ink else Pal.peach)
    }
}

/** UI spec 2.8. Without a [ground] there is no frame either, only the number; a tap still edits it. */
@Composable
private fun NumberBox(
    set: SetRow,
    unit: String,
    text: String,
    ground: Color?,
    marked: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) = Box(
    modifier
        .height(48.dp)
        .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
        .semantics {
            contentDescription = "Set ${set.label} $unit"
            // The description is spoken instead of the text, so the number has to be said here.
            stateDescription = text.ifEmpty { "Empty" }
            if (marked) error("Enter a value")
        }
        .drawBehind {
            if (ground != null) drawRect(ground)
            if (ground != null || marked) numberFrame(marked)
        },
    contentAlignment = Alignment.TopCenter,
) {
    val token = if (text.length > 4) TypeToken.L else TypeToken.XL
    PixelText(text, PixelType.style(token, lineHeight = 48), Modifier.offset(y = 2.dp), maxLines = 1)
}

/**
 * UI spec 2.9. The button is 56 × 44 in a slot of 56 × 48, and its touch area reaches beyond the slot.
 * The row in play has the same white button as the ones below it: nothing looks done before it is.
 * Without [onTick] it is as it is, and cannot be pressed.
 */
@Composable
private fun TickButton(set: SetRow, record: Boolean, onTick: (() -> Unit)?) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val sunk = set.done || pressed
    val shift = if (sunk) PRESS_DEPTH else 0
    Box(
        Modifier
            .layout { measurable, _ ->
                val target = measurable.measure(Constraints.fixed(64.dp.roundToPx(), 56.dp.roundToPx()))
                layout(DONE_WIDTH.dp.roundToPx(), 48.dp.roundToPx()) {
                    target.place(-4.dp.roundToPx(), -4.dp.roundToPx())
                }
            }
            .toggleable(set.done, interactions, indication = null, enabled = onTick != null, role = Role.Checkbox) { onTick?.invoke() }
            .semantics { contentDescription = "Set ${set.label} done" }
            .padding(start = 4.dp, top = 4.dp, end = 4.dp, bottom = 8.dp)
            .buttonFace(
                ground = if (!set.done) Pal.white else if (record) Pal.wine else Pal.pine,
                highlight = if (set.done) Pal.ink else Pal.white,
                underside = Pal.mist,
                sunk = sunk,
                shift = shift,
                focused = focused,
            )
            .padding(top = 10.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        val tick = PixelIcons.icon(Icon.tick, flat = true, mono = if (set.done) Pal.white else Pal.steel)
        PixelSprite(tick, scale = 3, Modifier.offset(y = shift.dp))
    }
}

/** The message under a done set. */
@Composable
private fun OutcomeStrip(outcome: Outcome, xp: Int, landed: CastResult?, water: String) {
    val record = outcome == Outcome.RECORD
    Box(Modifier.fillMaxWidth().background(if (record) Pal.wine else Pal.pine)) {
        Row(
            Modifier.artColumn().padding(horizontal = 12.dp).height(24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val style = PixelType.s.copy(color = Pal.white)
            PixelSprite(PixelIcons.icon(if (record) Icon.cupS else Icon.fishS), scale = 1)
            FittingText(stripTexts(outcome, landed, water).map { it to style }, Modifier.weight(1f))
            PixelText("+$xp XP", style, maxLines = 1)
        }
    }
}
