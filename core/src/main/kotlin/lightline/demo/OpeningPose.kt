package lightline.demo

import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Where to put the life size view so it is right the moment it opens, wherever your head is and whichever way it
 * faces. In the headset's axes: x is right, y is up, z is towards you, in metres.
 *
 * [x], [floor] and [z] are the point under your head, [EYE_HEIGHT] below it. [turnDegrees] turns the view to face
 * the way you do, anticlockwise from above. Tilting your head up, down or sideways doesn't tilt the view.
 */
data class OpeningPose(val x: Double, val floor: Double, val z: Double, val turnDegrees: Double) {
    /** Whether two readings are near enough the same to trust. */
    fun isCloseTo(other: OpeningPose): Boolean {
        val turn = ((turnDegrees - other.turnDegrees) % 360 + 540) % 360 - 180
        return hypot(x - other.x, z - other.z) < STEADY_METRES &&
            kotlin.math.abs(floor - other.floor) < STEADY_METRES && kotlin.math.abs(turn) < STEADY_DEGREES
    }

    companion object {
        const val EYE_HEIGHT = NextDoorView.EYE_HEIGHT_METRES
        private const val STEADY_METRES = 0.05
        private const val STEADY_DEGREES = 4.0

        /** Under this, you are looking so nearly straight up or down that your gaze doesn't say which way you face. */
        private const val LEVEL_ENOUGH = 0.2

        /**
         * [head] is the headset's position, [ahead] the way it looks and [up] the way its top points, each as
         * x, y, z.
         */
        fun from(head: DoubleArray, ahead: DoubleArray, up: DoubleArray): OpeningPose {
            // Looking down, the top of your head points forwards. Looking up, it points backwards.
            val facing = when {
                hypot(ahead[0], ahead[2]) >= LEVEL_ENOUGH -> ahead
                ahead[1] < 0 -> up
                else -> doubleArrayOf(-up[0], -up[1], -up[2])
            }
            return OpeningPose(
                x = head[0],
                floor = head[1] - EYE_HEIGHT,
                z = head[2],
                turnDegrees = Math.toDegrees(atan2(-facing[0], -facing[2])),
            )
        }
    }
}
