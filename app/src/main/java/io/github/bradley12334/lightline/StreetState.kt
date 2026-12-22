package io.github.bradley12334.lightline

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import lightline.demo.DemoStreet
import lightline.rules.CouncilGuide
import lightline.rules.CouncilGuides
import lightline.rules.CouncilRule

/**
 * The proposal and the council the panel and the street both show. Either one can change it, and the other follows.
 */
object StreetState {
    /** The council on the dial. Its rules are the ones tested. */
    var guide: CouncilGuide by mutableStateOf(CouncilGuides.reading)

    var storeys by mutableIntStateOf(2)

    /** The rule whose words the panel is showing, or null for the list of checks. */
    var openRule: CouncilRule? by mutableStateOf(null)

    /** Where the depth handle is. It glides freely. */
    var depth by mutableFloatStateOf(DemoStreet.START_DEPTH_METRES.toFloat())

    /** The depth rounded to 0.1 m. The label, the checks and the 3D box all use this one. */
    val shownDepth: Double get() = (depth * 10f).roundToInt() / 10.0
}
