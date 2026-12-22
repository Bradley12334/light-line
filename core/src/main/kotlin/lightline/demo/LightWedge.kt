package lightline.demo

import lightline.geometry.Polygon
import lightline.geometry.Prism
import lightline.geometry.Segment
import lightline.rules.LightLineResult

/**
 * The space in front of a neighbour's window that the extension has to stay out of, as solids to draw.
 *
 * The rule's wedge has no far end, so the drawing stops [REACH_METRES] out from the window wall. That is further
 * than the deepest extension on the demo street, so what you see always agrees with the check.
 */
class LightWedge(result: LightLineResult) {
    /** The wedge's two edges, from where the council starts its light lines outwards. */
    val edges: List<Segment> = result.lines.map { line ->
        val distance = (REACH_METRES - result.test.allowedPastMetres) / (line.direction dot result.window.outward)
        Segment(line.origin, line.pointAt(distance))
    }

    /**
     * Where the council lets an extension go some way past the line, the line starts that far out from the window.
     * These join it back to the window, so you can see where it is measured from. Empty for most rules.
     */
    val leads: List<Segment> = if (result.test.allowedPastMetres > 0.0) {
        edges.map { Segment(it.start - result.window.outward * result.test.allowedPastMetres, it.start) }
    } else {
        emptyList()
    }

    private val drawn = edges + leads

    /** The wedge on the plan. Its inner end is a point when both lines start at the window's middle. */
    val footprint = Polygon(
        listOf(edges[0].start, edges[0].end, edges[1].end) +
            if (result.test.fromNearestEdge) listOf(edges[1].start) else emptyList(),
    )

    /** The glow on the ground between the lines. */
    val floor: Prism = Prism.of(footprint, FLOOR_BOTTOM, FLOOR_TOP)

    /** A faint sheet of light under each line, so you can see where it stands on the ground. */
    val sheets: List<Prism> = drawn.map { Prism.wall(it, SHEET_THICKNESS, FLOOR_TOP, BEAM_BOTTOM) }

    /** The light lines, level with the middle of the window. */
    val beams: List<Prism> = drawn.map { Prism.wall(it, BEAM_THICKNESS, BEAM_BOTTOM, BEAM_TOP) }

    companion object {
        const val REACH_METRES = 7.0

        // Clear of the ground, so the two surfaces don't flicker through each other.
        private const val FLOOR_BOTTOM = 0.06
        private const val FLOOR_TOP = 0.12
        private const val SHEET_THICKNESS = 0.04
        private const val BEAM_THICKNESS = 0.16
        private const val BEAM_BOTTOM = 1.52
        private const val BEAM_TOP = 1.68
    }
}
