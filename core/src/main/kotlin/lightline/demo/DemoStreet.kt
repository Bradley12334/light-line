package lightline.demo

import lightline.geometry.Polygon
import lightline.geometry.Vec2
import lightline.rules.AppliesWhen
import lightline.rules.Assessment
import lightline.rules.CouncilAssessor
import lightline.rules.CouncilGuide
import lightline.rules.DistanceKind
import lightline.rules.NeighbourWindow
import lightline.rules.Proposal
import lightline.rules.RearWall
import lightline.rules.Site

/**
 * A fixed street scene for the first version of the app and the demo video, until real map data is loaded.
 *
 * The house being extended is in a terrace. Its rear wall runs along y = 0, facing north up the garden, from x = 0 to
 * x = 5. The extension is 3 m wide in the middle of it, so there is a 1 m gap to the boundary on each side.
 * The middle of next door's kitchen window is 3.4 m west of the extension, and their bathroom window is closer.
 * The kitchen has a dining table in it, because Kirklees only counts a kitchen as a habitable room if it does.
 *
 * The house behind is 25 m away, with the fence half way. Both have habitable rooms facing each other.
 */
object DemoStreet {
    const val START_DEPTH_METRES = 4.6
    const val MIN_DEPTH_METRES = 1.0
    const val MAX_DEPTH_METRES = 6.0
    const val EXTENSION_WEST_METRES = 1.0
    const val EXTENSION_WIDTH_METRES = 3.0
    const val EXTENSION_EAST_METRES = EXTENSION_WEST_METRES + EXTENSION_WIDTH_METRES
    const val HOUSE_BEHIND_METRES = 25.0
    const val GARDEN_FENCE_METRES = HOUSE_BEHIND_METRES / 2
    const val KITCHEN_WINDOW_WIDTH_METRES = 1.8
    const val BATHROOM_WINDOW_WIDTH_METRES = 1.2

    private val north = Vec2(0.0, 1.0)

    val rearWall = RearWall(pointOnWall = Vec2(0.0, 0.0), facing = north)

    val neighbourWindows = listOf(
        NeighbourWindow("Kitchen diner window", Vec2(-2.4, 0.0), north, KITCHEN_WINDOW_WIDTH_METRES),
        NeighbourWindow("Bathroom window", Vec2(-1.0, 0.0), north, BATHROOM_WINDOW_WIDTH_METRES, habitable = false),
    )

    fun proposal(depthMetres: Double, storeys: Int): Proposal = Proposal(
        footprint = Polygon.fromWall(
            Vec2(EXTENSION_WEST_METRES, 0.0), Vec2(EXTENSION_EAST_METRES, 0.0), north, depthMetres,
        ),
        storeys = storeys,
        rearWall = rearWall,
    )

    /** The street with an extension this deep in place. */
    private fun site(depthMetres: Double) = Site(
        windows = neighbourWindows,
        distances = mapOf(
            DistanceKind.BACK_TO_BACK to HOUSE_BEHIND_METRES - depthMetres,
            DistanceKind.WINDOW_TO_WINDOW to HOUSE_BEHIND_METRES - depthMetres,
            DistanceKind.WINDOW_TO_BOUNDARY to GARDEN_FENCE_METRES - depthMetres,
            DistanceKind.SIDE_TO_BOUNDARY to EXTENSION_WEST_METRES,
        ),
        conditions = setOf(AppliesWhen.TERRACED_OR_SEMI),
    )

    fun assess(guide: CouncilGuide, depthMetres: Double, storeys: Int): Assessment {
        val proposal = proposal(depthMetres, storeys)
        return CouncilAssessor.assess(guide, proposal, site(proposal.depthMetres))
    }
}
