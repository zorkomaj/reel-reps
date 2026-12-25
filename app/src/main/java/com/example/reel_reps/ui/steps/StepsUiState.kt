package com.example.reel_reps.ui.steps

import com.example.reel_reps.core.game.GameConfig
import com.example.reel_reps.core.game.Walking
import com.example.reel_reps.steps.StepLook
import java.time.LocalDate
import java.util.Locale

sealed interface StepsUiState {
    data object Reading : StepsUiState
    data object Unavailable : StepsUiState
    data object NeedsUpdate : StepsUiState
    data object NotAsked : StepsUiState

    /** After two refusals the system shows no question any more. */
    data class Refused(val canAskAgain: Boolean) : StepsUiState
    data object Failed : StepsUiState

    /** Access is given, but there are no steps in all the days that were read. */
    data object NoData : StepsUiState
    data class Working(val stepsToday: Int) : StepsUiState
}

private const val REFUSALS_BEFORE_SILENCE = 2

/** [refusals]: how often the owner has refused since the page was opened. */
internal fun stateOf(look: StepLook, refusals: Int, today: LocalDate): StepsUiState = when (look) {
    StepLook.Unavailable -> StepsUiState.Unavailable
    StepLook.NeedsUpdate -> StepsUiState.NeedsUpdate
    StepLook.NoAccess ->
        if (refusals == 0) StepsUiState.NotAsked else StepsUiState.Refused(canAskAgain = refusals < REFUSALS_BEFORE_SILENCE)
    StepLook.Failed -> StepsUiState.Failed
    is StepLook.Days ->
        if (look.steps.values.none { it > 0 }) StepsUiState.NoData
        else StepsUiState.Working(look.steps[today.toEpochDay()] ?: 0)
}

enum class StepsAction(val label: String) {
    ALLOW("Allow steps"),
    ASK_AGAIN("Ask again"),
    OPEN_HEALTH_CONNECT("Open Health Connect"),
    TRY_AGAIN("Try again"),
}

/** The upper plate of the page. The first of [actions] is the main button. */
data class StepsMessage(
    val title: String,
    val paragraphs: List<String>,
    val problem: String? = null,
    val actions: List<StepsAction> = emptyList(),
)

internal const val WHERE_TO_ALLOW =
    "In the phone's settings it is under Security and privacy, Privacy controls, Health Connect. " +
        "If it is not there, search the settings for Health Connect."

private const val WITHOUT_STEPS = "Everything else in the app works without steps."

/** Null while the steps are shown instead. */
internal fun messageFor(state: StepsUiState): StepsMessage? = when (state) {
    is StepsUiState.Working -> null
    StepsUiState.Reading -> StepsMessage("Your steps", listOf("Reading your steps..."))
    StepsUiState.Unavailable -> StepsMessage(
        "No Health Connect",
        listOf("The app reads steps from Health Connect, a part of Android.", WITHOUT_STEPS),
        problem = "Health Connect is not available on this phone.",
        actions = listOf(StepsAction.TRY_AGAIN),
    )
    StepsUiState.NeedsUpdate -> StepsMessage(
        "Update Health Connect",
        listOf("Install the updates the phone offers for the system and for its apps. Then try again.", WITHOUT_STEPS),
        problem = "Health Connect has to be updated before it can be read.",
        actions = listOf(StepsAction.TRY_AGAIN),
    )
    StepsUiState.NotAsked -> StepsMessage(
        "Fish while you walk",
        listOf("Allow the app to read your steps from Health Connect, and the Open sea opens.", WITHOUT_STEPS),
        actions = listOf(StepsAction.ALLOW),
    )
    is StepsUiState.Refused -> if (state.canAskAgain) {
        StepsMessage(
            "Fish while you walk",
            listOf("The Open sea stays closed until you allow them.", WITHOUT_STEPS),
            problem = "The app may not read your steps.",
            actions = listOf(StepsAction.ASK_AGAIN, StepsAction.OPEN_HEALTH_CONNECT),
        )
    } else {
        StepsMessage(
            "Fish while you walk",
            listOf("Open Health Connect, choose Reel Reps in its app permissions and allow Steps.", WHERE_TO_ALLOW, WITHOUT_STEPS),
            problem = "The app may not read your steps, and Android does not ask again.",
            actions = listOf(StepsAction.OPEN_HEALTH_CONNECT),
        )
    }
    StepsUiState.Failed -> StepsMessage(
        "Your steps",
        listOf("Nothing is lost: the next reading also counts the last ${GameConfig.Default.catchUpDays} days."),
        problem = "Could not read steps.",
        actions = listOf(StepsAction.TRY_AGAIN, StepsAction.OPEN_HEALTH_CONNECT),
    )
    StepsUiState.NoData -> StepsMessage(
        "No steps yet",
        listOf(
            "The app may read your steps, but in the last ${GameConfig.Default.averageDays} days no app has written any to Health Connect.",
            "In the app that counts your steps, look for Health Connect in the settings and let it write steps. " +
                "The Open sea stays closed until some arrive.",
        ),
        actions = listOf(StepsAction.TRY_AGAIN, StepsAction.OPEN_HEALTH_CONNECT),
    )
}

internal fun Int.grouped(): String = String.format(Locale.US, "%,d", this)

/** How much of the way to the next bait is done, 0 to 1. Full once the day's bait is all earned. */
internal fun baitProgress(stepsToday: Int, config: GameConfig = GameConfig.Default): Float =
    1f - Walking.stepsToNextBait(stepsToday, config).toFloat() / config.stepsPerBait

internal fun nextBaitText(stepsToday: Int): String {
    val left = Walking.stepsToNextBait(stepsToday)
    return if (left == 0) "All of today's bait is earned" else "${left.grouped()} to next bait"
}

internal fun castsTodayText(stepsToday: Int, config: GameConfig = GameConfig.Default): String =
    "${minOf(stepsToday / config.stepsPerCast, config.seaCastsPerDay)} of ${config.seaCastsPerDay}"

/** What walking brings, with the numbers of the rules. */
internal fun rewardTexts(config: GameConfig = GameConfig.Default): List<String> = listOf(
    "Every ${config.stepsPerCast.grouped()} steps give you a cast in the Open sea, up to ${config.seaCastsPerDay} a day.",
    "Every ${config.stepsPerBait.grouped()} steps give you a bait, up to ${config.baitPerDay} a day. A bait helps one cast to a rarer fish.",
    "If you do not open the app for some days, the last ${config.catchUpDays} still count.",
)

internal val privacyTexts = listOf(
    "Steps are read from Health Connect only while the app is open, never in the background. Nothing else is read there, and nothing is written.",
    "The app sends them nowhere: it has no internet access. It keeps each day's steps, for the game, on this phone and in the backup files you save.",
    "You can take the access back in Health Connect at any time.",
)
