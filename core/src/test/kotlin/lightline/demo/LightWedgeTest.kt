package lightline.demo

import lightline.geometry.Vec2
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LightWedgeTest {
    private fun wedge(storeys: Int) = LightWedge(DemoStreet.assess(3.0, storeys).lightLines.single())

    @Test
    fun `the lines leave the kitchen window at 45 degrees for two storeys and 60 for one`() {
        for ((storeys, angle) in listOf(2 to 45.0, 1 to 60.0)) {
            wedge(storeys).edges.forEach { edge ->
                assertTrue(edge.start.isCloseTo(Vec2(-3.4, 0.0)))
                val along = edge.end - edge.start
                assertEquals(angle, Math.toDegrees(atan2(along.y, abs(along.x))), 1e-9)
                assertEquals(LightWedge.REACH_METRES, along.y, 1e-9)
            }
        }
    }

    @Test
    fun `the drawn wedge agrees with the check at every depth and both heights`() {
        for (storeys in 1..2) {
            val edge = wedge(storeys).edges.maxBy { it.end.x }
            // The extension's near side is the line x = 0. Find where the wedge's edge crosses it.
            val crossing = edge.pointAt((0.0 - edge.start.x) / (edge.end.x - edge.start.x)).y
            for (tenths in 10..60) {
                val depth = tenths / 10.0
                val drawnClear = depth <= crossing + 0.001
                assertEquals(DemoStreet.assess(depth, storeys).lightLines.single().passes, drawnClear, "$storeys storeys, $depth m")
            }
        }
    }

    @Test
    fun `the wedge reaches past the deepest extension and stays on the ground`() {
        assertTrue(LightWedge.REACH_METRES > DemoStreet.MAX_DEPTH_METRES)
        val ground = DemoStreetScene.fixedBoxes.single { it.kind == BoxKind.GROUND }
        for (storeys in 1..2) {
            wedge(storeys).footprint.vertices.forEach {
                assertTrue(it.x in ground.minX..ground.maxX && it.y in ground.minY..ground.maxY, "$it is off the ground")
            }
        }
    }
}
