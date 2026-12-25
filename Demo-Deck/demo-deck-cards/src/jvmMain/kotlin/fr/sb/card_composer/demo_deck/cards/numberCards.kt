package fr.sb.card_composer.demo_deck.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import fr.sb.card_composer.Card
import fr.sb.card_composer.composable.ProvideTextStyle
import fr.sb.card_composer.demo_deck.Suits
import fr.sb.card_composer.demo_deck.cardSize
import fr.sb.card_composer.demo_deck.theme
import fr.sb.card_composer.demo_deck.widget.Corners
import fr.sb.card_composer.demo_deck.widget.HatchedText
import fr.sb.card_composer.demo_deck.widget.SuitedCorner
import fr.sb.card_composer.mm

fun numberCards(): List<Card> = Suits.entries.flatMap { suit ->
    listOf(
        2 to listOf(1, 1),
        3 to listOf(2, 1),
        4 to listOf(2, 2),
        5 to listOf(2, 1, 2),
        6 to listOf(2, 2, 2),
        7 to listOf(2, 3, 2),
        8 to listOf(3, 2, 3),
        9 to listOf(3, 3, 3),
        10 to listOf(3, 4, 3),
    ).map { (value, lines) ->
        Card(
            size = cardSize.portrait,
            theme = theme.merge(
                textStyle = TextStyle(color = suit.color)
            ),
            group = "Numbers",
            name = "${suit.symbol}${value}",
            back = cardBack,
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.mm),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.Center)
            ) {
                ProvideTextStyle(
                    fontSize = 32.sp
                )  {
                    lines.forEachIndexed { index, line ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.mm),
                            modifier = if (index == lines.lastIndex) Modifier.rotate(180f) else Modifier.Companion
                        ) {
                            repeat(line) {
                                HatchedText(suit.symbol)
                            }
                        }
                    }
                }
            }

            Corners {
                SuitedCorner(
                    value = value.toString(),
                    suit = suit.symbol,
                    compress = value == 10,
                    modifier = it
                )
            }
        }
    }
}