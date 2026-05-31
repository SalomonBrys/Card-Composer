package fr.sb.card_composer.demo_deck.cards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import fr.sb.card_composer.Card
import fr.sb.card_composer.composable.Text
import fr.sb.card_composer.demo_deck.Suits
import fr.sb.card_composer.demo_deck.theme
import fr.sb.card_composer.demo_deck.widget.HorizontallyHatched
import fr.sb.card_composer.mm

val cardBack = Card.Back(
    id = "play",
    theme = theme,
) {
    val density = LocalDensity.current
    val size = 192.sp
    Suits.entries.reversed().forEach { suit ->
        Text(
            text = suit.symbol,
            color = suit.color,
            fontSize = size,
            drawStyle = Stroke(with(density) { .2.mm.toPx() }),
            modifier = Modifier
                .align(Alignment.Center)
        )
    }
    Suits.entries.forEachIndexed { index, suit ->
        Box(
            modifier = Modifier
                .align(Alignment.Center)
        ) {
            val strokeWidthMm = .6.mm
            HorizontallyHatched(
                angle = 22.5f,
                verticalGap = with(density) { (strokeWidthMm * 4).toPx() },
                strokeWidth = with(density) { strokeWidthMm.toPx() },
                startOffset = with(density) { (index * strokeWidthMm).toPx() },
                contentAlignment = Alignment.TopStart,
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                Text(
                    text = suit.symbol,
                    color = suit.color,
                    fontSize = size,
                    modifier = Modifier
                        .hatched()
                        .align(Alignment.Center),
                )
            }
        }
    }
}