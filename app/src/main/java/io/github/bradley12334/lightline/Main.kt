package io.github.bradley12334.lightline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.layout.offset

/**
 * The app's one window: a 3D volume with the checks panel standing over the street.
 *
 * They share a window because PICO decides where a second window opens and how big it looks, and it put the street
 * out of view. Here the two always keep the same size and place next to each other. The volume's size is set in
 * AndroidManifest.xml.
 */
fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme {
                Column(
                    modifier = Modifier
                        .windowConstraints(minWidth = 900.dp, minHeight = 430.dp, minDepth = 480.dp)
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Flat content sits on the back of a volume. This brings the panel forward to the middle.
                    ChecksPanel(Modifier.fillMaxWidth().height(230.dp).offset(z = 240.dp))
                    StreetVolume(Modifier.weight(1f).padding(horizontal = STREET_SIDE_MARGIN))
                }
            }
        }
    }
