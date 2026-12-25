package fr.sb.card_composer.export

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import fr.sb.card_composer.CardFace
import fr.sb.card_composer.CardSize
import fr.sb.card_composer.CardTheme
import fr.sb.card_composer.mm
import javax.swing.SwingUtilities
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import org.w3c.dom.Element

internal fun pokerFace(content: @Composable BoxScope.() -> Unit) =
    CardFace(CardSize.Poker.portrait, CardTheme.default, content)

internal fun renderImage(
    face: CardFace,
    bleed: PngExporter.Bleed = PngExporter.Bleed.All,
    rotation: PngExporter.Rotation? = null,
    pixelPerInch: Int = 300,
): BufferedImage = runBlocking {
    ImageIO.read(renderCardFaceBitmap("test", face, bleed, rotation, pixelPerInch).inputStream())
}

class RenderTest {
    @Test
    fun sizeDependsOnBleed() {
        val full = renderImage(pokerFace {})
        assertEquals(819 to 1114, full.width to full.height)
        val cropped = renderImage(pokerFace {}, bleed = PngExporter.Bleed.None)
        assertEquals(743 to 1038, cropped.width to cropped.height)
    }

    // Red bleed, blue card, with a green square in the top left corner of the card.
    private val markedFace = pokerFace {
        Box(Modifier.fillMaxSize().background(Color.Red).padding(3.18.mm).background(Color.Blue)) {
            Box(Modifier.size(10.mm).background(Color.Green))
        }
    }

    private fun BufferedImage.at(x: Int, y: Int) = getRGB(x, y) and 0xFFFFFF

    @Test
    fun bleedIsRelativeToTheRotatedImage() {
        val image = renderImage(markedFace, PngExporter.Bleed(top = true), PngExporter.Rotation.Clockwise)
        assertEquals(1038 to 781, image.width to image.height)
        assertEquals(0xFF0000, image.at(image.width / 2, 5))
        assertEquals(0x0000FF, image.at(5, image.height / 2))
        assertEquals(0x0000FF, image.at(image.width - 5, image.height / 2))
        assertEquals(0x0000FF, image.at(image.width / 2, image.height - 5))
    }

    @Test
    fun rotationTurnsTheCardInTheRequestedDirection() {
        val clockwise = renderImage(markedFace, PngExporter.Bleed.None, PngExporter.Rotation.Clockwise)
        assertEquals(0x00FF00, clockwise.at(clockwise.width - 10, 10))
        val counterClockwise = renderImage(markedFace, PngExporter.Bleed.None, PngExporter.Rotation.CounterClockwise)
        assertEquals(0x00FF00, counterClockwise.at(10, counterClockwise.height - 10))
    }

    @Test
    fun rotationKeepsEveryPixel() {
        val image = renderImage(markedFace, pixelPerInch = 72)
        val rotated = renderImage(markedFace, rotation = PngExporter.Rotation.Clockwise, pixelPerInch = 72)
        for (y in 0 until image.height) for (x in 0 until image.width) {
            assertEquals(image.at(x, y), rotated.at(image.height - 1 - y, x))
        }
    }

    @Test
    fun failuresKeepTheirCauseAndTheNameOfTheCard() {
        val failure = assertFailsWith<IllegalStateException> { renderImage(pokerFace { error("boom") }) }
        assertEquals("Failed to render test: boom", failure.message)
        assertEquals("boom", generateSequence<Throwable>(failure) { it.cause }.last().message)
    }

    @Test
    fun pngContainsItsResolution() {
        val png = runBlocking { renderCardFaceBitmap("test", pokerFace {}, PngExporter.Bleed.All, null, 300) }
        val reader = ImageIO.getImageReadersByFormatName("png").next()
        reader.input = ImageIO.createImageInputStream(png.inputStream())
        val root = reader.getImageMetadata(0).getAsTree("javax_imageio_png_1.0") as Element
        val physical = root.getElementsByTagName("pHYs").item(0) as Element
        assertEquals("11811", physical.getAttribute("pixelsPerUnitXAxis"))
        assertEquals("meter", physical.getAttribute("unitSpecifier"))
    }

    @Test
    fun cardsAreRenderedOnTheUiThread() {
        var onUiThread = false
        renderImage(pokerFace { onUiThread = SwingUtilities.isEventDispatchThread() })
        assertTrue(onUiThread)
    }
}
