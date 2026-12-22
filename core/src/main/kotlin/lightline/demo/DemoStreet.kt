package lightline.demo

import lightline.geometry.Polygon
import lightline.geometry.Vec2
import lightline.rules.Assessment
import lightline.rules.NeighbourWindow
import lightline.rules.Proposal
import lightline.rules.ReadingAssessor
import lightline.rules.RearWall

/**
 * A fixed street scene for the first version of the app and the demo video, until real map data is loaded.
 *
 * The house being extended has its rear wall along y = 0, facing north up the garden. The extension is 4 m wide
 * and starts at x = 0. Next door's kitchen window is 3.4 m to the west, and their bathroom window is closer.
 * The house behind is 25 m away, so a two storey extension deeper than 5 m leaves less than 20 m back to back.
 */
object DemoStreet {
    const val START_DEPTH_METRES = 4.6
    const val MIN_DEPTH_METRES = 1.0
    const val MAX_DEPTH_METRES = 6.0
    const val EXTENSION_WIDTH_METRES = 4.0
    const val HOUSE_BEHIND_METRES = 25.0

    private val north = Vec2(0.0, 1.0)

    val rearWall = RearWall(pointOnWall = Vec2(0.0, 0.0), facing = north)

    val neighbourWindows = listOf(
        NeighbourWindow("Kitchen window", Vec2(-3.4, 0.0), north),
        NeighbourWindow("Bathroom window", Vec2(-1.0, 0.0), north, habitable = false),
    )

    fun proposal(depthMetres: Double, storeys: Int): Proposal = Proposal(
        footprint = Polygon.fromWall(Vec2(0.0, 0.0), Vec2(EXTENSION_WIDTH_METRES, 0.0), north, depthMetres),
        storeys = storeys,
        rearWall = rearWall,
    )

    fun assess(depthMetres: Double, storeys: Int): Assessment {
        val proposal = proposal(depthMetres, storeys)
        return ReadingAssessor.assess(
            proposal,
            neighbourWindows,
            backToBackMetres = HOUSE_BEHIND_METRES - proposal.depthMetres,
        )
    }
}
