package lightline.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PrismTest {
    private val triangle = listOf(Vec2(0.0, 0.0), Vec2(4.0, 0.0), Vec2(0.0, 3.0))

    /** The volume the triangles enclose. It only comes out positive and exact if they are closed and face outwards. */
    private fun volume(prism: Prism): Double = prism.triangles.chunked(3).sumOf { (i, j, k) ->
        val a = prism.points[i]
        val b = prism.points[j]
        val c = prism.points[k]
        (a.x * (b.y * c.height - b.height * c.y) -
            a.y * (b.x * c.height - b.height * c.x) +
            a.height * (b.x * c.y - b.y * c.x)) / 6
    }

    @Test
    fun `a prism is closed and faces outwards whichever way round its corners go`() {
        assertEquals(12.0, volume(Prism.of(Polygon(triangle), 1.0, 3.0)), 1e-9)
        assertEquals(12.0, volume(Prism.of(Polygon(triangle.reversed()), 1.0, 3.0)), 1e-9)
    }

    @Test
    fun `a wall follows its line at the thickness asked for`() {
        val wall = Prism.wall(Segment(Vec2(1.0, 1.0), Vec2(4.0, 5.0)), thickness = 0.2, bottom = 0.0, top = 2.0)
        assertEquals(5.0 * 0.2 * 2.0, volume(wall), 1e-9)
        assertTrue(wall.triangles.all { it in wall.points.indices })
    }

    @Test
    fun `a prism with no height is refused`() {
        assertFailsWith<IllegalArgumentException> { Prism.of(Polygon(triangle), 1.0, 1.0) }
    }
}
