package lightline.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PolygonTest {
    private val rectangle = listOf(Vec2(0.0, 0.0), Vec2(4.0, 0.0), Vec2(4.0, 3.0), Vec2(0.0, 3.0))

    @Test
    fun `area of a 4 by 3 rectangle is 12 either way round`() {
        assertEquals(12.0, Polygon(rectangle).area, 1e-9)
        assertEquals(12.0, Polygon(rectangle.reversed()).area, 1e-9)
        assertTrue(Polygon(rectangle).signedArea > 0.0)
        assertTrue(Polygon(rectangle.reversed()).signedArea < 0.0)
    }

    @Test
    fun `area of an L shaped footprint`() {
        // 6 by 4 with a 2 by 2 corner taken out
        val shape = Polygon(
            listOf(Vec2(0.0, 0.0), Vec2(6.0, 0.0), Vec2(6.0, 2.0), Vec2(4.0, 2.0), Vec2(4.0, 4.0), Vec2(0.0, 4.0)),
        )
        assertEquals(20.0, shape.area, 1e-9)
    }

    @Test
    fun `fromWall builds a rectangle out from the wall`() {
        val shape = Polygon.fromWall(Vec2(2.0, 0.0), Vec2(6.0, 0.0), outward = Vec2(0.0, 1.0), depth = 3.0)
        val expected = listOf(Vec2(2.0, 0.0), Vec2(6.0, 0.0), Vec2(6.0, 3.0), Vec2(2.0, 3.0))
        expected.zip(shape.vertices).forEach { (want, got) -> assertTrue(want.isCloseTo(got), "$want vs $got") }
        assertEquals(12.0, shape.area, 1e-9)
    }

    @Test
    fun `fromWall stays square to the wall when the facing is skewed`() {
        val shape = Polygon.fromWall(Vec2(0.0, 0.0), Vec2(4.0, 0.0), outward = Vec2(1.0, 1.0), depth = 2.0)
        assertTrue(shape.vertices[2].isCloseTo(Vec2(4.0, 2.0)))
        assertEquals(8.0, shape.area, 1e-9)
    }

    @Test
    fun `translated moves every corner`() {
        val moved = Polygon(rectangle).translated(Vec2(10.0, -5.0))
        assertTrue(moved.vertices[0].isCloseTo(Vec2(10.0, -5.0)))
        assertTrue(moved.vertices[2].isCloseTo(Vec2(14.0, -2.0)))
        assertEquals(12.0, moved.area, 1e-9)
    }

    @Test
    fun `rejects too few corners and flat shapes`() {
        assertFailsWith<IllegalArgumentException> { Polygon(listOf(Vec2(0.0, 0.0), Vec2(1.0, 0.0))) }
        assertFailsWith<IllegalArgumentException> {
            Polygon(listOf(Vec2(0.0, 0.0), Vec2(1.0, 0.0), Vec2(2.0, 0.0)))
        }
    }
}
