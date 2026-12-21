package lightline.demo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CheckMarksTest {
    private val depths = (10..60).map { it / 10.0 }

    private fun mark(depth: Double, storeys: Int, id: String) =
        CheckMarks.forProposal(depth, storeys).single { it.box.id == id }.box

    @Test
    fun `the extension comes through the 4 m frame exactly when the depth is flagged`() {
        for (storeys in 1..2) for (depth in depths) {
            val frame = mark(depth, storeys, "depth guide top")
            val through = DemoStreetScene.extension(depth, storeys).maxY > frame.centreY + 0.001
            assertEquals(DemoStreet.assess(depth, storeys).depth.flagged, through, "$storeys storeys, $depth m")
        }
    }

    @Test
    fun `the extension passes through the frame without touching it`() {
        for (storeys in 1..2) {
            val extension = DemoStreetScene.extension(DemoStreet.MAX_DEPTH_METRES, storeys)
            assertTrue(mark(6.0, storeys, "depth guide near post").maxX < extension.minX)
            assertTrue(mark(6.0, storeys, "depth guide far post").minX > extension.maxX)
            assertTrue(mark(6.0, storeys, "depth guide top").bottom > extension.top)
        }
    }

    @Test
    fun `the extension reaches the 20 m strip exactly when back to back fails`() {
        for (depth in depths) {
            val reaches = DemoStreetScene.extension(depth, 2).maxY > mark(depth, 2, "back to back strip").minY + 0.001
            assertEquals(!assertNotNull(DemoStreet.assess(depth, 2).backToBack).passes, reaches, "$depth m")
        }
    }

    @Test
    fun `the drag can reach both results of every check`() {
        val results = depths.map { DemoStreet.assess(it, 2) }
        assertEquals(setOf(true, false), results.map { it.backToBack?.passes }.toSet())
        assertEquals(setOf(true, false), results.map { it.depth.flagged }.toSet())
        for (storeys in 1..2) {
            assertEquals(setOf(true, false), depths.map { DemoStreet.assess(it, storeys).lightLines.single().passes }.toSet())
        }
    }

    @Test
    fun `the distance line is as long as the distance being checked`() {
        for (depth in depths) {
            val checked = assertNotNull(DemoStreet.assess(depth, 2).backToBack).distanceMetres
            assertEquals(checked, mark(depth, 2, "back to back distance").length, 1e-9)
        }
    }

    @Test
    fun `single storey has no back to back marks because the guide sets no distance`() {
        assertEquals(setOf(DistanceCheck.DEPTH), CheckMarks.forProposal(3.0, 1).map { it.check }.toSet())
    }

    @Test
    fun `labels read plainly`() {
        val deep = DemoStreet.assess(5.4, 2)
        assertEquals(CheckLabel("45° light line", "Crossed by 2.0 m", CheckOutcome.FAIL), CheckLabel.lightLine(deep))
        assertEquals(CheckLabel("5.4 m deep", "Over the 4 m guide", CheckOutcome.FLAG), CheckLabel.depth(deep))
        assertEquals(CheckLabel("19.6 m back to back", "Under the 20 m minimum", CheckOutcome.FAIL), CheckLabel.backToBack(deep))

        val single = DemoStreet.assess(3.0, 1)
        assertEquals(CheckLabel("60° light line", "Clear", CheckOutcome.PASS), CheckLabel.lightLine(single))
        assertEquals(CheckLabel("3.0 m deep", "Within the 4 m guide", CheckOutcome.PASS), CheckLabel.depth(single))
        assertEquals(CheckLabel("22.0 m back to back", "No single storey limit", CheckOutcome.NOT_TESTED), CheckLabel.backToBack(single))
    }
}
