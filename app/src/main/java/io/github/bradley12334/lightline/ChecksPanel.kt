package io.github.bradley12334.lightline

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
 *
 * Pick a check and the panel shows the council's own words for it, in the same place. The street stays under it, so
 * you can keep pulling the extension while you read.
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
    val lines = assessment.summaryLines()

    // If the height was changed in the view from next door, the rule may not be one of the checks any more.
    val open = lines.firstOrNull { it.rule == StreetState.openRule }
    if (open != null) {
        CouncilWordsPanel(guide, lines, open, modifier)
        return
    }

    // Every size here is for reading from where the app opens, where the whole window is under half the view's width.
    Column(
        modifier = modifier
            .background(PanelBackground, RoundedCornerShape(28.dp))
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = "Light Line", style = PicoTheme.typography.titleLarge, fontSize = 24.sp, lineHeight = 28.sp)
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
                        fontSize = 20.sp,
                    )
                    Spacer(Modifier.weight(1f))
                    VisitButton()
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Depth ${String.format(Locale.UK, "%.1f", shownDepth)} m",
                        style = PicoTheme.typography.titleMedium,
                        fontSize = 22.sp,
                        lineHeight = 28.sp,
                        maxLines = 1,
                        modifier = Modifier.width(150.dp),
                    )
                    DepthSlider(Modifier.weight(1f))
                }
                StoreyPicker(Modifier.width(400.dp), fontSize = 20.sp)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            lines.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { CheckLine(it, Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Text(
            text = "Pick a check to read ${guide.name}'s own words. A screening check, not a planning decision.",
            style = PicoTheme.typography.bodyMedium,
            fontSize = 18.sp,
            lineHeight = 22.sp,
            maxLines = 1,
        )
    }
}

/** One check, with a dot in the colour of its result. Picking it opens the council's words. */
@Composable
private fun CheckLine(line: SummaryLine, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .clickable { openWords(line) }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(14.dp).background(panelColours(line.outcome).first, CircleShape))
        Text(
            text = line.text,
            style = PicoTheme.typography.bodyLarge,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            maxLines = 1,
            modifier = Modifier.padding(start = 8.dp).weight(1f),
        )
        Text(text = "›", color = SliderDone, fontSize = 26.sp, lineHeight = 28.sp, maxLines = 1)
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
        Text(text = if (inside) "Back to the street" else "See it from next door", fontSize = 20.sp, maxLines = 1)
    }
}

/** Single or two storey. Shared by both panels. */
@Composable
internal fun StoreyPicker(modifier: Modifier = Modifier, fontSize: TextUnit = TextUnit.Unspecified) {
    SegmentControl(modifier = modifier.height(48.dp)) {
        listOf(1 to "Single storey", 2 to "Two storey").forEach { (count, label) ->
            SegmentItem(
                title = { Text(text = label, fontSize = fontSize) },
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
internal fun Badge(text: String, outcome: CheckOutcome, fontSize: TextUnit = TextUnit.Unspecified) {
    val (background, words) = panelColours(outcome)
    Box(
        modifier = Modifier
            .background(background, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(text = text, color = words, style = PicoTheme.typography.titleMedium, fontSize = fontSize, maxLines = 1)
    }
}
