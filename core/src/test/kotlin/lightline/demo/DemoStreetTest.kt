package lightline.demo

import lightline.rules.AppliesWhen
import lightline.rules.CheckOutcome
import lightline.rules.CouncilGuides
import lightline.rules.CouncilGuides.reading
import lightline.rules.DistanceKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DemoStreetTest {
    @Test
    fun `start position matches the demo script`() {
        val result = DemoStreet.assess(reading, DemoStreet.START_DEPTH_METRES, storeys = 2)
        assertEquals(CheckOutcome.FAIL, result.outcome)
        assertEquals(1.2, result.lightLines.single().line.overshootMetres, 1e-9)
        assertEquals(CheckOutcome.FLAG, result.depth?.outcome)
        val backToBack = result.distances.single()
        assertEquals(20.4, backToBack.metres, 1e-9)
        assertEquals(CheckOutcome.PASS, backToBack.outcome)
    }

    @Test
    fun `switching to single storey clears everything but the depth flag`() {
        val result = DemoStreet.assess(reading, DemoStreet.START_DEPTH_METRES, storeys = 1)
        assertEquals(CheckOutcome.PASS, result.lightLines.single().outcome)
        assertEquals(CheckOutcome.FLAG, result.outcome)
    }

    @Test
    fun `sliding the two storey extension back to 3_4 m passes`() {
        assertEquals(CheckOutcome.PASS, DemoStreet.assess(reading, 3.4, storeys = 2).outcome)
    }

    @Test
    fun `back to back distance shrinks as the extension gets deeper`() {
        val backToBack = DemoStreet.assess(reading, DemoStreet.MAX_DEPTH_METRES, storeys = 2).distances.single()
        assertEquals(19.0, backToBack.metres, 1e-9)
        assertEquals(CheckOutcome.FAIL, backToBack.outcome)
    }

    @Test
    fun `the gap at each side is the one the scene shows`() {
        val home = DemoStreetScene.fixedBoxes.single { it.kind == BoxKind.HOME_BEING_EXTENDED }
        val extension = DemoStreetScene.extension(3.0, 1)
        assertEquals(DemoStreet.EXTENSION_WEST_METRES, extension.minX - home.minX, 1e-9)
        assertEquals(DemoStreet.EXTENSION_WEST_METRES, home.maxX - extension.maxX, 1e-9)
    }

    @Test
    fun `the only rules left untested are about things this street doesn't have`() {
        for (guide in CouncilGuides.all) for (storeys in 1..2) {
            val untested = DemoStreet.assess(guide, 3.0, storeys).untested
            assertTrue(untested.all { it.distance == DistanceKind.WINDOW_TO_BLANK_WALL || it.distance == DistanceKind.WINDOW_TO_OTHER_ROOM })
            assertTrue(untested.none { it.appliesWhen == AppliesWhen.DETACHED })
        }
    }
}
