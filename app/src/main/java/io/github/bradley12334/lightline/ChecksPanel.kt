package io.github.bradley12334.lightline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.SliderDefaults
import com.pico.spatial.ui.design.Text
import java.util.Locale
import lightline.demo.DemoStreet
import lightline.rules.ReadingSpd

/** The volume has no glass of its own, so the panel draws its own background. */
internal val PanelBackground = Color(0xFFE4E4E1)
private val PassGreen = Color(0xFF1E8E4E)
private val FailRed = Color(0xFFC62828)
private val SliderTrack = Color(0xFFB4B7BB)
private val SliderDone = Color(0xFF4A4F57)

/**
 * The checks panel. Pick single or two storey, drag the depth here or in the street, and every Reading check
 * reruns straight away.
 * It uses the fixed demo street, drawn in 3D in the street under it.
 */
@Composable
fun ChecksPanel(modifier: Modifier = Modifier) {
    // The proposal is shared with the street, so the 3D extension follows the slider.
    val storeys = StreetState.storeys
    // The handle glides freely. The label and the checks use the depth rounded to 0.1 m,
    // so the checks only rerun when that rounded figure changes.
    val shownDepth = StreetState.shownDepth
    val assessment = remember(shownDepth, storeys) { DemoStreet.assess(shownDepth, storeys) }

    // Kept short, so the street underneath is in view at the same time.
    Column(
        modifier = modifier
            .background(PanelBackground, RoundedCornerShape(28.dp))
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(text = "Light Line", style = PicoTheme.typography.titleLarge)
            StoreyPicker(Modifier.width(260.dp))
            Badge(
                text = if (assessment.passes) "Passes every check" else "Fails a check",
                passes = assessment.passes,
            )
            Spacer(Modifier.weight(1f))
            VisitButton()
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Depth ${String.format(Locale.UK, "%.1f", shownDepth)} m",
                style = PicoTheme.typography.titleMedium,
                modifier = Modifier.width(120.dp),
            )
            DepthSlider(Modifier.width(380.dp))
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

/** Goes to the life size view from next door's window, or back. */
@Composable
private fun VisitButton() {
    val context = LocalContext.current
    val inside = NextDoorVisit.inside
    Button(
        onClick = { if (inside) NextDoorVisit.leave(context) else NextDoorVisit.enter(context) },
        size = ButtonDefaults.Small,
    ) {
        Text(text = if (inside) "Back to the street" else "See it from next door")
    }
}

/** Single or two storey. Shared by both panels. */
@Composable
internal fun StoreyPicker(modifier: Modifier = Modifier) {
    SegmentControl(modifier = modifier.height(48.dp)) {
        listOf(1 to "Single storey", 2 to "Two storey").forEach { (count, label) ->
            SegmentItem(
                title = { Text(text = label) },
                selected = StreetState.storeys == count,
                modifier = Modifier.height(40.dp),
                onClick = { StreetState.storeys = count },
            )
        }
    }
}

/** Shared by both panels. PICO's own slider colours are for dark glass and hardly show on these light panels. */
@Composable
internal fun DepthSlider(modifier: Modifier = Modifier) {
    Slider(
        value = StreetState.depth,
        onValueChange = { StreetState.depth = it },
        modifier = modifier.height(32.dp),
        valueRange = DemoStreet.MIN_DEPTH_METRES.toFloat()..DemoStreet.MAX_DEPTH_METRES.toFloat(),
        sliderSpec = SliderDefaults.Small,
        colors = SliderDefaults.sliderColors(
            trackColor = SliderTrack,
            progressColor = SliderDone,
            progressHighColor = SliderDone,
            thumbColor = Color.White,
            thumbHighColor = Color.White,
            segmentDotColor = SliderDone,
        ),
    )
}

@Composable
internal fun Badge(text: String, passes: Boolean) {
    Box(
        modifier = Modifier
            .background(if (passes) PassGreen else FailRed, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(text = text, color = Color.White, style = PicoTheme.typography.titleMedium)
    }
}
