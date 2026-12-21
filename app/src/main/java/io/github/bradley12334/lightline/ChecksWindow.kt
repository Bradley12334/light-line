package io.github.bradley12334.lightline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.SliderDefaults
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.platform.LocalSpatialContainerStateManager
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import lightline.demo.DemoStreet
import lightline.rules.ReadingSpd

private val PassGreen = Color(0xFF1E8E4E)
private val FailRed = Color(0xFFC62828)

/**
 * The checks panel. Pick single or two storey, drag the depth here or in the street, and every Reading check
 * reruns straight away.
 * It uses the fixed demo street, drawn in 3D in the street volume beside it.
 */
@Composable
fun ChecksWindow(modifier: Modifier = Modifier) {
    // The proposal is shared with the street volume, so the 3D extension follows the slider.
    val storeys = StreetState.storeys
    val depth = StreetState.depth
    // The handle glides freely. The label and the checks use the depth rounded to 0.1 m,
    // so the checks only rerun when that rounded figure changes.
    val shownDepth = StreetState.shownDepth
    val assessment = remember(shownDepth, storeys) { DemoStreet.assess(shownDepth, storeys) }

    // Open the street volume beside this window. The tag means a second call reuses the open one.
    // PICO works out "beside" when the volume opens, from the windows it knows about by then, so wait
    // until this window has focus. After 3 seconds, open it anyway.
    val navigator = LocalSpatialNavigator.current
    val focused = LocalSpatialContainerStateManager.current.isFocused
    LaunchedEffect(Unit) {
        withTimeoutOrNull(3_000) { snapshotFlow { focused.value }.first { it } }
        navigator.openWindowContainer(STREET_VOLUME_ID, tag = STREET_VOLUME_ID)
    }

    Column(
        modifier = modifier.fillMaxSize().padding(40.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(text = "Light Line", style = PicoTheme.typography.headlineLarge)
        Text(
            text = "Rear extension check on a demo street, using Reading's house extensions guide",
            style = PicoTheme.typography.bodyMedium,
        )

        SegmentControl(modifier = Modifier.width(400.dp).height(48.dp)) {
            listOf(1 to "Single storey", 2 to "Two storey").forEach { (count, label) ->
                SegmentItem(
                    title = { Text(text = label) },
                    selected = storeys == count,
                    modifier = Modifier.height(40.dp),
                    onClick = { StreetState.storeys = count },
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Depth ${String.format(Locale.UK, "%.1f", shownDepth)} m",
                style = PicoTheme.typography.titleMedium,
                modifier = Modifier.width(180.dp),
            )
            Slider(
                value = depth,
                onValueChange = { StreetState.depth = it },
                modifier = Modifier.width(480.dp).height(32.dp),
                valueRange = DemoStreet.MIN_DEPTH_METRES.toFloat()..DemoStreet.MAX_DEPTH_METRES.toFloat(),
                sliderSpec = SliderDefaults.Small,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            ResultBadge(passes = assessment.passes)
            Button(onClick = { navigator.openWindowContainer(STREET_VOLUME_ID, tag = STREET_VOLUME_ID) }) {
                Text(text = "Show the street")
            }
        }

        Text(
            text = "In the street, pinch the white handle and pull it to change the depth.",
            style = PicoTheme.typography.bodyMedium,
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            assessment.summaryLines().forEach { line ->
                Text(text = line, style = PicoTheme.typography.bodyLarge)
            }
        }

        Text(
            text = "Rules paraphrased from ${ReadingSpd.SOURCE}, paragraph 7.1.1. " +
                "A screening check, not a planning decision.",
            style = PicoTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun ResultBadge(passes: Boolean) {
    Box(
        modifier = Modifier
            .background(if (passes) PassGreen else FailRed, RoundedCornerShape(12.dp))
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Text(
            text = if (passes) "Passes every check" else "Fails a check",
            style = PicoTheme.typography.titleMedium,
        )
    }
}
