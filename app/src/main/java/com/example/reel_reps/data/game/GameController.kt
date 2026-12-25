package com.example.reel_reps.data.game

import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.rest.RestTimer
import com.example.reel_reps.steps.StepSource
import kotlinx.coroutines.CoroutineScope

/** Started once by the application on the owner's container, and by a demo that asks for it. */
class GameController(
    private val writer: GameWriter,
    private val writes: WriteQueue,
    private val restTimer: RestTimer,
    private val steps: StepSource,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
) {
    /** Rolls what was missed, then follows the rest: over lands with a full rest, ended early without. */
    fun start() = Unit

    /** Reads and settles steps if access is given; at most once a minute. */
    fun onAppShown() = Unit
}
