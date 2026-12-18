package lightline.rules

/**
 * Numeric tests from Reading Borough Council's Design Guide to House Extensions,
 * a supplementary planning document adopted in March 2021.
 * https://images.reading.gov.uk/2019/12/Design-Guide-to-House-Extensions-SPD-adopted-March-2021.pdf
 *
 * The guide has no reuse statement, so these notes paraphrase it and give paragraph numbers.
 */
object ReadingSpd {
    const val SOURCE = "Reading Borough Council, Design Guide to House Extensions (March 2021)"

    /** 7.1.1: a two storey rear extension should stay behind a 45 degree line from the middle of any habitable room window next door. */
    const val TWO_STOREY_ANGLE_DEGREES = 45.0

    /**
     * 7.1.1: the line is 60 degrees for a single storey rear extension.
     * The guide doesn't say what the angle is measured from. We measure it from the window wall,
     * the same as the 45 degree line, so a single storey extension gets more room than a two storey one.
     * That is our reading of the intent, not something the guide states.
     */
    const val SINGLE_STOREY_ANGLE_DEGREES = 60.0

    /**
     * 7.1.1: a rear extension that goes more than 4 m out from the existing home is a concern,
     * single or two storey. The guide says more may be fine if it is justified, so this is a flag, not a fail.
     */
    const val DEPTH_FLAG_METRES = 4.0

    /** 7.1.1: the back to back distance between homes should not drop under 20 m for two storey developments. */
    const val BACK_TO_BACK_TWO_STOREY_METRES = 20.0

    /** 7.1.1: and not under 28 m for three storey developments. */
    const val BACK_TO_BACK_THREE_STOREY_METRES = 28.0

    /** Glossary: habitable rooms are kitchens, living rooms, dining rooms and bedrooms, not bathrooms or utility rooms. */
    val HABITABLE_ROOMS = listOf("kitchen", "living room", "dining room", "bedroom")

    fun lightLineAngleDegrees(storeys: Int): Double {
        require(storeys >= 1) { "An extension has at least one storey" }
        return if (storeys == 1) SINGLE_STOREY_ANGLE_DEGREES else TWO_STOREY_ANGLE_DEGREES
    }

    /** The smallest back to back distance allowed, or null where the guide sets none (single storey). */
    fun minimumBackToBackMetres(storeys: Int): Double? = when {
        storeys <= 1 -> null
        storeys == 2 -> BACK_TO_BACK_TWO_STOREY_METRES
        else -> BACK_TO_BACK_THREE_STOREY_METRES
    }
}
