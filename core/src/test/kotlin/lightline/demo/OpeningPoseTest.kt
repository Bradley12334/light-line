package lightline.demo

import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OpeningPoseTest {
    private val head = doubleArrayOf(0.4, 2.3, -1.1)

    /** A head turned [turn] degrees anticlockwise and tilted [pitch] degrees up. */
    private fun pose(turn: Double, pitch: Double): OpeningPose {
        val t = Math.toRadians(turn)
        val p = Math.toRadians(pitch)
        return OpeningPose.from(
            head,
            ahead = doubleArrayOf(-sin(t) * cos(p), sin(p), -cos(t) * cos(p)),
            up = doubleArrayOf(sin(t) * sin(p), cos(p), cos(t) * sin(p)),
        )
    }

    @Test
    fun `your eyes start at standing height over the point you stand on`() {
        val opening = pose(0.0, 0.0)
        assertEquals(0.4, opening.x)
        assertEquals(-1.1, opening.z)
        assertEquals(NextDoorView.EYE_HEIGHT_METRES, head[1] - opening.floor, 1e-9)
        assertEquals(0.0, opening.turnDegrees, 1e-9)
    }

    @Test
    fun `the view faces the way you do however your head is tilted`() {
        for (turn in listOf(-170.0, -90.0, -30.0, 0.0, 45.0, 120.0)) {
            for (pitch in listOf(-90.0, -85.0, -40.0, 0.0, 40.0, 85.0, 90.0)) {
                assertEquals(turn, pose(turn, pitch).turnDegrees, 1e-6, "turned $turn, tilted $pitch")
            }
        }
    }

    @Test
    fun `readings are close either side of straight behind`() {
        assertTrue(pose(179.0, 0.0).isCloseTo(pose(-179.0, 0.0)))
        assertFalse(pose(10.0, 0.0).isCloseTo(pose(20.0, 0.0)))
        assertFalse(pose(0.0, 0.0).isCloseTo(pose(0.0, 0.0).copy(floor = 0.0)))
    }
}
