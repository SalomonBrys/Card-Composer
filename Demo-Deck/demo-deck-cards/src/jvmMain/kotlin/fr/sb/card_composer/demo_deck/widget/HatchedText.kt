package fr.sb.card_composer.demo_deck.widget

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import fr.sb.card_composer.composable.Text
import fr.sb.card_composer.mm


/** A text that is outlined, and filled with thin lines. */
@Composable
fun HatchedText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
) {
    val density = LocalDensity.current
    Box(modifier) {
        HorizontallyHatched(
            verticalGap = with(density) { .6.mm.toPx() },
            strokeWidth = with(density) { .2.mm.toPx() },
            angle = -22.5f,
        ) {
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = fontWeight,
                modifier = Modifier.hatched()
            )
        }
        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = fontWeight,
            drawStyle = Stroke(with(density) { .1.mm.toPx() }),
        )
    }
}
