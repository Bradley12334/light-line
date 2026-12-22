package lightline.demo

import kotlin.math.max
import kotlin.math.min

/** What a box in the street model stands for. The headset app picks its colour from this. */
enum class BoxKind {
    GROUND, ROAD, HOUSE, HOME_BEING_EXTENDED, HABITABLE_WINDOW, OTHER_WINDOW, EXTENSION, HANDLE, CHECK_MARK,

    // Only in the life size view from next door's window.
    ROOM_WALL, ROOM_FLOOR, WINDOW_FRAME, SKY,
}

/**
 * One box in the street model, on the same plan as [DemoStreet]: x runs east, y runs north, in metres.
 * [bottom] and [top] are heights above the ground in metres.
 */
data class SceneBox(
    val id: String,
    val kind: BoxKind,
    val minX: Double,
    val maxX: Double,
    val minY: Double,
    val maxY: Double,
    val bottom: Double,
    val top: Double,
) {
    init {
        require(maxX > minX && maxY > minY && top > bottom) { "Box $id has no size" }
    }

    val width: Double get() = maxX - minX
    val length: Double get() = maxY - minY
    val height: Double get() = top - bottom
    val centreX: Double get() = (minX + maxX) / 2
    val centreY: Double get() = (minY + maxY) / 2
    val centreHeight: Double get() = (bottom + top) / 2
}

/**
 * The demo street as plain boxes, for the 3D volume in the headset app.
 *
 * Two rows of five houses back onto each other across their gardens, with a road in front of the near row.
 * The middle house of the near row is the one being extended. Its neighbour to the west has the kitchen and
 * bathroom windows from [DemoStreet], and the house behind is [DemoStreet.HOUSE_BEHIND_METRES] away.
 */
object DemoStreetScene {
    const val HOUSE_WIDTH_METRES = 5.0
    const val HOUSE_DEPTH_METRES = 8.0
    const val HOUSE_HEIGHT_METRES = 6.0
    const val STOREY_HEIGHT_METRES = 3.0
    const val ROAD_WIDTH_METRES = 6.0
    const val HOUSES_PER_ROW = 5

    private const val GROUND_THICKNESS = 0.2
    private const val ROAD_THICKNESS = 0.05
    private const val HABITABLE_WINDOW_WIDTH = 1.8
    private const val OTHER_WINDOW_WIDTH = 1.2
    private const val WINDOW_SILL = 0.15
    private const val WINDOW_HEIGHT = 1.2
    private const val WINDOW_DEPTH = 0.15
    private const val MARGIN = 1.0
    private const val HANDLE_WIDTH = 2.4
    private const val HANDLE_LENGTH = 0.8
    private const val HANDLE_BOTTOM = 1.1
    private const val HANDLE_TOP = 1.9

    /** West edge of the row. The home being extended starts at x = 0, two houses in. */
    private val rowWest = -2 * HOUSE_WIDTH_METRES
    private val rowEast = rowWest + HOUSES_PER_ROW * HOUSE_WIDTH_METRES
    private val roadSouth = -HOUSE_DEPTH_METRES - ROAD_WIDTH_METRES
    private val backRowNorth = DemoStreet.HOUSE_BEHIND_METRES + HOUSE_DEPTH_METRES

    /** Everything that stays still: ground, road, houses and next door's windows. */
    val fixedBoxes: List<SceneBox> = buildList {
        add(
            SceneBox(
                "ground", BoxKind.GROUND,
                rowWest - MARGIN, rowEast + MARGIN, roadSouth - MARGIN, backRowNorth + MARGIN,
                -GROUND_THICKNESS, 0.0,
            ),
        )
        add(
            SceneBox(
                "road", BoxKind.ROAD,
                rowWest - MARGIN, rowEast + MARGIN, roadSouth, -HOUSE_DEPTH_METRES,
                0.0, ROAD_THICKNESS,
            ),
        )
        for (i in 0 until HOUSES_PER_ROW) {
            val west = rowWest + i * HOUSE_WIDTH_METRES
            val east = west + HOUSE_WIDTH_METRES
            val beingExtended = west == 0.0
            add(
                SceneBox(
                    if (beingExtended) "home being extended" else "near house ${i + 1}",
                    if (beingExtended) BoxKind.HOME_BEING_EXTENDED else BoxKind.HOUSE,
                    west, east, -HOUSE_DEPTH_METRES, 0.0, 0.0, HOUSE_HEIGHT_METRES,
                ),
            )
            add(
                SceneBox(
                    "house behind ${i + 1}", BoxKind.HOUSE,
                    west, east, DemoStreet.HOUSE_BEHIND_METRES, backRowNorth, 0.0, HOUSE_HEIGHT_METRES,
                ),
            )
        }
        // Next door's rear windows, sticking out a little from the wall so they show.
        // Habitable rooms on the ground floor, the rest upstairs.
        DemoStreet.neighbourWindows.forEach { window ->
            val width = if (window.habitable) HABITABLE_WINDOW_WIDTH else OTHER_WINDOW_WIDTH
            val sill = if (window.habitable) WINDOW_SILL + 0.85 else STOREY_HEIGHT_METRES + WINDOW_SILL + 0.85
            add(
                SceneBox(
                    window.label,
                    if (window.habitable) BoxKind.HABITABLE_WINDOW else BoxKind.OTHER_WINDOW,
                    window.midpoint.x - width / 2, window.midpoint.x + width / 2,
                    window.midpoint.y, window.midpoint.y + WINDOW_DEPTH,
                    sill, sill + WINDOW_HEIGHT,
                ),
            )
        }
    }

    /** The rear extension: [DemoStreet.EXTENSION_WIDTH_METRES] wide, [depthMetres] out, one storey high per storey. */
    fun extension(depthMetres: Double, storeys: Int): SceneBox {
        require(storeys >= 1) { "An extension has at least one storey" }
        return SceneBox(
            "extension", BoxKind.EXTENSION,
            0.0, DemoStreet.EXTENSION_WIDTH_METRES, 0.0, depthMetres,
            0.0, storeys * STOREY_HEIGHT_METRES,
        )
    }

    /** The bar you pinch and pull, on the garden end of the extension. It isn't part of the building. */
    fun handle(depthMetres: Double): SceneBox {
        val centre = DemoStreet.EXTENSION_WIDTH_METRES / 2
        return SceneBox(
            "handle", BoxKind.HANDLE,
            centre - HANDLE_WIDTH / 2, centre + HANDLE_WIDTH / 2, depthMetres, depthMetres + HANDLE_LENGTH,
            HANDLE_BOTTOM, HANDLE_TOP,
        )
    }

    /** The space the whole street takes up, so the app can scale it to fit its volume. */
    val bounds: SceneBox by lazy {
        val boxes = fixedBoxes + extension(DemoStreet.MAX_DEPTH_METRES, 2)
        SceneBox(
            "bounds", BoxKind.GROUND,
            boxes.minOf { it.minX }, boxes.maxOf { it.maxX },
            boxes.minOf { it.minY }, boxes.maxOf { it.maxY },
            boxes.minOf { it.bottom }, boxes.maxOf { it.top },
        )
    }

    /** Largest scale (model metres per real metre) that fits the street in a box of the given size. */
    fun fitScale(planWidth: Double, planLength: Double, height: Double): Double {
        require(planWidth > 0 && planLength > 0 && height > 0) { "The space to fit has no size" }
        return min(min(planWidth / bounds.width, planLength / bounds.length), height / max(bounds.height, 1e-9))
    }
}
