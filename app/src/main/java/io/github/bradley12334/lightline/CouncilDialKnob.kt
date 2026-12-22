package io.github.bradley12334.lightline

import android.util.Log
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import lightline.demo.CouncilDial
import lightline.rules.CouncilGuides

private const val TAG = "LightLineDial"

private val DIAL_WIDTH = 300.dp
private val DIAL_HEIGHT = 144.dp
private val KNOB = 104.dp

/** Too close to the knob's middle to tell which way a hand is pointing. */
private val DEAD_ZONE = 12.dp

private val KnobColour = Color(0xFF33373D)
private val KnobRim = Color(0xFF6B727B)
private val ChosenName = Color(0xFF33373D)

private val dial = CouncilDial(CouncilGuides.all.size)

private fun turnTo(stop: Int) {
    val guide = CouncilGuides.all[stop]
    if (guide == StreetState.guide) return
    StreetState.guide = guide
    Log.i(TAG, "Turned to ${guide.name}")
}

/**
 * The council dial. Pinch the knob and turn it, tap it for the next council, or tap a name.
 * The street and the checks change to that council's rules.
 */
@Composable
fun CouncilDialKnob(modifier: Modifier = Modifier) {
    val chosen = CouncilGuides.all.indexOf(StreetState.guide)
    val angle by animateFloatAsState(targetValue = dial.angleOf(chosen).toFloat(), label = "council dial")

    Box(modifier = modifier.width(DIAL_WIDTH).height(DIAL_HEIGHT).turnByHand()) {
        CouncilGuides.all.forEachIndexed { stop, guide ->
            // The names sit where the pointer stops: left, top and right.
            val place = when {
                dial.angleOf(stop) < 0 -> Modifier.align(Alignment.TopStart).padding(top = 34.dp)
                dial.angleOf(stop) > 0 -> Modifier.align(Alignment.TopEnd).padding(top = 34.dp)
                else -> Modifier.align(Alignment.TopCenter)
            }
            Box(
                modifier = place
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (stop == chosen) ChosenName else Color.Transparent)
                    .clickable { turnTo(stop) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Text(
                    text = guide.name,
                    color = if (stop == chosen) Color.White else ChosenName,
                    style = PicoTheme.typography.titleMedium,
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    maxLines = 1,
                )
            }
        }
        Canvas(modifier = Modifier.align(Alignment.BottomCenter).size(KNOB)) {
            val radius = size.minDimension / 2
            drawCircle(KnobRim, radius)
            drawCircle(KnobColour, radius * 0.9f)
            val turn = Math.toRadians(angle.toDouble())
            val towards = Offset(sin(turn).toFloat(), -cos(turn).toFloat())
            drawLine(
                color = Color.White,
                start = center + towards * (radius * 0.3f),
                end = center + towards * (radius * 0.78f),
                strokeWidth = 7.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

/** Turning follows the way from the knob's middle to the hand, so it works from anywhere on the dial. */
private fun Modifier.turnByHand(): Modifier = this
    .pointerInput(Unit) {
        detectDragGestures { change, _ ->
            change.consume()
            val middle = Offset(size.width / 2f, size.height - KNOB.toPx() / 2)
            val hand = change.position - middle
            dial.stopTowards(hand.x.toDouble(), -hand.y.toDouble(), DEAD_ZONE.toPx().toDouble())?.let(::turnTo)
        }
    }
    .pointerInput(Unit) {
        detectTapGestures { tap ->
            val middle = Offset(size.width / 2f, size.height - KNOB.toPx() / 2)
            if (hypot(tap.x - middle.x, tap.y - middle.y) <= KNOB.toPx() / 2) {
                turnTo(dial.after(CouncilGuides.all.indexOf(StreetState.guide)))
            }
        }
    }
