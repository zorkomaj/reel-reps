package com.example.reel_reps.ui.today

import androidx.compose.runtime.Immutable
import com.example.reel_reps.core.game.GameConfig
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.data.game.CreelFish
import com.example.reel_reps.data.game.GameOverview
import com.example.reel_reps.data.game.WaterOverview
import java.util.Locale

/** The bait counter on the awning. Without a number until the database has answered. */
internal fun baitText(bait: Int?): String = if (bait == null) "Bait" else "Bait × $bait"

/** What the steps panel says. */
@Immutable
internal data class StepsLine(
    val count: String,
    /** How far it is to the next bait, 0 to 1. */
    val progress: Float,
    /** The line below the bar, best first: the first that fits is shown. */
    val remarks: List<String>,
    val spoken: String,
    val clickLabel: String,
)

/** Null, before the database has answered, says nothing yet. Null steps are steps that cannot be read. */
internal fun stepsLine(game: GameOverview?, config: GameConfig = GameConfig.Default): StepsLine {
    if (game == null) return StepsLine("", 0f, listOf(""), "Steps today", "Open steps")
    val steps = game.stepsToday
        ?: return StepsLine("–", 0f, listOf("Tap to set up"), "Steps today, not set up", "Set up steps")
    val count = grouped(steps)
    val left = game.stepsToNextBait
    // The rules say 0 only when the day has no more bait to give.
    val remarks = if (left == 0) listOf("All bait earned today", "All bait earned") else listOf("${grouped(left)} to next bait")
    return StepsLine(
        count = count,
        progress = (1f - left.toFloat() / config.stepsPerBait).coerceIn(0f, 1f),
        remarks = remarks,
        spoken = "Steps today, $count, ${remarks.first()}",
        clickLabel = "Open steps",
    )
}

/** `0 / 12`. */
internal fun caughtText(game: GameOverview?): String = if (game == null) "" else "${game.creel.size} / ${game.dailyCatches}"

internal fun caughtSpoken(game: GameOverview?): String {
    if (game == null) return "Caught today"
    val count = "Caught today, ${game.creel.size} of ${game.dailyCatches}"
    if (game.creel.isEmpty()) return count
    return "$count: ${game.creel.joinToString { it.spoken }}"
}

private val CreelFish.spoken: String get() = if (shiny) "shiny ${species.name}" else species.name

/** What the label of a home water says to a screen reader. */
internal fun waterSpoken(water: Water, overview: WaterOverview?): String {
    val place = "${water.title}, ${water.feeder}"
    return if (overview == null) place else "$place, skill level ${overview.skill}"
}

/** The hidden water has no name before it opens. */
internal fun hiddenName(isOpen: Boolean): String = if (isOpen) Water.HIDDEN.title else "???"

internal fun hiddenSpoken(isOpen: Boolean): String = if (isOpen) Water.HIDDEN.title else "Uncharted water"

private fun grouped(number: Int): String = String.format(Locale.ENGLISH, "%,d", number)
