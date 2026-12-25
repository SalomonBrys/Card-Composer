package fr.sb.card_composer.demo_deck.widget

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate


/** Repeats a content in the four corners of a card, upside down at the bottom. */
@Composable
fun BoxScope.Corners(content: @Composable (Modifier) -> Unit) {
    content(Modifier.align(Alignment.TopStart))
    content(Modifier.align(Alignment.TopEnd))
    content(Modifier.align(Alignment.BottomStart).rotate(180f))
    content(Modifier.align(Alignment.BottomEnd).rotate(180f))
}
