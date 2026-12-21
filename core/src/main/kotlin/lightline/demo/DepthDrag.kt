package lightline.demo

/**
 * One hand drag on the extension. Only movement straight out from the rear wall counts, so it can only get
 * deeper or shallower, never move sideways or up.
 *
 * The hand can go past either end. The depth stops at the limit and picks up again when the hand comes back
 * to that point, so the extension stays under the hand.
 */
class DepthDrag(startDepthMetres: Double) {
    private var hand = startDepthMetres

    val depthMetres: Double
        get() = hand.coerceIn(DemoStreet.MIN_DEPTH_METRES, DemoStreet.MAX_DEPTH_METRES)

    /** Moves the hand [outwardMetres] real metres away from the rear wall, or towards it if negative. */
    fun moveBy(outwardMetres: Double): Double {
        if (outwardMetres.isFinite()) hand += outwardMetres
        return depthMetres
    }
}
