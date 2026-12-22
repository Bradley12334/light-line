package lightline.demo

import kotlin.math.abs
import kotlin.math.atan2

/**
 * The council dial on the checks panel. Its pointer has one stop for each council, spread evenly either side of
 * straight up. Angles are in degrees, clockwise from straight up.
 */
class CouncilDial(val stops: Int) {
    init {
        require(stops >= 1) { "A dial needs at least one stop" }
    }

    /** Where the pointer sits for a stop, counted from 0 on the left. */
    fun angleOf(stop: Int): Double {
        require(stop in 0 until stops) { "There is no stop $stop" }
        return (stop - (stops - 1) / 2.0) * STEP_DEGREES
    }

    /** The stop for a hand [right] and [up] of the dial's middle, or null when it is too close to the middle to tell. */
    fun stopTowards(right: Double, up: Double, deadZone: Double): Int? {
        if (right * right + up * up < deadZone * deadZone) return null
        val angle = Math.toDegrees(atan2(right, up))
        return (0 until stops).minBy { abs(angleOf(it) - angle) }
    }

    /** The next stop round, going back to the first after the last. */
    fun after(stop: Int): Int = (stop + 1) % stops

    companion object {
        const val STEP_DEGREES = 60.0
    }
}
