package io.github.bradley12334.lightline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
 * It uses the fixed demo street, drawn in 3D in the street volume under it.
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

    // Open the street volume under this window. The tag means a second call reuses the open one.
    // PICO works out "under" when the volume opens, from the windows it knows about by then, so wait
    // until this window has focus. After 3 seconds, open it anyway.
    val navigator = LocalSpatialNavigator.current
    val focused = LocalSpatialContainerStateManager.current.isFocused
    LaunchedEffect(Unit) {
        withTimeoutOrNull(3_000) { snapshotFlow { focused.value }.first { it } }
        navigator.openWindowContainer(STREET_VOLUME_ID, tag = STREET_VOLUME_ID)
    }

    // Kept short, so the street fits in view underneath without looking away from the checks.
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(text = "Light Line", style = PicoTheme.typography.titleLarge)
            SegmentControl(modifier = Modifier.width(300.dp).height(48.dp)) {
                listOf(1 to "Single storey", 2 to "Two storey").forEach { (count, label) ->
                    SegmentItem(
                        title = { Text(text = label) },
                        selected = storeys == count,
                        modifier = Modifier.height(40.dp),
                        onClick = { StreetState.storeys = count },
                    )
                }
            }
            ResultBadge(passes = assessment.passes)
            Button(onClick = { navigator.openWindowContainer(STREET_VOLUME_ID, tag = STREET_VOLUME_ID) }) {
                Text(text = "Show the street")
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Depth ${String.format(Locale.UK, "%.1f", shownDepth)} m",
                style = PicoTheme.typography.titleMedium,
                modifier = Modifier.width(120.dp),
            )
            Slider(
                value = depth,
                onValueChange = { StreetState.depth = it },
                modifier = Modifier.width(380.dp).height(32.dp),
                valueRange = DemoStreet.MIN_DEPTH_METRES.toFloat()..DemoStreet.MAX_DEPTH_METRES.toFloat(),
                sliderSpec = SliderDefaults.Small,
            )
            Text(
                text = "or pull the white handle in the street",
                style = PicoTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 20.dp),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            assessment.summaryLines().chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    pair.forEach { line ->
                        Text(text = line, style = PicoTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Text(
            text = "Paraphrased from ${ReadingSpd.SOURCE}, 7.1.1. " +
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
            color = Color.White,
            style = PicoTheme.typography.titleMedium,
        )
    }
}
