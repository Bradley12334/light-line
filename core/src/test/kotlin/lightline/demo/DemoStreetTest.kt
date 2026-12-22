package lightline.demo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DemoStreetTest {
    @Test
    fun `start position matches the demo script`() {
        val result = DemoStreet.assess(DemoStreet.START_DEPTH_METRES, storeys = 2)
        assertFalse(result.passes)
        assertEquals(1.2, result.lightLines.single().overshootMetres, 1e-9)
        assertTrue(result.depth.flagged)
        val backToBack = assertNotNull(result.backToBack)
        assertEquals(20.4, backToBack.distanceMetres, 1e-9)
        assertTrue(backToBack.passes)
    }

    @Test
    fun `switching to single storey passes at the same depth`() {
        assertTrue(DemoStreet.assess(DemoStreet.START_DEPTH_METRES, storeys = 1).passes)
    }

    @Test
    fun `sliding the two storey extension back to 3_4 m passes`() {
        assertTrue(DemoStreet.assess(3.4, storeys = 2).passes)
    }

    @Test
    fun `back to back distance shrinks as the extension gets deeper`() {
        val backToBack = assertNotNull(DemoStreet.assess(DemoStreet.MAX_DEPTH_METRES, storeys = 2).backToBack)
        assertEquals(19.0, backToBack.distanceMetres, 1e-9)
        assertFalse(backToBack.passes)
    }
}
