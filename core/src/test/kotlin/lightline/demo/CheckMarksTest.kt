package lightline.demo

import lightline.rules.Assessment
import lightline.rules.CheckOutcome
import lightline.rules.CouncilGuide
import lightline.rules.CouncilGuides
import lightline.rules.CouncilGuides.kirklees
import lightline.rules.CouncilGuides.reading
import lightline.rules.CouncilGuides.sefton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CheckMarksTest {
    private val depths = (10..60).map { it / 10.0 }

    private fun marks(guide: CouncilGuide, depth: Double, storeys: Int) =
        CheckMarks.forAssessment(DemoStreet.assess(guide, depth, storeys))

    private fun mark(guide: CouncilGuide, depth: Double, storeys: Int, id: String) =
        marks(guide, depth, storeys).single { it.box.id == id }.box

    private fun everyAssessment(use: (Assessment, String) -> Unit) {
        for (guide in CouncilGuides.all) for (storeys in 1..2) for (depth in depths) {
            use(DemoStreet.assess(guide, depth, storeys), "${guide.name}, $storeys storeys, $depth m")
        }
    }

    @Test
    fun `the extension comes through the depth frame exactly when it is over the guide`() = everyAssessment { assessment, case ->
        val frame = CheckMarks.forAssessment(assessment).singleOrNull { it.box.id == "depth guide top" }
        assertEquals(assessment.depth != null, frame != null, case)
        if (frame != null) {
            val through = assessment.proposal.depthMetres > frame.box.centreY + 0.001
            assertEquals(assessment.depth?.outcome != CheckOutcome.PASS, through, case)
        }
    }

    @Test
    fun `the extension passes through the frame without touching it`() {
        for (guide in listOf(reading, kirklees)) for (storeys in 1..2) {
            val extension = DemoStreetScene.extension(DemoStreet.MAX_DEPTH_METRES, storeys)
            assertTrue(mark(guide, 6.0, storeys, "depth guide near post").maxX < extension.minX)
            assertTrue(mark(guide, 6.0, storeys, "depth guide far post").minX > extension.maxX)
            assertTrue(mark(guide, 6.0, storeys, "depth guide top").bottom > extension.top)
        }
    }

    @Test
    fun `the extension reaches the strip exactly when the distance is too short`() = everyAssessment { assessment, case ->
        val strip = CheckMarks.forAssessment(assessment).singleOrNull { it.box.id == "distance strip" }
        val check = CheckMarks.gardenDistance(assessment)
        assertEquals(check != null, strip != null, case)
        if (check != null && strip != null) {
            assertEquals(check.outcome != CheckOutcome.PASS, assessment.proposal.depthMetres > strip.box.minY + 0.001, case)
        }
    }

    @Test
    fun `the distance line is as long as the distance being checked`() = everyAssessment { assessment, case ->
        val check = CheckMarks.gardenDistance(assessment)
        val line = CheckMarks.forAssessment(assessment).singleOrNull { it.box.id == "distance line" }
        assertEquals(check?.metres ?: 0.0, line?.box?.length ?: 0.0, 1e-9, case)
    }

    @Test
    fun `every mark has its own name`() = everyAssessment { assessment, case ->
        val ids = CheckMarks.forAssessment(assessment).map { it.box.id }
        assertEquals(ids.size, ids.toSet().size, case)
    }

    @Test
    fun `the drag can reach both results of every check in the street`() {
        val expected = mapOf(
            (reading to 1) to setOf(MarkKind.DEPTH),
            (reading to 2) to setOf(MarkKind.DEPTH, MarkKind.DISTANCE),
            (kirklees to 1) to setOf(MarkKind.DEPTH, MarkKind.DISTANCE),
            (kirklees to 2) to setOf(MarkKind.DEPTH, MarkKind.DISTANCE),
            (sefton to 1) to emptySet(),
            (sefton to 2) to setOf(MarkKind.DISTANCE),
        )
        for ((case, kinds) in expected) {
            val (guide, storeys) = case
            val results = depths.map { DemoStreet.assess(guide, it, storeys) }
            assertEquals(2, results.map { it.lightLines.single().outcome }.toSet().size, "${guide.name} $storeys light line")
            for (kind in kinds) {
                val outcomes = results.flatMap { CheckMarks.forAssessment(it) }.filter { it.kind == kind }.map { it.outcome }.toSet()
                assertEquals(2, outcomes.size, "${guide.name} $storeys $kind")
            }
        }
    }

    @Test
    fun `each council draws only its own checks`() {
        fun kinds(guide: CouncilGuide, storeys: Int) = marks(guide, 3.0, storeys).map { it.kind }.toSet()
        assertEquals(setOf(MarkKind.DEPTH), kinds(reading, 1))
        assertEquals(setOf(MarkKind.DEPTH, MarkKind.DISTANCE), kinds(reading, 2))
        assertEquals(MarkKind.entries.toSet(), kinds(kirklees, 1))
        assertEquals(emptySet(), kinds(sefton, 1))
        assertEquals(setOf(MarkKind.DISTANCE), kinds(sefton, 2))
        assertNotNull(marks(sefton, 3.0, 2).singleOrNull { it.box.id == "distance fence" })
    }

    @Test
    fun `turning the dial changes the result at the same depth`() {
        fun outcome(guide: CouncilGuide, depth: Double, storeys: Int) = DemoStreet.assess(guide, depth, storeys).outcome
        assertEquals(listOf(CheckOutcome.PASS, CheckOutcome.FAIL, CheckOutcome.PASS), CouncilGuides.all.map { outcome(it, 3.8, 1) })
        assertEquals(listOf(CheckOutcome.PASS, CheckOutcome.FLAG, CheckOutcome.FLAG), CouncilGuides.all.map { outcome(it, 3.0, 2) })
    }

    @Test
    fun `labels read plainly`() {
        val deep = DemoStreet.assess(reading, 5.4, 2)
        assertEquals(CheckLabel("45° line crossed", CheckOutcome.FAIL), CheckLabel.lightLine(deep))
        assertEquals(CheckLabel("5.4 m deep", CheckOutcome.FLAG), CheckLabel.depth(deep))
        assertEquals(CheckLabel("19.6 m apart", CheckOutcome.FAIL), CheckLabel.distance(deep))

        val single = DemoStreet.assess(reading, 3.0, 1)
        assertEquals(CheckLabel("60° line clear", CheckOutcome.PASS), CheckLabel.lightLine(single))
        assertEquals(CheckLabel("3.0 m deep", CheckOutcome.PASS), CheckLabel.depth(single))
        assertEquals(CheckLabel("22.0 m apart", CheckOutcome.NOT_TESTED), CheckLabel.distance(single))

        val fence = DemoStreet.assess(sefton, 6.0, 2)
        assertEquals(CheckLabel("45° line crossed", CheckOutcome.FLAG), CheckLabel.lightLine(fence))
        assertEquals(CheckLabel("6.0 m deep", CheckOutcome.NOT_TESTED), CheckLabel.depth(fence))
        assertEquals(CheckLabel("6.5 m to fence", CheckOutcome.FLAG), CheckLabel.distance(fence))
    }
}
