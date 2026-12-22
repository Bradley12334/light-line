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
import com.pico.spatial.ui.foundation.dsl.Stage
import com.pico.spatial.ui.foundation.layout.offset

/**
 * The app's main window: a 3D volume with the checks panel standing over the street. The view from next door's window
 * is a Stage, which fills the space round you.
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
                        .windowConstraints(minWidth = 900.dp, minHeight = 550.dp, minDepth = 480.dp)
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Flat content sits on the back of a volume. This brings the panel forward to the middle.
                    ChecksPanel(Modifier.fillMaxWidth().height(336.dp).offset(z = 240.dp))
                    // The model isn't needed while you are standing in the real size one.
                    if (!NextDoorVisit.inside) StreetVolume(Modifier.weight(1f).padding(horizontal = STREET_SIDE_MARGIN))
                }
            }
        }

        // The life size view, opened by the button on the checks panel.
        Stage(id = NEXT_DOOR_STAGE_ID) { NextDoorStage() }
    }
