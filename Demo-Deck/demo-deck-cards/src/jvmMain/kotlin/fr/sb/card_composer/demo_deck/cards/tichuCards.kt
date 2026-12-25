package fr.sb.card_composer.demo_deck.cards

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import fr.sb.card_composer.Card
import fr.sb.card_composer.CardSize
import fr.sb.card_composer.CardTheme
import fr.sb.card_composer.composable.Icon
import fr.sb.card_composer.composable.Image
import fr.sb.card_composer.composable.Text
import fr.sb.card_composer.demo_deck.cardSize
import fr.sb.card_composer.demo_deck.theme
import fr.sb.card_composer.demo_deck.widget.Corners
import fr.sb.card_composer.demo_deck.widget.HatchedText
import fr.sb.card_composer.mm
import kotlin.io.path.Path

fun tichuCards(): List<Card> {
    val tichuTheme = theme.merge(
        textStyle = TextStyle(color = Color.Black)
    )
    return listOf(
        Card(
            size = cardSize.portrait,
            theme = tichuTheme,
            group = "Tichu",
            name = "One",
            back = cardBack,
        ) {
            HatchedText(
                text = "1",
                fontSize = 128.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .align(Alignment.Center)
            )
            Corners {
                Text(
                    text = "1",
                    fontWeight = FontWeight.Black,
                    fontSize = 28.sp,
                    textAlign = TextAlign.Center,
                    modifier = it
                        .padding(CardSize.safePadding)
                        .width(7.mm)
                        .graphicsLayer { translationY = -1.8.mm.toPx() }
                )
            }
        }
    ) + listOf(
        "Dog" to Icons.Rounded.Pets,
        "Phoenix" to Icons.Rounded.AutoAwesome,
        "Dragon" to Icons.Rounded.Whatshot,
    ).map { (name, icon) ->
        Card(
            size = cardSize.portrait,
            theme = tichuTheme,
            group = "Tichu",
            name = name,
            back = cardBack,
        ) {
            Image(
                path = Path("assets/images/Tichu/${name}.png"),
                colorFilter = ColorFilter.tint(CardTheme.textStyle.color),
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxHeight(.9f)
                    .fillMaxWidth(.75f)
            )
            Corners {
                Icon(
                    icon = icon,
                    modifier = it
                        .padding(CardSize.safePadding)
                        .padding(top = 1.mm)
                        .size(8.mm)
                )
            }
        }
    }
}