package io.github.bradley12334.lightline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import lightline.rules.CheckOutcome
import lightline.rules.SummaryLine

/** The volume has no glass of its own, so the panel draws its own background. */
internal val PanelBackground = Color(0xFFE4E4E1)
private val PassGreen = Color(0xFF1E8E4E)
private val FlagAmber = Color(0xFFFFB627)
private val FailRed = Color(0xFFC62828)
private val SliderTrack = Color(0xFFB4B7BB)
private val SliderDone = Color(0xFF4A4F57)

/**
 * The checks panel. Turn the dial to a council, pick single or two storey, and drag the depth here or in the street.
 * Every check that council has reruns straight away.
 * It uses the fixed demo street, drawn in 3D in the street under it.
 */
@Composable
fun ChecksPanel(modifier: Modifier = Modifier) {
    // The proposal is shared with the street, so the 3D extension follows the slider.
    val storeys = StreetState.storeys
    val guide = StreetState.guide
    // The handle glides freely. The label and the checks use the depth rounded to 0.1 m,
    // so the checks only rerun when that rounded figure changes.
    val shownDepth = StreetState.shownDepth
    val assessment = remember(guide, shownDepth, storeys) { DemoStreet.assess(guide, shownDepth, storeys) }

    // Kept short, so the street underneath is in view at the same time.
    Row(
        modifier = modifier
            .background(PanelBackground, RoundedCornerShape(28.dp))
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text(text = "Light Line", style = PicoTheme.typography.titleLarge)
            CouncilDialKnob()
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Badge(
                    text = when (assessment.outcome) {
                        CheckOutcome.FAIL -> "Fails a check"
                        CheckOutcome.FLAG -> "Needs justifying"
                        CheckOutcome.PASS -> "Passes every check"
                        CheckOutcome.NOT_TESTED -> "Nothing to test"
                    },
                    outcome = assessment.outcome,
                )
                Spacer(Modifier.weight(1f))
                VisitButton()
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Depth ${String.format(Locale.UK, "%.1f", shownDepth)} m",
                    style = PicoTheme.typography.titleMedium,
                    modifier = Modifier.width(112.dp),
                )
                DepthSlider(Modifier.weight(1f))
                StoreyPicker(Modifier.padding(start = 16.dp).width(260.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                assessment.summaryLines().chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        pair.forEach { CheckLine(it, Modifier.weight(1f)) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            Text(
                text = "${guide.name} guide, ${guide.date}. A screening check, not a planning decision.",
                style = PicoTheme.typography.bodyMedium,
                maxLines = 1,
            )
        }
    }
}

/** One check, with a dot in the colour of its result. */
@Composable
private fun CheckLine(line: SummaryLine, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).background(panelColours(line.outcome).first, CircleShape))
        Text(
            text = line.text,
            style = PicoTheme.typography.bodyLarge,
            maxLines = 1,
            modifier = Modifier.padding(start = 8.dp),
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

/** A result's background colour, and the colour of the words on it. */
private fun panelColours(outcome: CheckOutcome): Pair<Color, Color> = when (outcome) {
    CheckOutcome.PASS -> PassGreen to Color.White
    CheckOutcome.FLAG -> FlagAmber to Color(0xFF201600)
    CheckOutcome.FAIL -> FailRed to Color.White
    CheckOutcome.NOT_TESTED -> SliderDone to Color.White
}

@Composable
internal fun Badge(text: String, outcome: CheckOutcome) {
    val (background, words) = panelColours(outcome)
    Box(
        modifier = Modifier
            .background(background, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(text = text, color = words, style = PicoTheme.typography.titleMedium)
    }
}
