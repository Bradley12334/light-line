package lightline.demo

import kotlin.test.Test
import kotlin.test.assertEquals

class DepthDragTest {
    @Test
    fun `pulling out makes it deeper and pushing in makes it shallower`() {
        val drag = DepthDrag(3.0)
        assertEquals(4.5, drag.moveBy(1.5), 1e-9)
        assertEquals(2.5, drag.moveBy(-2.0), 1e-9)
    }

    @Test
    fun `it stops at the limits and waits for the hand to come back`() {
        val drag = DepthDrag(5.0)
        assertEquals(DemoStreet.MAX_DEPTH_METRES, drag.moveBy(3.0))
        assertEquals(DemoStreet.MAX_DEPTH_METRES, drag.moveBy(-1.5), "the hand is still past the limit")
        assertEquals(5.5, drag.moveBy(-1.0), 1e-9)
        assertEquals(DemoStreet.MIN_DEPTH_METRES, drag.moveBy(-20.0))
    }

    @Test
    fun `a bad reading from the headset changes nothing`() {
        assertEquals(3.0, DepthDrag(3.0).moveBy(Double.NaN))
    }

    @Test
    fun `the handle sits on the garden end of the extension`() {
        for (depth in listOf(DemoStreet.MIN_DEPTH_METRES, DemoStreet.MAX_DEPTH_METRES)) {
            assertEquals(DemoStreetScene.extension(depth, 2).maxY, DemoStreetScene.handle(depth).minY)
            assertEquals(DemoStreetScene.extension(depth, 2).centreX, DemoStreetScene.handle(depth).centreX, 1e-9)
        }
    }
}
