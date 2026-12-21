package io.github.bradley12334.lightline

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import lightline.demo.DemoStreet

/**
 * The proposal both windows show: the checks window changes it and the street volume draws it.
 * Each window is its own activity in the same app process, so the state lives here, outside either one.
 */
object StreetState {
    var storeys by mutableIntStateOf(2)

    /** Where the depth handle is. It glides freely. */
    var depth by mutableFloatStateOf(DemoStreet.START_DEPTH_METRES.toFloat())

    /** The depth rounded to 0.1 m. The label, the checks and the 3D box all use this one. */
    val shownDepth: Double get() = (depth * 10f).roundToInt() / 10.0
}
