package fr.sb.card_composer.export

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import fr.sb.card_composer.Card
import fr.sb.card_composer.CardFace
import fr.sb.card_composer.CardSize
import fr.sb.card_composer.CardTheme
import fr.sb.card_composer.LocalCardSize
import fr.sb.card_composer.PT_PER_INCH
import fr.sb.card_composer.backFace
import fr.sb.card_composer.export.PngExporter.Bleed
import fr.sb.card_composer.export.PngExporter.Rotation
import fr.sb.card_composer.frontFace
import fr.sb.card_composer.groupKey
import java.awt.Dialog
import java.nio.ByteBuffer
import java.util.zip.CRC32
import javax.swing.JFileChooser
import kotlin.io.path.nameWithoutExtension
import kotlin.io.path.writeText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.awt.FileDialog
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeBytes
import kotlin.math.roundToInt
import org.jetbrains.skia.Surface

internal object PngExporter : Exporter {

    override val name get() = "PNG"

    private var withBleed by mutableStateOf(true)
    private var forcePortrait by mutableStateOf(false)
    private var pixelPerInch by mutableStateOf("300")

    @Composable
    override fun ColumnScope.Config() {
        OutlinedTextField(
            value = pixelPerInch,
            onValueChange = { pixelPerInch = it },
            label = { Text("Pixel per inch") },
            isError = parsePixelPerInch(pixelPerInch) == null,
            singleLine = true,
            modifier = Modifier
                .width(128.dp)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = withBleed,
                onCheckedChange = { withBleed = it }
            )
            Text("With bleed")
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = forcePortrait,
                onCheckedChange = { forcePortrait = it }
            )
            Text("Force Portrait")
        }
    }

    override fun isConfigValid(): Boolean = parsePixelPerInch(pixelPerInch) != null

    override fun export(
        cards: List<Card>,
        output: Path,
    ): Flow<Exporter.Progress> {
        val withBleed = withBleed
        val forcePortrait = forcePortrait
        val pixelPerInch = requireNotNull(parsePixelPerInch(pixelPerInch)) { "Invalid resolution" }

        return channelFlow {
            val exportedCards = cards.exported()
            val faces = planPngFiles(exportedCards, output)
            faces.map { (path, _) -> path.parent }.distinct().forEach { it.createDirectories() }
            pngManifest(exportedCards)?.let { output.resolve("Cards.csv").writeText(it) }
            channel.send(Exporter.Progress(0, faces.count()))

            coroutineScope {
                val countFlow = MutableStateFlow(0)
                val all = faces.map { (path, face) ->
                    launch(Dispatchers.Default) {
                        val pngBytes = renderCardFaceBitmap(
                            name = path.nameWithoutExtension,
                            face = face,
                            bleed = if (withBleed) Bleed.All else Bleed.None,
                            rotation = if (forcePortrait && CardSize.isLandscape(face.size)) Rotation.Clockwise else null,
                            pixelPerInch = pixelPerInch,
                        )
                        path.writeBytes(pngBytes)
                        countFlow.update { it + 1 }
                    }
                }

                val transmit = launch {
                    countFlow.collect { count ->
                        channel.send(Exporter.Progress(count, faces.count()))
                    }
                }

                all.joinAll()
                transmit.cancel()
            }

        }.flowOn(Dispatchers.IO)
    }

    internal data class Bleed(
        val top: Boolean = false,
        val bottom: Boolean = false,
        val left: Boolean = false,
        val right: Boolean = false  ,
    ) {
        companion object {
            val None = Bleed()
            val All = Bleed(top = true, bottom = true, left = true, right = true)
        }

        val horizontalCrops: Int = (if (left) 0 else 1) + (if (right) 0 else 1)
        val verticalCrops: Int = (if (top) 0 else 1) + (if (bottom) 0 else 1)

        val horizontalBleeds: Int = (if (left) 1 else 0) + (if (right) 1 else 0)
        val verticalBleeds: Int = (if (top) 1 else 0) + (if (bottom) 1 else 0)
    }

    enum class Rotation {
        Clockwise, CounterClockwise
    }

    override fun requestOutput(parent: Dialog): Path? =
        if (System.getProperty("os.name").startsWith("Mac")) requestDirectoryOnMac(parent)
        else requestDirectoryWithSwing(parent)

    private fun requestDirectoryWithSwing(parent: Dialog): Path? {
        val chooser = JFileChooser()
        chooser.dialogTitle = "Output Directory"
        chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) return null
        return chooser.selectedFile.absoluteFile.toPath()
    }

    // FileDialog is the native dialog, but it can only select directories on macOS.
    private fun requestDirectoryOnMac(parent: Dialog): Path? {
        val property = "apple.awt.fileDialogForDirectories"
        val previousValue = System.getProperty(property)
        System.setProperty(property, "true")
        try {
            val dialog = FileDialog(parent, "Output Directory", FileDialog.LOAD)
            dialog.isVisible = true
            return dialog.files.singleOrNull()?.absoluteFile?.toPath()
        } finally {
            if (previousValue != null) System.setProperty(property, previousValue)
            else System.clearProperty(property)
        }
    }

}

/** Associates each face to export with its file. */
internal fun planPngFiles(cards: List<Card>, directory: Path): List<Pair<Path, CardFace>> {
    val faces = ArrayList<Pair<Path, CardFace>>()
    val backIds = HashSet<String>()
    cards.forEach { card ->
        val groupDirectory = card.groupKey?.let { directory.resolve(sanitizeFileName(it)) } ?: directory
        val cardName = sanitizeFileName(card.name)
        faces.add(groupDirectory.resolve("$cardName - Front.png") to card.frontFace)

        val backId = card.back.id
        if (backId == null) {
            faces.add(groupDirectory.resolve("$cardName - Back.png") to card.backFace)
        } else if (backIds.add(backId)) {
            // Cards of several groups can share the same back.
            faces.add(directory.resolve("Back - ${sanitizeFileName(backId)}.png") to card.backFace)
        }
    }

    // Most macOS and Windows file systems are case-insensitive.
    val conflict = faces.groupBy { (path, _) -> path.toString().lowercase() }.values.firstOrNull { it.size > 1 }
    require(conflict == null) {
        "Several cards would be exported to the same file: ${conflict!!.joinToString { (path, _) -> "'${directory.relativize(path)}'" }}"
    }
    return faces
}

/** Lists the number of copies of each card as CSV, or returns null if there is one of each. */
internal fun pngManifest(cards: List<Card>): String? {
    if (cards.all { it.count == 1 }) return null
    fun csv(vararg values: String) = values.joinToString(",", postfix = "\n") { "\"${it.replace("\"", "\"\"")}\"" }
    return csv("Group", "Name", "Count") +
            cards.joinToString("") { csv(it.groupKey.orEmpty(), it.name, it.count.toString()) }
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
    val density = Density(pixelPerPt)
    val fullCardSize = CardSize.fullSize(face.size)
    ImageComposeScene(
        width = (fullCardSize.width.value * pixelPerPt).roundToInt(),
        height = (fullCardSize.height.value * pixelPerPt).roundToInt(),
    ) {
        CompositionLocalProvider(
            LocalDensity provides density,
            CardTheme.Companion provides face.theme,
            LocalCardSize provides face.size,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(CardTheme.cardBackground)
            ) {
                face.content(this)
            }
        }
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
        width = rotatedWidth - outerBleeding * bleed.horizontalCrops,
        height = rotatedHeight - outerBleeding * bleed.verticalCrops,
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
