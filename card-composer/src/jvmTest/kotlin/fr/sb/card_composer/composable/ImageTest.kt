package fr.sb.card_composer.composable

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import fr.sb.card_composer.export.pokerFace
import fr.sb.card_composer.export.renderImage
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.div
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ImageTest {
    private val directory = createTempDirectory("card-composer")

    @OptIn(ExperimentalPathApi::class)
    @AfterTest
    fun cleanup() = directory.deleteRecursively()

    private fun topLeftColorOf(path: Path): Int {
        val face = pokerFace { Image(path, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
        return renderImage(face, pixelPerInch = 72).getRGB(1, 1) and 0xFFFFFF
    }

    @Test
    fun svgExtensionIsCaseInsensitive() {
        val path = directory / "red.SVG"
        path.writeText("""<svg xmlns="http://www.w3.org/2000/svg" width="10" height="10"><rect width="10" height="10" fill="#FF0000"/></svg>""")
        assertEquals(0xFF0000, topLeftColorOf(path))
    }

    @Test
    fun unreadableImagesAreReplacedByAPlaceholder() {
        val path = directory / "broken.png"
        path.writeText("not an image")
        assertNotEquals(0xFFFFFF, topLeftColorOf(path))
        assertEquals(topLeftColorOf(directory / "missing.png"), topLeftColorOf(path))
    }
}
