package lightline.demo

import lightline.geometry.Vec2
import lightline.rules.CouncilGuide
import lightline.rules.CouncilGuides
import lightline.rules.CouncilGuides.kirklees
import lightline.rules.CouncilGuides.reading
import lightline.rules.CouncilGuides.sefton
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LightWedgeTest {
    private fun wedge(guide: CouncilGuide, storeys: Int) = LightWedge(DemoStreet.assess(guide, 3.0, storeys).lightLines.single().line)

    @Test
    fun `the lines leave the kitchen window at each council's angle`() {
        for ((guide, storeys, angle) in listOf(
            Triple(reading, 2, 45.0), Triple(reading, 1, 60.0), Triple(kirklees, 1, 45.0), Triple(sefton, 1, 45.0),
        )) {
            wedge(guide, storeys).edges.forEach { edge ->
                val along = edge.end - edge.start
                assertEquals(angle, Math.toDegrees(atan2(along.y, abs(along.x))), 1e-9)
                assertEquals(LightWedge.REACH_METRES, edge.end.y, 1e-9)
            }
        }
    }

    @Test
    fun `the lines start where each council measures from`() {
        for (guide in listOf(reading, kirklees)) for (storeys in 1..2) {
            assertTrue(wedge(guide, storeys).edges.all { it.start.isCloseTo(Vec2(-2.4, 0.0)) })
            assertEquals(3, wedge(guide, storeys).footprint.vertices.size)
        }
        assertTrue(wedge(sefton, 2).edges[0].start.isCloseTo(Vec2(-1.5, 0.0)), "the window's edge nearest the extension")
        assertTrue(wedge(sefton, 2).leads.isEmpty())
        val single = wedge(sefton, 1)
        assertTrue(single.edges[0].start.isCloseTo(Vec2(-1.5, 3.0)), "3 m out from it")
        assertTrue(single.leads[0].start.isCloseTo(Vec2(-1.5, 0.0)) && single.leads[0].end.isCloseTo(Vec2(-1.5, 3.0)))
        assertEquals(4, single.footprint.vertices.size)
    }

    @Test
    fun `the drawn wedge agrees with the check at every depth, height and council`() {
        for (guide in CouncilGuides.all) for (storeys in 1..2) {
            val edge = wedge(guide, storeys).edges.maxBy { it.end.x }
            // The extension's near side is a line up the plan. Find where the wedge's edge crosses it.
            val crossing = edge.pointAt((DemoStreet.EXTENSION_WEST_METRES - edge.start.x) / (edge.end.x - edge.start.x)).y
            for (tenths in 10..60) {
                val depth = tenths / 10.0
                val drawnClear = depth <= crossing + 0.001
                assertEquals(DemoStreet.assess(guide, depth, storeys).lightLines.single().line.passes, drawnClear, "${guide.name}, $storeys storeys, $depth m")
            }
        }
    }

    @Test
    fun `the wedge reaches past the deepest extension and stays on the ground`() {
        assertTrue(LightWedge.REACH_METRES > DemoStreet.MAX_DEPTH_METRES)
        val ground = DemoStreetScene.fixedBoxes.single { it.kind == BoxKind.GROUND }
        for (guide in CouncilGuides.all) for (storeys in 1..2) {
            wedge(guide, storeys).footprint.vertices.forEach {
                assertTrue(it.x in ground.minX..ground.maxX && it.y in ground.minY..ground.maxY, "$it is off the ground")
            }
        }
    }
}
