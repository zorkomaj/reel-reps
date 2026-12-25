package com.example.reel_reps.ui.tank

import kotlin.math.floor
import kotlin.math.sin

/** Where a fish is drawn: the left upper corner of its drawing with the short or the full tail. */
internal data class Swimming(
    val fish: Int,
    val x: Int,
    val y: Int,
    val mirrored: Boolean,
    val shortTail: Boolean,
    /** The left edge of the box its stars are in. */
    val boxX: Int,
)

/** The size of a fish with its full tail, and how wide it is with the short one, in art pixels. */
internal data class FishSize(val width: Int, val height: Int, val shortWidth: Int)

/** One way across the tank and back: where on it a fish starts, how deep, and its art pixels a second. */
internal data class Lane(val x: Int, val y: Int, val speed: Int)

/**
 * The tank's traffic, UI spec 5.11. Each fish has a lane to itself, up to [MAX_SWIMMING]. Of more fish,
 * those that come after share the lanes: which one swims goes by the minute, and they change places
 * only beyond the glass.
 */
internal object SwimPath {
    /** The mockup's six, and the same again further along and deeper, so that they meet the first. */
    val lanes: List<Lane> = listOf(
        Lane(10, 18, 9), Lane(104, 46, 5), Lane(20, 34, 14), Lane(60, 132, 6), Lane(36, 84, 7), Lane(120, 112, 10),
    ).let { first -> first + first.map { Lane(it.x + 360, it.y + 26, it.speed) } }

    val MAX_SWIMMING = lanes.size

    /** How far the middle of a fish goes beyond the glass before it turns. A longer fish goes further. */
    private const val BEYOND = 70

    /** The sand begins here. No fish is lower, however tall. */
    private const val FLOOR = 176
    private const val CEILING = 4

    private const val TURN_SECONDS = 60

    /**
     * Those that swim at [seconds] of the clock of all moving art, in the order they are drawn.
     * [stillTurn] is the minute for a tank that stands still, where nobody would ever turn.
     */
    fun at(seconds: Double, fish: List<FishSize>, stillTurn: Int? = null): List<Swimming> =
        lanes.indices.filter { it < fish.size }.map { lane ->
            val sharing = lane until fish.size step MAX_SWIMMING
            swimming(lanes[lane], sharing.toList(), fish, seconds, stillTurn)
        }

    private fun swimming(lane: Lane, sharing: List<Int>, fish: List<FishSize>, seconds: Double, stillTurn: Int?): Swimming {
        val beyond = maxOf(BEYOND, sharing.maxOf { fish[it].width } / 2 + 4)
        val way = ReefArt.WIDTH + 2 * beyond
        val gone = lane.x + seconds * lane.speed + beyond
        val crossing = floor(gone / way).toInt()
        val crossingBegan = (crossing.toDouble() * way - beyond - lane.x) / lane.speed
        val turn = stillTurn ?: (maxOf(0.0, crossingBegan) / TURN_SECONDS).toInt()
        val which = sharing[turn.mod(sharing.size)]
        val size = fish[which]

        val along = gone % (way * 2)
        val right = along < way
        val middle = round(if (right) along - beyond else way * 2 - along - beyond)
        val shortTail = stillTurn == null && floor(seconds * 4).toInt() and 1 == 1
        val width = if (shortTail) size.shortWidth else size.width
        // The head stays where it is when the tail gets shorter.
        val x = if (right) middle - size.width / 2 + size.width - width else middle + size.width / 2 - size.width
        val y = minOf(lane.y, FLOOR - size.height).coerceAtLeast(CEILING) + round(sin(seconds * .8 + lane.x) * 2)
        return Swimming(which, x, y, mirrored = !right, shortTail, boxX = middle - size.width / 2)
    }

    /** As the mockup rounds: halves go up. */
    private fun round(value: Double): Int = floor(value + .5).toInt()
}
