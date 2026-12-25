package fr.sb.card_composer.export

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp
import fr.sb.card_composer.Card
import fr.sb.card_composer.CardFace
import fr.sb.card_composer.CardSize
import fr.sb.card_composer.CardTheme
import fr.sb.card_composer.Pt
import fr.sb.card_composer.PtSize
import fr.sb.card_composer.UNGROUPED_LABEL
import fr.sb.card_composer.backFace
import fr.sb.card_composer.frontFace
import fr.sb.card_composer.fullName
import fr.sb.card_composer.groupKey
import fr.sb.card_composer.inch
import fr.sb.card_composer.mm
import fr.sb.card_composer.pt
import java.awt.Dialog
import javax.swing.JOptionPane
import kotlin.io.path.exists
import kotlin.io.path.name
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.awt.FileDialog
import java.io.FilenameFilter
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.absolutePathString

internal object PdfExporter : Exporter {
    override val name: String get() = "PDF"

    enum class Format(val size: PtSize) {
        A5(PtSize(148.mm, 210.mm)),
        A4(PtSize(210.mm, 297.mm)),
        A3(PtSize(297.mm, 420.mm)),
        Letter(PtSize(8.5.inch, 11.inch)),
        Legal(PtSize(8.5.inch, 14.inch)),
        Tabloid(PtSize(11.inch, 17.inch)),
    }
    private var format: Format by mutableStateOf(Format.A4)

    enum class Orientation { Portrait, Landscape }
    private var orientation: Orientation by mutableStateOf(Orientation.Portrait)

    private var withBacks by mutableStateOf(true)
    private var forcePageOrientation by mutableStateOf(false)
    private var pixelPerInch by mutableStateOf("300")
    private var printerMargin by mutableStateOf("2.5")

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun ColumnScope.Config() {
        var formatExpanded by remember { mutableStateOf(false) }
        ExposedDropdownMenuBox(
            expanded = formatExpanded,
            onExpandedChange = { formatExpanded = it },
            modifier = Modifier.width(160.dp)
        ) {
            OutlinedTextField(
                value = format.name,
                onValueChange = {},
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = formatExpanded) },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                singleLine = true,
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .pointerHoverIcon(PointerIcon.Default, true)
            )
            ExposedDropdownMenu(
                expanded = formatExpanded,
                onDismissRequest = { formatExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text("A5") },
                    onClick = {
                        format = Format.A5
                        formatExpanded = false
                    },
                )
                DropdownMenuItem(
                    text = { Text("A4") },
                    onClick = {
                        format = Format.A4
                        formatExpanded = false
                    },
                )
                DropdownMenuItem(
                    text = { Text("A3") },
                    onClick = {
                        format = Format.A3
                        formatExpanded = false
                    },
                )
                DropdownMenuItem(
                    text = { Text("US Letter") },
                    onClick = {
                        format = Format.Letter
                        formatExpanded = false
                    },
                )
                DropdownMenuItem(
                    text = { Text("US Legal") },
                    onClick = {
                        format = Format.Legal
                        formatExpanded = false
                    },
                )
                DropdownMenuItem(
                    text = { Text("US Tabloid") },
                    onClick = {
                        format = Format.Tabloid
                        formatExpanded = false
                    },
                )
            }
        }

        var orientationExpanded by remember { mutableStateOf(false) }
        ExposedDropdownMenuBox(
            expanded = orientationExpanded,
            onExpandedChange = { orientationExpanded = it },
            modifier = Modifier.width(160.dp)
        ) {
            OutlinedTextField(
                value = orientation.name,
                onValueChange = {},
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = orientationExpanded) },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                singleLine = true,
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .pointerHoverIcon(PointerIcon.Default, true)
            )
            ExposedDropdownMenu(
                expanded = orientationExpanded,
                onDismissRequest = { orientationExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Portrait") },
                    onClick = {
                        orientation = Orientation.Portrait
                        orientationExpanded = false
                    },
                )
                DropdownMenuItem(
                    text = { Text("Landscape") },
                    onClick = {
                        orientation = Orientation.Landscape
                        orientationExpanded = false
                    },
                )
            }
        }

        OutlinedTextField(
            value = pixelPerInch,
            onValueChange = { pixelPerInch = it },
            label = { Text("Pixel per inch") },
            isError = parsePixelPerInch(pixelPerInch) == null,
            singleLine = true,
            modifier = Modifier
                .width(128.dp)
        )

        OutlinedTextField(
            value = printerMargin,
            onValueChange = { printerMargin = it },
            label = { Text("Printer margin (mm)") },
            isError = parsePrinterMargin(printerMargin) == null,
            singleLine = true,
            modifier = Modifier
                .width(192.dp)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = withBacks,
                onCheckedChange = { withBacks = it }
            )
            Text("Include backs")
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = forcePageOrientation,
                onCheckedChange = { forcePageOrientation = it }
            )
            Text("Force image orientation")
        }

    }

    override fun isConfigValid(): Boolean =
        parsePixelPerInch(pixelPerInch) != null && parsePrinterMargin(printerMargin) != null

    private class Config(
        val pageSize: PtSize,
        val orientation: Orientation,
        val withBacks: Boolean,
        val forcePageOrientation: Boolean,
        val pixelPerInch: Int,
        val printerMargin: Pt,
    )

    private fun currentConfig() = Config(
        pageSize = when (orientation) {
            Orientation.Portrait -> format.size
            Orientation.Landscape -> PtSize(format.size.height, format.size.width)
        },
        orientation = orientation,
        withBacks = withBacks,
        forcePageOrientation = forcePageOrientation,
        pixelPerInch = requireNotNull(parsePixelPerInch(pixelPerInch)) { "Invalid resolution" },
        printerMargin = requireNotNull(parsePrinterMargin(printerMargin)) { "Invalid printer margin" },
    )

    private fun parsePrinterMargin(text: String): Pt? =
        text.trim().replace(',', '.').toFloatOrNull()?.takeIf { it in 0f..50f }?.mm

    override fun export(cards: List<Card>, output: Path): Flow<Exporter.Progress> =
        export(cards, output, currentConfig())

    private fun export(cards: List<Card>, output: Path, config: Config): Flow<Exporter.Progress> =
        flow {
            val exportedCards = cards.exported()
            val totalCopies = exportedCards.sumOf { it.count }
            val groups = exportedCards.groupBy { it.groupKey ?: UNGROUPED_LABEL }

            groups.forEach { (groupName, group) ->
                require(group.map { it.size }.distinct().size == 1) { "All cards of group '$groupName' must be of the same size" }
            }

            var exportedCopies = 0
            PDDocument().use { doc ->
                val images = HashMap<ImageKey, PDImageXObject>()
                groups.forEach { (groupName, group) ->
                    doc.addGroupPages(groupName, group, config, images).collect { pageCopies ->
                        exportedCopies += pageCopies
                        emit(Exporter.Progress(exportedCopies, totalCopies))
                    }
                }
                doc.save(output.absolutePathString())
            }
        }.flowOn(Dispatchers.IO)

    /** Emits the number of cards of each sheet, once it is added. */
    private fun PDDocument.addGroupPages(
        groupName: String,
        cards: List<Card>,
        config: Config,
        images: MutableMap<ImageKey, PDImageXObject>,
    ): Flow<Int> =
        flow {
            val pageSize = config.pageSize
            val originalCardSize = cards.first().size
            val originalCardOrientation = if (CardSize.isPortrait(originalCardSize)) Orientation.Portrait else Orientation.Landscape
            val rotate = config.forcePageOrientation && (config.orientation != originalCardOrientation)
            val cardSize =
                if (rotate) PtSize(originalCardSize.height, originalCardSize.width)
                else originalCardSize
            val grid = PdfGrid.compute(groupName, pageSize, cardSize, config.printerMargin)
            val pageFaceMaker = PageFaceMaker(
                document = this@addGroupPages,
                pageSize = pageSize,
                grid = grid,
                cardSize = cardSize,
                bleedSize = CardSize.bleed,
                pixelPerInch = config.pixelPerInch,
                images = images,
            )

            buildList {
                for (card in cards) {
                    repeat(card.count) {
                        add(card)
                    }
                }
            }.chunked(grid.cardsPerRow).chunked(grid.rowsPerPage).forEach { rows ->
                pageFaceMaker.addFacesPage(
                    rows = rows.map { row -> row.map { SourcedFace("${it.fullName} - Front", it, it.frontFace) } },
                    invertX = false,
                    withMarks = true,
                    rotation = if (rotate) PngExporter.Rotation.Clockwise else null
                )
                if (config.withBacks) {
                    pageFaceMaker.addFacesPage(
                        rows = rows.map { row -> row.map { SourcedFace("${it.fullName} - Back", it.back.id ?: it.back, it.backFace) } },
                        invertX = true,
                        withMarks = false,
                        rotation = if (rotate) PngExporter.Rotation.CounterClockwise else null
                    )
                }
                emit(rows.sumOf { it.size })
            }
        }

    /** @property source Two faces with equal sources, sizes and themes have the same content. */
    private class SourcedFace(
        val name: String,
        val source: Any,
        val face: CardFace,
    )

    private data class ImageKey(
        val source: Any,
        val size: PtSize,
        val theme: CardTheme,
        val bleed: PngExporter.Bleed,
        val rotation: PngExporter.Rotation?,
    )

    private class PageFaceMaker(
        val document: PDDocument,
        val pageSize: PtSize,
        val grid: PdfGrid,
        val cardSize: PtSize,
        val bleedSize : Pt,
        val pixelPerInch: Int,
        // Shared by all pages, so that the copies of an image are rendered and stored only once.
        val images: MutableMap<ImageKey, PDImageXObject>,
    ) {
        suspend fun addFacesPage(
            rows: List<List<SourcedFace>>,
            invertX: Boolean,
            rotation: PngExporter.Rotation?,
            withMarks: Boolean,
        ) {
            coroutineScope {
                val page = PDPage(PDRectangle(pageSize.width.value, pageSize.height.value))

                class Render(
                    val key: ImageKey,
                    val bleed: PngExporter.Bleed,
                )

                val pngs = LinkedHashMap<ImageKey, Pair<String, Deferred<ByteArray>>>()

                val renderRows = rows.mapIndexed { rowIndex, row ->
                    row.mapIndexed { cardIndex, sourced ->
                        val bleed = PngExporter.Bleed(
                            top = rowIndex == 0,
                            bottom = (
                                    // last row
                                    rowIndex == rows.lastIndex
                                    // Second to last row with nothing under
                                ||  (rowIndex == rows.lastIndex - 1 && cardIndex !in rows.last().indices)
                            ),
                            left = if (invertX) cardIndex == row.lastIndex else cardIndex == 0,
                            right = if (invertX) cardIndex == 0 else cardIndex == row.lastIndex,
                        )
                        val face = sourced.face
                        val key = ImageKey(sourced.source, face.size, face.theme, bleed, rotation)
                        if (key !in images && key !in pngs) {
                            pngs[key] = sourced.name to async(Dispatchers.Default) {
                                renderCardFaceBitmap(
                                    name = sourced.name,
                                    face = face,
                                    bleed = bleed,
                                    rotation = rotation,
                                    pixelPerInch = pixelPerInch,
                                )
                            }
                        }
                        Render(key, bleed)
                    }
                }

                pngs.forEach { (key, value) ->
                    val (name, png) = value
                    images[key] = PDImageXObject.createFromByteArray(document, png.await(), "$name.png")
                }

                val topLeft = grid.topLeft
                PDPageContentStream(document, page).use { stream ->
                    renderRows.forEachIndexed { rowIndex, row ->
                        row.forEachIndexed { cardIndex, render ->
                            val image = images.getValue(render.key)

                            var x: Pt =
                                if (invertX) topLeft.x + cardSize.width * (grid.cardsPerRow - cardIndex - 1)
                                else topLeft.x + cardSize.width * cardIndex
                            var y: Pt = topLeft.y + cardSize.height * (grid.rowsPerPage - rowIndex - 1) // Y is inverted on PDFs

                            if (render.bleed.left) x -= bleedSize
                            if (render.bleed.bottom) y -= bleedSize // Y is inverted on PDFs

                            val width: Pt = cardSize.width + bleedSize * render.bleed.horizontalBleeds
                            val height: Pt = cardSize.height + bleedSize * render.bleed.verticalBleeds

                            stream.drawImage(image, x.value, y.value, width.value, height.value)
                        }
                    }

                    if (withMarks) {
                        stream.setLineWidth(0.1.mm.value)
                        stream.setStrokingColor(0.0f, 0.0f, 0.0f)
                        val markLength = grid.markLength

                        repeat(grid.cardsPerRow + 1) {
                            stream.moveTo((topLeft.x + cardSize.width * it).value, (page.cropBox.upperRightY.pt - topLeft.y + bleedSize).value)
                            stream.lineTo((topLeft.x + cardSize.width * it).value, (page.cropBox.upperRightY.pt - topLeft.y + bleedSize + markLength).value)
                            stream.stroke()

                            stream.moveTo((topLeft.x + cardSize.width * it).value, (topLeft.y - bleedSize).value)
                            stream.lineTo((topLeft.x + cardSize.width * it).value, (topLeft.y - bleedSize - markLength).value)
                            stream.stroke()
                        }

                        repeat(grid.rowsPerPage + 1) {
                            stream.moveTo((topLeft.x - bleedSize).value, (topLeft.y + cardSize.height * it).value)
                            stream.lineTo((topLeft.x - bleedSize - markLength).value, (topLeft.y + cardSize.height * it).value)
                            stream.stroke()

                            stream.moveTo((page.cropBox.upperRightX.pt - topLeft.x + bleedSize).value, (topLeft.y + cardSize.height * it).value)
                            stream.lineTo((page.cropBox.upperRightX.pt - topLeft.x + bleedSize + markLength).value, (topLeft.y + cardSize.height * it).value)
                            stream.stroke()
                        }
                    }
                }
                document.addPage(page)
            }
        }
    }

    override fun requestOutput(parent: Dialog): Path? {
        val dialog = FileDialog(parent, "Output File", FileDialog.SAVE)
        dialog.filenameFilter = FilenameFilter { _, name -> name.endsWith(".pdf") }
        dialog.file = "cards.pdf"
        dialog.isVisible = true
        val file = dialog.files.singleOrNull() ?: return null
        if (file.extension.equals("pdf", ignoreCase = true)) return Path(file.absolutePath)

        // The dialog has only checked the file without its extension.
        val path = Path(file.absolutePath + ".pdf")
        if (path.exists()) {
            val answer = JOptionPane.showConfirmDialog(
                parent, "${path.name} already exists. Do you want to replace it?", "Export", JOptionPane.YES_NO_OPTION
            )
            if (answer != JOptionPane.YES_OPTION) return null
        }
        return path
    }

}
