package fr.sb.card_composer.export

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import fr.sb.card_composer.CardFace
import fr.sb.card_composer.CardFaceContent
import fr.sb.card_composer.CardSize
import fr.sb.card_composer.PT_PER_INCH
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Surface
import java.nio.ByteBuffer
import java.util.zip.CRC32
import kotlin.math.roundToInt

/** The sides of an image on which the bleed is kept. */
internal data class Bleed(
    val top: Boolean = false,
    val bottom: Boolean = false,
    val left: Boolean = false,
    val right: Boolean = false,
) {
    companion object {
        val None = Bleed()
        val All = Bleed(top = true, bottom = true, left = true, right = true)
    }

    /** The number of vertical sides, left and right, that have a bleed. */
    val horizontalCount: Int get() = listOf(left, right).count { it }

    /** The number of horizontal sides, top and bottom, that have a bleed. */
    val verticalCount: Int get() = listOf(top, bottom).count { it }
}

internal enum class Rotation {
    Clockwise, CounterClockwise
}

/**
 * Renders a card face as a PNG image.
 *
 * @param name The name of the face, used in error messages.
 * @param bleed The sides on which the bleed is kept, relative to the image *after* its [rotation].
 */
internal suspend fun renderCardFaceBitmap(
    name: String,
    face: CardFace,
    bleed: Bleed,
    rotation: Rotation?,
    pixelPerInch: Int,
): ByteArray =
    // The number of images in memory is limited, as they are rendered faster than they are encoded.
    renderSemaphore.withPermit {
        // Compose has global caches that are not thread-safe: rendering outside of the UI thread silently corrupts cards.
        val image = withContext(Dispatchers.Main) {
            try {
                renderCardFaceImage(face, pixelPerInch)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw IllegalStateException("Failed to render $name: ${e.message}", e)
            }
        }
        withContext(Dispatchers.Default) {
            image.use { encodeCardFace(it, bleed, rotation, pixelPerInch) }
        }
    }

private val renderSemaphore = Semaphore(Runtime.getRuntime().availableProcessors())

/** Renders a card face with its bleed on all sides. Must be called on the UI thread. */
private fun renderCardFaceImage(face: CardFace, pixelPerInch: Int): Image {
    val pixelPerPt = pixelPerInch / PT_PER_INCH
    val fullCardSize = CardSize.fullSize(face.size)
    ImageComposeScene(
        width = (fullCardSize.width.value * pixelPerPt).roundToInt(),
        height = (fullCardSize.height.value * pixelPerPt).roundToInt(),
        density = Density(pixelPerPt),
    ) {
        CardFaceContent(face, Modifier.fillMaxSize())
    }.use { scene ->
        // https://youtrack.jetbrains.com/issue/CMP-6227
        scene.render().close()
        return scene.render(0)
    }
}

private fun encodeCardFace(image: Image, bleed: Bleed, rotation: Rotation?, pixelPerInch: Int): ByteArray {
    val rotatedWidth = if (rotation == null) image.width else image.height
    val rotatedHeight = if (rotation == null) image.height else image.width
    // The bleed to keep is relative to the output, so it must be cropped after the rotation.
    val outerBleeding = (CardSize.bleed.value * pixelPerInch / PT_PER_INCH).roundToInt()
    val outputInfo = ImageInfo(
        colorInfo = image.imageInfo.colorInfo,
        width = rotatedWidth - outerBleeding * (2 - bleed.horizontalCount),
        height = rotatedHeight - outerBleeding * (2 - bleed.verticalCount),
    )
    Surface.makeRaster(outputInfo).use { surface ->
        val canvas = surface.canvas
        canvas.translate(
            dx = if (bleed.left) 0f else -outerBleeding.toFloat(),
            dy = if (bleed.top) 0f else -outerBleeding.toFloat(),
        )
        when (rotation) {
            null -> {}
            Rotation.Clockwise -> canvas.translate(rotatedWidth.toFloat(), 0f).rotate(90f)
            Rotation.CounterClockwise -> canvas.translate(0f, rotatedHeight.toFloat()).rotate(-90f)
        }
        canvas.drawImage(image, 0f, 0f)
        return surface.makeImageSnapshot().use { output ->
            output.encodeToData(EncodedImageFormat.PNG)!!.use { it.bytes }.withPngResolution(pixelPerInch)
        }
    }
}

/** Adds a `pHYs` chunk, which holds the resolution, to a PNG that has none. */
private fun ByteArray.withPngResolution(pixelPerInch: Int): ByteArray {
    val pixelPerMeter = (pixelPerInch / 0.0254).roundToInt()
    val chunk = ByteBuffer.allocate(PHYS_DATA_SIZE + 12)
        .putInt(PHYS_DATA_SIZE)
        .put("pHYs".toByteArray(Charsets.US_ASCII))
        .putInt(pixelPerMeter)
        .putInt(pixelPerMeter)
        .put(1) // The unit is the meter
    val crc = CRC32().apply { update(chunk.array(), 4, PHYS_DATA_SIZE + 4) }
    chunk.putInt(crc.value.toInt())
    return copyOfRange(0, PNG_HEADER_SIZE) + chunk.array() + copyOfRange(PNG_HEADER_SIZE, size)
}

private const val PHYS_DATA_SIZE = 9

// Signature (8 bytes) and IHDR chunk (25 bytes), which is always the first one.
private const val PNG_HEADER_SIZE = 33
