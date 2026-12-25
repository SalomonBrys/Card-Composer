package fr.sb.card_composer.demo_deck.cards

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import fr.sb.card_composer.Card
import fr.sb.card_composer.demo_deck.Suits
import fr.sb.card_composer.demo_deck.cardSize
import fr.sb.card_composer.demo_deck.theme
import fr.sb.card_composer.demo_deck.widget.Corners
import fr.sb.card_composer.demo_deck.widget.HatchedText
import fr.sb.card_composer.demo_deck.widget.SuitedCorner

fun aceCards() = Suits.entries.map { suit ->
    Card(
        size = cardSize.portrait,
        theme = theme.merge(
            textStyle = TextStyle(color = suit.color)
        ),
        group = "Aces",
        name = "${suit.symbol}A",
        back = cardBack,
    ) {
        HatchedText(
            text = suit.symbol,
            fontSize = 128.sp,
            modifier = Modifier
                .align(Alignment.Center)
        )
        Corners {
            SuitedCorner(
                value = "A",
                suit = suit.symbol,
                modifier = it
            )
        }
    }
}