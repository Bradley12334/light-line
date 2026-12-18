package lightline.rules

import lightline.geometry.Polygon
import lightline.geometry.Vec2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AssessmentTest {
    private val north = Vec2(0.0, 1.0)

    // The rear wall of the house being extended runs along y = 0 and faces north.
    private val rearWall = RearWall(pointOnWall = Vec2(0.0, 0.0), facing = north)

    // Next door's kitchen window is 3.4 m west of where the extension starts. Their bathroom window is closer.
    private val kitchen = NeighbourWindow("Kitchen window", Vec2(-3.4, 0.0), north)
    private val bathroom = NeighbourWindow("Bathroom window", Vec2(-1.0, 0.0), north, habitable = false)

    private fun proposal(depth: Double, storeys: Int) = Proposal(
        footprint = Polygon.fromWall(Vec2(0.0, 0.0), Vec2(4.0, 0.0), north, depth),
        storeys = storeys,
        rearWall = rearWall,
    )

    @Test
    fun `deep two storey extension crosses the 45 degree line`() {
        val result = ReadingAssessor.assess(proposal(4.6, 2), listOf(kitchen, bathroom), backToBackMetres = 23.0)
        assertFalse(result.passes)
        assertEquals(45.0, result.lightLines.single().angleFromWallDegrees)
        assertEquals(1.2, result.lightLines.single().overshootMetres, 1e-9)
        assertEquals(4.6, result.depth.depthMetres, 1e-9)
        assertTrue(result.depth.flagged)
        assertTrue(assertNotNull(result.backToBack).passes)
        assertEquals(listOf(bathroom), result.skippedWindows)
    }

    @Test
    fun `same footprint as a single storey passes the 60 degree line but keeps the depth flag`() {
        val result = ReadingAssessor.assess(proposal(4.6, 1), listOf(kitchen), backToBackMetres = 23.0)
        assertTrue(result.passes)
        assertEquals(60.0, result.lightLines.single().angleFromWallDegrees)
        assertTrue(result.depth.flagged)
        assertNull(result.backToBack, "the guide sets no back to back distance for single storey")
    }

    @Test
    fun `pulling the two storey extension back to 3_4 m clears the line and the depth flag`() {
        val result = ReadingAssessor.assess(proposal(3.4, 2), listOf(kitchen))
        assertTrue(result.passes)
        assertFalse(result.depth.flagged)
    }

    @Test
    fun `back to back under 20 m fails a two storey extension`() {
        val result = ReadingAssessor.assess(proposal(3.0, 2), listOf(kitchen), backToBackMetres = 18.5)
        assertFalse(result.passes)
        val backToBack = assertNotNull(result.backToBack)
        assertFalse(backToBack.passes)
        assertEquals(20.0, backToBack.minimumMetres)
    }

    @Test
    fun `three storeys need 28 m back to back`() {
        val result = ReadingAssessor.assess(proposal(3.0, 3), emptyList(), backToBackMetres = 25.0)
        assertEquals(28.0, assertNotNull(result.backToBack).minimumMetres)
        assertFalse(result.passes)
    }

    @Test
    fun `summary reads plainly`() {
        val lines = ReadingAssessor.assess(proposal(4.6, 2), listOf(kitchen, bathroom), backToBackMetres = 23.0)
            .summaryLines()
        assertEquals(
            listOf(
                "45° line from Kitchen window: crossed by 1.20 m",
                "Bathroom window: skipped, not a habitable room",
                "Depth 4.60 m: over the 4 m guide, needs justifying",
                "Back to back 23.0 m: meets the 20 m minimum",
            ),
            lines,
        )
    }
}
