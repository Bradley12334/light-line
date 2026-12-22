package lightline.rules

import lightline.geometry.Polygon
import lightline.geometry.Vec2
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LightLineRuleTest {
    // The neighbour's kitchen window is at the origin, looking north up the garden.
    private val kitchen = NeighbourWindow("Kitchen window", midpoint = Vec2(0.0, 0.0), facing = Vec2(0.0, 1.0), widthMetres = 1.8)

    // An extension next door that starts 2 m east of the window, 4 m wide.
    private fun extension(depth: Double) =
        Polygon.fromWall(Vec2(2.0, 0.0), Vec2(6.0, 0.0), outward = Vec2(0.0, 1.0), depth = depth)

    @Test
    fun `extension that reaches exactly to the 45 degree line passes`() {
        val result = LightLineRule.check(extension(2.0), kitchen, LightLineTest(45.0))
        assertTrue(result.passes)
        assertEquals(0.0, result.overshootMetres, 1e-9)
    }

    @Test
    fun `overshoot is how much too deep the extension is`() {
        val result = LightLineRule.check(extension(3.2), kitchen, LightLineTest(45.0))
        assertFalse(result.passes)
        assertEquals(1.2, result.overshootMetres, 1e-9)
    }

    @Test
    fun `60 degree line gives a single storey extension more depth`() {
        // 2 m away at 60 degrees allows 2 x tan 60, about 3.46 m
        assertTrue(LightLineRule.check(extension(3.2), kitchen, LightLineTest(60.0)).passes)
        val tooDeep = LightLineRule.check(extension(4.0), kitchen, LightLineTest(60.0))
        assertFalse(tooDeep.passes)
        assertEquals(4.0 - 2.0 * sqrt(3.0), tooDeep.overshootMetres, 1e-9)
    }

    @Test
    fun `works the same on the other side of the window`() {
        val west = Polygon.fromWall(Vec2(-6.0, 0.0), Vec2(-2.0, 0.0), outward = Vec2(0.0, 1.0), depth = 3.2)
        assertEquals(1.2, LightLineRule.check(west, kitchen, LightLineTest(45.0)).overshootMetres, 1e-9)
    }

    @Test
    fun `anything behind the window wall passes`() {
        val behind = Polygon.fromWall(Vec2(-3.0, -1.0), Vec2(3.0, -1.0), outward = Vec2(0.0, -1.0), depth = 3.0)
        assertTrue(LightLineRule.check(behind, kitchen, LightLineTest(45.0)).passes)
    }

    @Test
    fun `catches a block straight in front of the window`() {
        // Corners are 4 m past the line, but the far edge right in front of the window is 5 m past it.
        val block = Polygon(listOf(Vec2(-1.0, 3.0), Vec2(1.0, 3.0), Vec2(1.0, 5.0), Vec2(-1.0, 5.0)))
        assertEquals(5.0, LightLineRule.check(block, kitchen, LightLineTest(45.0)).overshootMetres, 1e-9)
    }

    @Test
    fun `result does not change when the whole plan is turned and moved`() {
        val turn = Math.toRadians(30.0)
        val shift = Vec2(471_250.0, 173_480.0) // grid sized coordinates
        fun move(p: Vec2) = p.rotated(turn) + shift

        val window = NeighbourWindow("Kitchen window", move(Vec2(0.0, 0.0)), facing = Vec2(0.0, 1.0).rotated(turn), widthMetres = 1.8)
        val footprint = Polygon(extension(3.2).vertices.map(::move))
        assertEquals(1.2, LightLineRule.check(footprint, window, LightLineTest(45.0)).overshootMetres, 1e-6)
    }

    @Test
    fun `rule lines run out from the window at the right angle`() {
        val (east, west) = LightLineRule.lines(kitchen, LightLineTest(45.0))
        val h = sqrt(0.5)
        assertTrue(east.direction.isCloseTo(Vec2(h, h), 1e-9))
        assertTrue(west.direction.isCloseTo(Vec2(-h, h), 1e-9))
        assertEquals(kitchen.midpoint, east.origin)
        assertTrue(east.pointAt(sqrt(2.0)).isCloseTo(Vec2(1.0, 1.0), 1e-9))
    }

    @Test
    fun `angle must be between 0 and 90 degrees`() {
        assertFailsWith<IllegalArgumentException> { LightLineRule.check(extension(2.0), kitchen, LightLineTest(90.0)) }
        assertFailsWith<IllegalArgumentException> { LightLineRule.check(extension(2.0), kitchen, LightLineTest(0.0)) }
    }

    @Test
    fun `a line from the window's nearest edge leaves less room than one from its middle`() {
        // The edge is 0.9 m nearer, so 1.1 m is as deep as it can go at 45 degrees
        val fromEdge = LightLineTest(45.0, fromNearestEdge = true)
        assertTrue(LightLineRule.check(extension(1.1), kitchen, fromEdge).passes)
        assertEquals(0.9, LightLineRule.check(extension(2.0), kitchen, fromEdge).overshootMetres, 1e-9)
        val west = Polygon.fromWall(Vec2(-6.0, 0.0), Vec2(-2.0, 0.0), outward = Vec2(0.0, 1.0), depth = 2.0)
        assertEquals(0.9, LightLineRule.check(west, kitchen, fromEdge).overshootMetres, 1e-9)
    }

    @Test
    fun `an allowance past the line is taken off, and moves where the line starts`() {
        val test = LightLineTest(45.0, fromNearestEdge = true, allowedPastMetres = 3.0)
        assertTrue(LightLineRule.check(extension(4.1), kitchen, test).passes)
        assertEquals(0.4, LightLineRule.check(extension(4.5), kitchen, test).overshootMetres, 1e-9)
        val (east, west) = LightLineRule.lines(kitchen, test)
        assertTrue(east.origin.isCloseTo(Vec2(0.9, 3.0)))
        assertTrue(west.origin.isCloseTo(Vec2(-0.9, 3.0)))
    }

    @Test
    fun `a block in front of part of a wide window is measured at the window's edge`() {
        // It spans the window's east edge, where the line starts, but neither corner is there
        val slanted = Polygon(listOf(Vec2(0.0, 1.0), Vec2(3.0, 1.0), Vec2(3.0, 4.0), Vec2(0.0, 2.0)))
        val result = LightLineRule.check(slanted, kitchen, LightLineTest(60.0, fromNearestEdge = true))
        assertEquals(2.0 + 0.9 * 2.0 / 3.0, result.overshootMetres, 1e-9)
    }
}
