package lightline.demo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DemoStreetSceneTest {
    private val boxes = DemoStreetScene.fixedBoxes

    @Test
    fun `the street has two rows of five houses and one home being extended`() {
        assertEquals(9, boxes.count { it.kind == BoxKind.HOUSE })
        val home = boxes.single { it.kind == BoxKind.HOME_BEING_EXTENDED }
        assertEquals(0.0, home.minX)
        assertEquals(0.0, home.maxY, "its rear wall is on y = 0, like the rules engine's demo street")
    }

    @Test
    fun `the house behind is where the back to back check expects it`() {
        val behind = boxes.filter { it.kind == BoxKind.HOUSE && it.minY > 0 }
        assertEquals(5, behind.size)
        assertTrue(behind.all { it.minY == DemoStreet.HOUSE_BEHIND_METRES })
    }

    @Test
    fun `next door's windows sit on the rear wall at the rules engine's positions`() {
        val windows = boxes.filter { it.kind == BoxKind.HABITABLE_WINDOW || it.kind == BoxKind.OTHER_WINDOW }
        assertEquals(DemoStreet.neighbourWindows.size, windows.size)
        DemoStreet.neighbourWindows.forEach { window ->
            val box = windows.single { it.id == window.label }
            assertEquals(window.midpoint.x, box.centreX, 1e-9)
            assertEquals(0.0, box.minY)
            assertEquals(window.habitable, box.kind == BoxKind.HABITABLE_WINDOW)
        }
    }

    @Test
    fun `the extension matches the footprint the rules engine checks`() {
        val box = DemoStreetScene.extension(4.6, storeys = 2)
        val footprint = DemoStreet.proposal(4.6, storeys = 2).footprint.vertices
        assertEquals(footprint.minOf { it.x }, box.minX, 1e-9)
        assertEquals(footprint.maxOf { it.x }, box.maxX, 1e-9)
        assertEquals(footprint.minOf { it.y }, box.minY, 1e-9)
        assertEquals(footprint.maxOf { it.y }, box.maxY, 1e-9)
        assertEquals(6.0, box.height)
        assertEquals(3.0, DemoStreetScene.extension(4.6, storeys = 1).height)
    }

    @Test
    fun `the extension does not overlap any house`() {
        val ext = DemoStreetScene.extension(DemoStreet.MAX_DEPTH_METRES, storeys = 2)
        boxes.filter { it.kind == BoxKind.HOUSE || it.kind == BoxKind.HOME_BEING_EXTENDED }.forEach {
            val overlaps = ext.minX < it.maxX && ext.maxX > it.minX && ext.minY < it.maxY && ext.maxY > it.minY
            assertTrue(!overlaps, "extension overlaps ${it.id}")
        }
    }

    @Test
    fun `fit scale keeps the whole street inside the space`() {
        val scale = DemoStreetScene.fitScale(0.8, 0.45, 0.25)
        val b = DemoStreetScene.bounds
        assertTrue(b.width * scale <= 0.8 + 1e-9)
        assertTrue(b.length * scale <= 0.45 + 1e-9)
        assertTrue(b.height * scale <= 0.25 + 1e-9)
    }
}
