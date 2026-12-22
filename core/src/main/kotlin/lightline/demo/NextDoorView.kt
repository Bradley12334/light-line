package lightline.demo

import lightline.geometry.Prism
import lightline.geometry.Polygon
import lightline.geometry.Vec2
import lightline.rules.Assessment
import lightline.rules.LightLineRule
import kotlin.math.min
import kotlin.math.tan

/**
 * The view from next door's kitchen window at life size, on the same plan and in the same metres as [DemoStreet].
 *
 * You stand in the kitchen just behind the middle of the window, looking straight out over the gardens (north).
 * The extension is on your right. The part of it past the light line is drawn in red or amber, so you can see what the
 * rule is about from where the neighbour stands. This shows what blocks the view. It doesn't simulate daylight.
 */
object NextDoorView {
    /** How far out from the rear wall's outside face you stand. Negative is indoors. */
    private const val STANDING_AT = -0.85

    /** A standing adult's eyes, about. The view opens with the floor this far below yours, even if you are sitting. */
    const val EYE_HEIGHT_METRES = 1.6

    const val ROOM_HEIGHT_METRES = 2.5
    const val WALL_THICKNESS_METRES = 0.2
    private const val ROOM_LENGTH = 4.0
    private const val FLOOR_THICKNESS = 0.05
    private const val FRAME = 0.05
    private const val LAWN_MARGIN = 60.0
    private const val SKY_SIZE = 240.0

    private const val LINE_WIDTH = 0.08
    private const val GLOW_BOTTOM = 0.03
    private const val GLOW_TOP = 0.05
    private const val LINE_TOP = 0.08

    /** How far the red part stands proud of the extension, so the two surfaces don't flicker through each other. */
    private const val PROUD = 0.03

    val window: SceneBox = DemoStreetScene.fixedBoxes.single { it.kind == BoxKind.HABITABLE_WINDOW }

    /** Where your feet are on the plan. */
    val standing: Vec2 = Vec2(window.centreX, STANDING_AT)

    private val nextDoor: SceneBox = DemoStreetScene.fixedBoxes.single {
        it.kind == BoxKind.HOUSE && it.minY < 0 && window.centreX > it.minX && window.centreX < it.maxX
    }

    /** The kitchen you stand in. It replaces next door's solid box, with a real hole where the window is. */
    val room: List<SceneBox> = buildList {
        val west = nextDoor.minX
        val east = nextDoor.maxX
        val inside = -WALL_THICKNESS_METRES
        val back = inside - ROOM_LENGTH
        val top = ROOM_HEIGHT_METRES
        fun wall(id: String, minX: Double, maxX: Double, minY: Double, maxY: Double, bottom: Double, upTo: Double) =
            add(SceneBox(id, BoxKind.ROOM_WALL, minX, maxX, minY, maxY, bottom, upTo))
        // The wall with the window in it, as four pieces round the hole.
        wall("wall left of window", west, window.minX, inside, 0.0, 0.0, top)
        wall("wall right of window", window.maxX, east, inside, 0.0, 0.0, top)
        wall("wall under window", window.minX, window.maxX, inside, 0.0, 0.0, window.bottom)
        wall("wall over window", window.minX, window.maxX, inside, 0.0, window.top, top)
        wall("left wall", west, west + WALL_THICKNESS_METRES, back, inside, 0.0, top)
        wall("right wall", east - WALL_THICKNESS_METRES, east, back, inside, 0.0, top)
        wall("back wall", west, east, back - WALL_THICKNESS_METRES, back, 0.0, top)
        wall("ceiling", west, east, back - WALL_THICKNESS_METRES, 0.0, top, top + WALL_THICKNESS_METRES)
        add(SceneBox("kitchen floor", BoxKind.ROOM_FLOOR, west, east, back, inside, 0.0, FLOOR_THICKNESS))

        // A frame lining the hole. It is thin, so it hardly narrows the view.
        fun frame(id: String, minX: Double, maxX: Double, bottom: Double, upTo: Double) =
            add(SceneBox(id, BoxKind.WINDOW_FRAME, minX, maxX, inside - 0.02, 0.02, bottom, upTo))
        frame("frame left", window.minX, window.minX + FRAME, window.bottom, window.top)
        frame("frame right", window.maxX - FRAME, window.maxX, window.bottom, window.top)
        frame("sill", window.minX + FRAME, window.maxX - FRAME, window.bottom, window.bottom + FRAME)
        frame("frame top", window.minX + FRAME, window.maxX - FRAME, window.top - FRAME, window.top)
    }

    /** The street outside. Next door's own house and windows are left out, because you are standing in it. */
    val outside: List<SceneBox> = DemoStreetScene.fixedBoxes.filter {
        it.id != nextDoor.id && it.kind != BoxKind.HABITABLE_WINDOW && it.kind != BoxKind.OTHER_WINDOW &&
            it.kind != BoxKind.GROUND
    } + DemoStreetScene.fixedBoxes.single { it.kind == BoxKind.GROUND }.let {
        // At life size the street's edge would be a cliff, so the grass carries on.
        it.copy(
            minX = it.minX - LAWN_MARGIN, maxX = it.maxX + LAWN_MARGIN,
            minY = it.minY - LAWN_MARGIN, maxY = it.maxY + LAWN_MARGIN,
        )
    }

    /** One big plain box round everything, seen from inside. */
    val sky: SceneBox = SceneBox(
        "sky", BoxKind.SKY,
        standing.x - SKY_SIZE / 2, standing.x + SKY_SIZE / 2, standing.y - SKY_SIZE / 2, standing.y + SKY_SIZE / 2,
        -SKY_SIZE / 2, SKY_SIZE / 2,
    )

    /**
     * The part of the extension past the light line. It is a triangle at the near garden corner: [across] is how far
     * it reaches along the extension's end, and [out] how far it runs back down its side.
     *
     * When the line gets as far as the extension's other side, the whole of the garden end is past it too. That is
     * [endLength] metres long, and the triangle sits behind it.
     */
    data class Crossing(val across: Double, val out: Double, val endLength: Double, val height: Double) {
        /** The triangle's square corner, a little outside the extension. */
        fun corner(depthMetres: Double) = Vec2(
            DemoStreet.EXTENSION_WEST_METRES - PROUD,
            if (endLength > 0.0) depthMetres - endLength else depthMetres + PROUD,
        )
        val drawnAcross: Double get() = across + PROUD
        val drawnOut: Double get() = out + PROUD
        val drawnHeight: Double get() = height + PROUD

        /** The garden end, or null when only the triangle is past the line. */
        fun end(depthMetres: Double): SceneBox? = if (endLength <= 0.0) null else SceneBox(
            "end past the light line", BoxKind.EXTENSION,
            DemoStreet.EXTENSION_WEST_METRES - PROUD, DemoStreet.EXTENSION_EAST_METRES + PROUD,
            depthMetres - endLength, depthMetres + PROUD, 0.0, drawnHeight,
        )
    }

    /** Null when the extension stays behind the light line. */
    fun crossing(assessment: Assessment): Crossing? {
        val line = assessment.lightLines.single().line
        if (line.passes) return null
        val slope = tan(Math.toRadians(line.angleFromWallDegrees))
        val across = min(line.overshootMetres / slope, DemoStreet.EXTENSION_WIDTH_METRES)
        val out = across * slope
        val end = line.overshootMetres - out
        return Crossing(
            across = across,
            out = out,
            // Under a millimetre there is nothing to draw.
            endLength = if (end > LightLineRule.TOLERANCE_METRES) end else 0.0,
            height = assessment.proposal.storeys * DemoStreetScene.STOREY_HEIGHT_METRES,
        )
    }

    /** One metre each way, with its square corner at the origin, running east and back towards the house. */
    val unitCrossing: Prism = Prism.of(Polygon(listOf(Vec2(0.0, 0.0), Vec2(1.0, 0.0), Vec2(0.0, -1.0))), 0.0, 1.0)

    /** The glow on the grass between the light lines. */
    fun glow(wedge: LightWedge): Prism = Prism.of(wedge.footprint, GLOW_BOTTOM, GLOW_TOP)

    /** The light lines on the grass. Thinner than in the model, where they have to show at a small scale. */
    fun lines(wedge: LightWedge): List<Prism> =
        (wedge.edges + wedge.leads).map { Prism.wall(it, LINE_WIDTH, GLOW_BOTTOM, LINE_TOP) }
}
