package lightline.rules

import lightline.geometry.Polygon
import lightline.geometry.Vec2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AssessmentTest {
    private val north = Vec2(0.0, 1.0)

    // The rear wall of the house being extended runs along y = 0 and faces north.
    private val rearWall = RearWall(pointOnWall = Vec2(0.0, 0.0), facing = north)

    // The middle of next door's kitchen window is 3.4 m west of where the extension starts, and its edge 2.5 m.
    private val kitchen = NeighbourWindow("Kitchen diner window", Vec2(-3.4, 0.0), north, 1.8)
    private val bathroom = NeighbourWindow("Bathroom window", Vec2(-1.0, 0.0), north, 1.2, habitable = false)

    private fun proposal(depth: Double, storeys: Int) = Proposal(
        footprint = Polygon.fromWall(Vec2(0.0, 0.0), Vec2(4.0, 0.0), north, depth),
        storeys = storeys,
        rearWall = rearWall,
    )

    private fun site(vararg distances: Pair<DistanceKind, Double>, conditions: Set<AppliesWhen> = setOf(AppliesWhen.TERRACED_OR_SEMI)) =
        Site(listOf(kitchen, bathroom), distances.toMap(), conditions)

    private fun assess(guide: CouncilGuide, depth: Double, storeys: Int, site: Site = site()) =
        CouncilAssessor.assess(guide, proposal(depth, storeys), site)

    // Reading

    @Test
    fun `Reading's deep two storey extension crosses the 45 degree line`() {
        val result = assess(CouncilGuides.reading, 4.6, 2, site(DistanceKind.BACK_TO_BACK to 23.0))
        assertEquals(CheckOutcome.FAIL, result.outcome)
        assertEquals(45.0, result.lightLines.single().line.angleFromWallDegrees)
        assertEquals(1.2, result.lightLines.single().line.overshootMetres, 1e-9)
        assertEquals(CheckOutcome.FLAG, result.depth?.outcome)
        assertEquals(CheckOutcome.PASS, result.distances.single().outcome)
        assertEquals(listOf(bathroom), result.skippedWindows)
    }

    @Test
    fun `Reading's single storey gets a 60 degree line and no back to back distance`() {
        val result = assess(CouncilGuides.reading, 4.6, 1, site(DistanceKind.BACK_TO_BACK to 10.0))
        assertEquals(60.0, result.lightLines.single().line.angleFromWallDegrees)
        assertEquals(CheckOutcome.PASS, result.lightLines.single().outcome)
        assertEquals(emptyList(), result.distances)
        // Over 4 m needs justifying, but isn't a fail
        assertEquals(CheckOutcome.FLAG, result.outcome)
    }

    @Test
    fun `Reading's back to back minimum is 20 m for two storeys and 28 m for three`() {
        for ((storeys, minimum) in listOf(2 to 20.0, 3 to 28.0)) {
            val under = assess(CouncilGuides.reading, 3.0, storeys, site(DistanceKind.BACK_TO_BACK to minimum - 0.1))
            assertEquals(CheckOutcome.FAIL, under.distances.single().outcome)
            val meets = assess(CouncilGuides.reading, 3.0, storeys, site(DistanceKind.BACK_TO_BACK to minimum))
            assertEquals(CheckOutcome.PASS, meets.distances.single().outcome)
        }
    }

    // Kirklees

    @Test
    fun `Kirklees has one 45 degree line for every height and only flags it`() {
        for (storeys in 1..3) {
            assertEquals(CheckOutcome.PASS, assess(CouncilGuides.kirklees, 3.4, storeys).lightLines.single().outcome)
            assertEquals(CheckOutcome.FLAG, assess(CouncilGuides.kirklees, 3.5, storeys).lightLines.single().outcome)
        }
    }

    @Test
    fun `Kirklees's depth depends on the kind of home, and stops at two storeys`() {
        val detached = site(conditions = setOf(AppliesWhen.DETACHED))
        assertEquals(3.0, assess(CouncilGuides.kirklees, 3.5, 1).depth?.limitMetres)
        assertEquals(CheckOutcome.FAIL, assess(CouncilGuides.kirklees, 3.5, 1).depth?.outcome)
        assertEquals(CheckOutcome.FLAG, assess(CouncilGuides.kirklees, 3.5, 2).depth?.outcome)
        assertEquals(4.0, assess(CouncilGuides.kirklees, 3.5, 2, detached).depth?.limitMetres)
        assertNull(assess(CouncilGuides.kirklees, 3.5, 3).depth, "the guide only gives it for two storeys")
    }

    @Test
    fun `Kirklees wants a wider gap at the side for two storeys`() {
        val gap = site(DistanceKind.SIDE_TO_BOUNDARY to 1.0)
        assertEquals(CheckOutcome.PASS, assess(CouncilGuides.kirklees, 3.0, 1, gap).distances.single().outcome)
        assertEquals(CheckOutcome.FLAG, assess(CouncilGuides.kirklees, 3.0, 2, gap).distances.single().outcome)
        assertEquals(1.5, assess(CouncilGuides.kirklees, 3.0, 2, gap).distances.single().minimumMetres)
        assertEquals(emptyList(), assess(CouncilGuides.kirklees, 3.0, 3, gap).distances)
    }

    // Sefton

    @Test
    fun `Sefton measures from the window's edge and lets a single storey go 3 m past`() {
        assertEquals(CheckOutcome.PASS, assess(CouncilGuides.sefton, 2.5, 2).lightLines.single().outcome)
        assertEquals(CheckOutcome.FLAG, assess(CouncilGuides.sefton, 2.6, 2).lightLines.single().outcome)
        assertEquals(CheckOutcome.PASS, assess(CouncilGuides.sefton, 5.5, 1).lightLines.single().outcome)
        assertEquals(CheckOutcome.FLAG, assess(CouncilGuides.sefton, 5.6, 1).lightLines.single().outcome)
        assertNull(assess(CouncilGuides.sefton, 5.6, 1).depth, "the guide gives no depth in metres")
    }

    @Test
    fun `Sefton's distances start at two storeys and grow by 3 m for each one above`() {
        val near = site(DistanceKind.WINDOW_TO_BOUNDARY to 8.0, DistanceKind.WINDOW_TO_BLANK_WALL to 13.0)
        assertEquals(emptyList(), assess(CouncilGuides.sefton, 2.0, 1, near).distances)
        assertEquals(setOf(7.0, 12.0), assess(CouncilGuides.sefton, 2.0, 2, near).distances.map { it.minimumMetres }.toSet())
        assertEquals(setOf(10.0, 15.0), assess(CouncilGuides.sefton, 2.0, 3, near).distances.map { it.minimumMetres }.toSet())
    }

    // Any council

    @Test
    fun `a rule about something the site doesn't have is listed as untested, not passed`() {
        val result = assess(CouncilGuides.sefton, 2.0, 2)
        assertEquals(emptyList(), result.distances)
        assertEquals(setOf(DistanceKind.WINDOW_TO_BLANK_WALL, DistanceKind.WINDOW_TO_BOUNDARY), result.untested.map { it.distance }.toSet())
    }

    @Test
    fun `summary reads plainly`() {
        val site = site(DistanceKind.BACK_TO_BACK to 23.0, DistanceKind.WINDOW_TO_WINDOW to 20.4, DistanceKind.SIDE_TO_BOUNDARY to 1.0)
        assertEquals(
            listOf(
                SummaryLine("45° light line: crossed by 1.20 m", CheckOutcome.FAIL),
                SummaryLine("Depth 4.6 m: over the 4 m guide", CheckOutcome.FLAG),
                SummaryLine("Back to back 23.0 m: meets 20 m", CheckOutcome.PASS),
            ),
            assess(CouncilGuides.reading, 4.6, 2, site).summaryLines(),
        )
        assertEquals(
            listOf(
                SummaryLine("45° light line: clear", CheckOutcome.PASS),
                SummaryLine("Depth 3.0 m: within the 3 m guide", CheckOutcome.PASS),
                SummaryLine("Gap at the side 1.0 m: under 1.5 m", CheckOutcome.FLAG),
                SummaryLine("Window to window 20.4 m: under 21 m", CheckOutcome.FLAG),
            ),
            assess(CouncilGuides.kirklees, 3.0, 2, site).summaryLines(),
        )
    }
}
