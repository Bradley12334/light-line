package io.github.bradley12334.lightline

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import lightline.rules.CouncilGuide
import lightline.rules.CouncilPassage
import lightline.rules.SummaryLine
import lightline.rules.passages
import lightline.rules.place

private const val TAG = "LightLineWords"

private val Ink = Color(0xFF1D2024)
private val PageNumber = Color(0xFF5A6069)

/** Like a highlighter pen, so the figure being tested stands out in the council's sentence. */
private val Highlighter = Color(0xFFFFE066)

internal fun openWords(line: SummaryLine) {
    StreetState.openRule = line.rule
    Log.i(TAG, "Opened the words for: ${line.text}")
}

/**
 * The council's own words behind one check, with the figure it tests highlighted. It takes the place of the checks.
 * The result at the top stays live, so it changes if you pull the extension while you read.
 */
@Composable
internal fun CouncilWordsPanel(
    guide: CouncilGuide,
    lines: List<SummaryLine>,
    open: SummaryLine,
    modifier: Modifier = Modifier,
) {
    val passages = remember(open.rule) { open.rule.passages().map(::highlighted) }
    // Short quotes get bigger letters, as there is room for five lines of them.
    val short = passages.size == 1 && passages.single().length <= 260

    Column(
        modifier = modifier
            .background(PanelBackground, RoundedCornerShape(28.dp))
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Badge(text = open.text, outcome = open.outcome, fontSize = 20.sp)
            Spacer(Modifier.weight(1f))
            if (lines.size > 1) {
                Button(
                    onClick = { openWords(lines[(lines.indexOf(open) + 1) % lines.size]) },
                    size = ButtonDefaults.Small,
                ) { Text(text = "Next check", fontSize = 20.sp, maxLines = 1) }
            }
            Button(onClick = { StreetState.openRule = null }, size = ButtonDefaults.Small) {
                Text(text = "All checks", fontSize = 20.sp, maxLines = 1)
            }
        }

        SmallPrint("${guide.council}, ${guide.guide}, ${guide.date}, ${open.rule.place}")

        // The core tests keep every rule's words to the six lines that fit here.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.White, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            passages.forEach {
                Text(
                    text = it,
                    color = Ink,
                    style = PicoTheme.typography.bodyLarge,
                    fontSize = if (short) 26.sp else 22.sp,
                    lineHeight = if (short) 32.sp else 28.sp,
                )
            }
        }

        SmallPrint("Every quote was matched word for word with the council's PDF.")
    }
}

@Composable
private fun SmallPrint(text: String) {
    Text(text = text, style = PicoTheme.typography.bodyMedium, fontSize = 18.sp, lineHeight = 22.sp, maxLines = 1)
}

private fun highlighted(passage: CouncilPassage): AnnotatedString = buildAnnotatedString {
    append(passage.text)
    passage.figures.forEach {
        addStyle(SpanStyle(background = Highlighter, fontWeight = FontWeight.Bold), it.first, it.last + 1)
    }
    withStyle(SpanStyle(color = PageNumber, fontSize = 18.sp)) { append("  PDF page ${passage.pdfPage}") }
}
