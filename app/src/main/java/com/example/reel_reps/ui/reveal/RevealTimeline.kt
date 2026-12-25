package com.example.reel_reps.ui.reveal

import kotlin.math.floor

/** What the stage of a catch shows. */
internal sealed interface StageStep {
    /** [index] counts the four widths from the smallest. */
    data class Silhouette(val index: Int) : StageStep
    data object Flash : StageStep

    /** The fish in its colours, with the burst [burst] art pixels from the centre while there is one. */
    data class Fish(val burst: Double?) : StageStep
}

/** All that changes in steps while a catch is revealed. The offsets are in units. */
internal data class RevealMoment(
    val stage: StageStep,
    val panelY: Int,
    /** Null while there is no banner. */
    val bannerY: Float?,
    val name: Boolean,
    val length: Boolean,
    val button: Boolean,
)

/** UI spec 4.5, in milliseconds since the panel opened. */
internal object RevealTimeline {
    const val LENGTH_MS = 1_350
    const val BUTTON_MS = 1_600

    /** From here on nothing but the stage's own art moves. */
    const val END_MS = 1_900

    /** When the banner of a catch starts to come down. */
    private const val BANNER_MS = 750
    private const val NAME_MS = 800

    private const val SILHOUETTE_MS = 150
    private const val FLASH_MS = 620
    private const val FISH_MS = 720
    private const val BURST_END_MS = 1_400
    private const val BURST_PER_SECOND = 70

    /** The mockup redraws its art about 12 times a second: UI spec 4.1. */
    const val ART_FRAME_MS = 83

    fun at(ms: Int) = RevealMoment(
        stage = stage(ms),
        panelY = panelY(ms),
        bannerY = bannerY(ms, BANNER_MS),
        name = ms >= NAME_MS,
        length = ms >= LENGTH_MS,
        button = ms >= BUTTON_MS,
    )

    /** The panel falls in, in 5 steps of 50 ms: UI spec 4.3. */
    fun panelY(ms: Int): Int = if (ms < 250) -120 + 24 * (ms / 50) else 0

    /** The banner comes down in 4 steps of 75 ms, and is not to be seen in the first of them. */
    fun bannerY(ms: Int, startMs: Int): Float? = when (val step = Math.floorDiv(ms - startMs, 75)) {
        in Int.MIN_VALUE..0 -> null
        in 1..3 -> -90 + 22.5f * step
        else -> 0f
    }

    private fun stage(ms: Int): StageStep = when {
        ms < FLASH_MS -> StageStep.Silhouette(minOf(3, ms / SILHOUETTE_MS))
        ms < FISH_MS -> StageStep.Flash
        ms < BURST_END_MS -> {
            val drawnMs = (ms - FISH_MS) / ART_FRAME_MS * ART_FRAME_MS
            StageStep.Fish(burst = drawnMs * BURST_PER_SECOND / 1_000.0)
        }
        else -> StageStep.Fish(burst = null)
    }

    /** The number that stands for [lengthMm] while it counts up from 0. */
    fun countedLength(lengthMm: Int, ms: Int): String {
        val share = ((ms - LENGTH_MS).toDouble() / (END_MS - LENGTH_MS)).coerceIn(0.0, 1.0)
        fun counted(whole: Int) = floor(whole * share + .5).toInt()
        return when {
            share == 1.0 -> lengthNumber(lengthMm)
            hasTenths(lengthMm) -> counted(lengthMm).let { "${it / 10}.${it % 10}" }
            else -> "${counted(wholeCm(lengthMm))}"
        }
    }
}
