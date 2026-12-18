package io.github.bradley12334.lightline

import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope

/** The app's windows. For now there is one: the checks panel. The 3D street volume comes next. */
fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme {
                ChecksWindow(Modifier.windowConstraints(minWidth = 960.dp, minHeight = 640.dp))
            }
        }
    }
