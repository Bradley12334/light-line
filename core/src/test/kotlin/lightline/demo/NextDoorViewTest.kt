package lightline.demo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NextDoorViewTest {
    private val eye = NextDoorView.standing

    /** Whether a point outside can be seen from the kitchen without a wall in the way. */
    private fun visible(x: Double, y: Double, height: Double): Boolean {
        val rise = height - NextDoorView.EYE_HEIGHT_METRES
        return NextDoorView.room.none { box ->
            // Clip the sight line against the box, one direction at a time.
            var from = 0.0
            var to = 1.0
            fun clip(start: Double, travel: Double, low: Double, high: Double) {
                if (travel == 0.0) {
                    if (start < low || start > high) to = -1.0
                } else {
                    val a = (low - start) / travel
                    val b = (high - start) / travel
                    from = maxOf(from, minOf(a, b))
                    to = minOf(to, maxOf(a, b))
                }
            }
            clip(eye.x, x - eye.x, box.minX, box.maxX)
            clip(eye.y, y - eye.y, box.minY, box.maxY)
            clip(NextDoorView.EYE_HEIGHT_METRES, rise, box.bottom, box.top)
            from < to
        }
    }

    @Test
    fun `you stand indoors in the middle of the kitchen window the rules test`() {
        val window = DemoStreet.neighbourWindows.single { it.habitable }
        assertEquals(window.midpoint.x, eye.x)
        assertTrue(eye.y < -NextDoorView.WALL_THICKNESS_METRES, "behind the wall, not in it")
        assertTrue(NextDoorView.EYE_HEIGHT_METRES in NextDoorView.window.bottom..NextDoorView.window.top)
        val solid = NextDoorView.room.filter { it.kind != BoxKind.ROOM_FLOOR }
        assertTrue(solid.none { eye.x in it.minX..it.maxX && eye.y in it.minY..it.maxY && it.bottom < 2.0 })
    }

    @Test
    fun `the extension's garden corner is in view at every depth that crosses the 45 degree line`() {
        for (tenths in 27..60) {
            assertTrue(visible(0.0, tenths / 10.0, 1.6), "hidden at ${tenths / 10.0} m")
        }
    }

    @Test
    fun `the start of the crossing part is in view whenever the light line is crossed`() {
        for (storeys in 1..2) for (tenths in 10..60) {
            val depth = tenths / 10.0
            val crossing = NextDoorView.crossing(DemoStreet.assess(depth, storeys)) ?: continue
            assertTrue(visible(0.0, depth - crossing.out, 1.6), "$storeys storeys, $depth m")
        }
    }

    @Test
    fun `walls hide what the window doesn't show`() {
        assertTrue(!visible(0.0, 0.5, 1.6))
        assertTrue(!visible(eye.x, 1.0, 0.0))
    }

    @Test
    fun `the red part is there exactly when the light line check fails`() {
        for (storeys in 1..2) for (tenths in 10..60) {
            val assessment = DemoStreet.assess(tenths / 10.0, storeys)
            assertEquals(!assessment.lightLines.single().passes, NextDoorView.crossing(assessment) != null)
        }
    }

    @Test
    fun `the red part runs from the light line to the garden corner`() {
        assertNull(NextDoorView.crossing(DemoStreet.assess(3.4, 2)))
        val two = assertNotNull(NextDoorView.crossing(DemoStreet.assess(4.6, 2)))
        assertEquals(1.2, two.out, 1e-9)
        assertEquals(1.2, two.across, 1e-9)
        assertEquals(6.0, two.height)
        val one = assertNotNull(NextDoorView.crossing(DemoStreet.assess(6.0, 1)))
        // Its slanted side lies on the 60 degree line from the window.
        assertEquals(Math.sqrt(3.0), one.out / one.across, 1e-9)
        assertEquals(3.0, one.height)
    }

    @Test
    fun `outside is the same street without the house you are in`() {
        assertTrue(NextDoorView.outside.none { eye.x in it.minX..it.maxX && eye.y in it.minY..it.maxY && it.top > 0.0 })
        assertEquals(8, NextDoorView.outside.count { it.kind == BoxKind.HOUSE })
        assertEquals(1, NextDoorView.outside.count { it.kind == BoxKind.HOME_BEING_EXTENDED })
        NextDoorView.outside.forEach {
            assertTrue(it.minX > NextDoorView.sky.minX && it.maxX < NextDoorView.sky.maxX, it.id)
            assertTrue(it.minY > NextDoorView.sky.minY && it.maxY < NextDoorView.sky.maxY, it.id)
        }
    }
}
