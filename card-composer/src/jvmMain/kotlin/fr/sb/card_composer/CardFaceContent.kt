package fr.sb.card_composer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier

/**
 * Displays a card face, for both previews and exports.
 *
 * The caller sets the size of the face, bleed included, and the density that maps points to pixels.
 */
@Composable
internal fun CardFaceContent(
    face: CardFace,
    modifier: Modifier,
) {
    CompositionLocalProvider(
        CardTheme provides face.theme,
        LocalCardSize provides face.size,
    ) {
        Box(
            content = face.content,
            modifier = modifier
                .background(CardTheme.cardBackground)
        )
    }
}
