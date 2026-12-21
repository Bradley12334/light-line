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

/** The id of the checks window, as set in AndroidManifest.xml. */
private const val CHECKS_WINDOW_ID = "Default"

/** The app's windows: the checks panel, and the street volume that opens under it. */
fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme {
                ChecksWindow(Modifier.windowConstraints(minWidth = 860.dp, minHeight = 230.dp))
            }
        }

        // A 3D volume for the street model. It is sized in dp like the checks window, so the two keep the same
        // proportions to each other. Together they fit in one view from where the app opens.
        WindowContainer(
            id = STREET_VOLUME_ID,
            form = Form.Volumetric,
            defaultSize = WindowContainerSize(width = STREET_VOLUME_WIDTH, height = 155.dp, depth = 400.dp),
            // No frosted glass: left on, it draws a blank white wall across the back of the volume.
            enableMaterialBackground = false,
            // Ask to start just under the checks window, so you look down on the street. The headset may place it elsewhere.
            placement = {
                Log.i("LightLineStreet", "Placing the street. Open windows: ${containers.map { it.id }}")
                containers.firstOrNull { it.id == CHECKS_WINDOW_ID }?.let { Placement.bottom(it, offset = 16.dp) }
                    ?: Placement.none()
            },
        ) {
            StreetVolume()
        }
    }
