package io.github.bradley12334.lightline

import android.util.Log
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.Placement
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.pico.spatial.ui.platform.LengthUnit

/** The id of the checks window, as set in AndroidManifest.xml. */
private const val CHECKS_WINDOW_ID = "Default"

/** The app's windows: the checks panel, and the street volume that opens beside it. */
fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme {
                ChecksWindow(Modifier.windowConstraints(minWidth = 960.dp, minHeight = 640.dp))
            }
        }

        // A 3D volume for the street model. The street is about 49 m by 27 m, so this is roughly 1:40.
        // Big enough to read from where it opens, without moving closer.
        WindowContainer(
            id = STREET_VOLUME_ID,
            form = Form.Volumetric,
            defaultSize = WindowContainerSize(width = STREET_VOLUME_WIDTH_METRES, height = 0.5f, depth = 0.8f, unit = LengthUnit.Meters),
            // No frosted glass: left on, it draws a blank white wall across the back of the volume.
            enableMaterialBackground = false,
            // Ask to start just to the right of the checks window. The headset may place it elsewhere.
            placement = {
                Log.i("LightLineStreet", "Placing the street. Open windows: ${containers.map { it.id }}")
                containers.firstOrNull { it.id == CHECKS_WINDOW_ID }?.let { Placement.right(it, offset = 24.dp) }
                    ?: Placement.none()
            },
        ) {
            StreetVolume()
        }
    }
