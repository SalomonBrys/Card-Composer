package fr.sb.card_composer.export

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import fr.sb.card_composer.CardFace
import fr.sb.card_composer.CardSize
import fr.sb.card_composer.CardTheme
import kotlinx.coroutines.runBlocking
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals

internal fun pokerFace(content: @Composable BoxScope.() -> Unit) =
    CardFace(CardSize.Poker.portrait, CardTheme.default, content)

internal fun renderImage(
    face: CardFace,
    bleed: PngExporter.Bleed = PngExporter.Bleed.All,
    rotation: PngExporter.Rotation? = null,
    pixelPerInch: Int = 300,
): BufferedImage = runBlocking {
    ImageIO.read(renderCardFaceBitmap(face, bleed, rotation, pixelPerInch).inputStream())
}

class RenderTest {
    @Test
    fun sizeDependsOnBleed() {
        val full = renderImage(pokerFace {})
        assertEquals(819 to 1114, full.width to full.height)
        val cropped = renderImage(pokerFace {}, bleed = PngExporter.Bleed.None)
        assertEquals(743 to 1038, cropped.width to cropped.height)
    }
}
