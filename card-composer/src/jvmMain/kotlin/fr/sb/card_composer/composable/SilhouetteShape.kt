package fr.sb.card_composer.composable

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * The silhouette of an image with a transparent background, which lets a [TextFlow] follow what the image depicts.
 *
 * The shape corresponds to an image that is stretched to fill its composable: give the composable the ratio of the image.
 *
 * Creating this shape reads all the pixels of the image: keep it instead of creating it each time it is needed.
 *
 * @param image The image, whose holes and hollows between two opaque parts of a same row are considered to be full.
 * @param minAlpha The opacity from which a pixel is part of the silhouette, which excludes light shadows and halos.
 */
public class SilhouetteShape(image: ImageBitmap, minAlpha: Float = 0.5f) : Shape {
    /** What the silhouette occupies in a band of the image. All values are relative to the size of the image. */
    private class Band(val top: Float, val bottom: Float, val left: Float, val right: Float)

    private val bands: List<Band>

    init {
        val pixels = image.toPixelMap()
        val count = minOf(BANDS, image.height)
        bands = (0 until count).mapNotNull { band ->
            val top = band * image.height / count
            val bottom = (band + 1) * image.height / count
            var left = image.width
            var right = 0
            for (y in top until bottom) {
                val first = (0 until left).firstOrNull { pixels[it, y].alpha >= minAlpha }
                if (first != null) left = first
                val last = (image.width - 1 downTo right).firstOrNull { pixels[it, y].alpha >= minAlpha }
                if (last != null) right = last + 1
            }
            if (left >= right) null
            else Band(
                top = top.toFloat() / image.height,
                bottom = bottom.toFloat() / image.height,
                left = left.toFloat() / image.width,
                right = right.toFloat() / image.width,
            )
        }
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        bands.forEachIndexed { i, band ->
            if (i == 0) path.moveTo(band.left * size.width, band.top * size.height)
            else path.lineTo(band.left * size.width, band.top * size.height)
            path.lineTo(band.left * size.width, band.bottom * size.height)
        }
        bands.asReversed().forEach { band ->
            path.lineTo(band.right * size.width, band.bottom * size.height)
            path.lineTo(band.right * size.width, band.top * size.height)
        }
        if (bands.isNotEmpty()) path.close()
        return Outline.Generic(path)
    }

    private companion object {
        /** More than enough to follow the curves of an image behind lines of text. */
        const val BANDS = 128
    }
}
