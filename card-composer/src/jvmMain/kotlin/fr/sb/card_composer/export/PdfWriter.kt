package fr.sb.card_composer.export

import fr.sb.card_composer.Card
import fr.sb.card_composer.CardFace
import fr.sb.card_composer.CardSize
import fr.sb.card_composer.CardTheme
import fr.sb.card_composer.Pt
import fr.sb.card_composer.PtSize
import fr.sb.card_composer.UNGROUPED_LABEL
import fr.sb.card_composer.backFace
import fr.sb.card_composer.flipped
import fr.sb.card_composer.frontFace
import fr.sb.card_composer.fullName
import fr.sb.card_composer.groupKey
import fr.sb.card_composer.inch
import fr.sb.card_composer.mm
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
import java.nio.file.Path

/** @property size The size of the page in portrait. */
internal enum class PageFormat(val label: String, val size: PtSize) {
    A5("A5", PtSize(148.mm, 210.mm)),
    A4("A4", PtSize(210.mm, 297.mm)),
    A3("A3", PtSize(297.mm, 420.mm)),
    Letter("US Letter", PtSize(8.5.inch, 11.inch)),
    Legal("US Legal", PtSize(8.5.inch, 14.inch)),
    Tabloid("US Tabloid", PtSize(11.inch, 17.inch)),
}

internal enum class Orientation { Portrait, Landscape }

/** @property forceImageOrientation Whether to rotate the cards whose orientation is not that of the page. */
internal data class PdfConfig(
    val format: PageFormat = PageFormat.A4,
    val orientation: Orientation = Orientation.Portrait,
    val withBacks: Boolean = true,
    val forceImageOrientation: Boolean = false,
    val pixelPerInch: Int = 300,
    val printerMargin: Pt = 2.5.mm,
) {
    val pageSize: PtSize
        get() = when (orientation) {
            Orientation.Portrait -> format.size
            Orientation.Landscape -> format.size.flipped
        }
}

/** Exports cards to a PDF file, with a new page for each group. */
internal fun exportPdf(cards: List<Card>, config: PdfConfig, output: Path): Flow<ExportProgress> =
    flow {
        val exportedCards = cards.exported()
        val groups = exportedCards.groupBy { it.groupKey ?: UNGROUPED_LABEL }
        groups.forEach { (groupName, group) ->
            require(group.distinctBy { it.size }.size == 1) { "All cards of group '$groupName' must be of the same size" }
        }

        val totalCopies = exportedCards.sumOf { it.count }
        var exportedCopies = 0
        PDDocument().use { document ->
            val writer = PdfWriter(document, config)
            groups.forEach { (groupName, group) ->
                writer.addGroup(groupName, group) { sheetCopies ->
                    exportedCopies += sheetCopies
                    emit(ExportProgress(exportedCopies, totalCopies))
                }
            }
            document.save(output.toFile())
        }
    }.flowOn(Dispatchers.IO)

private class PdfWriter(
    private val document: PDDocument,
    private val config: PdfConfig,
) {
    // Fronts and backs turn in opposite directions, so that they match once the sheet is flipped.
    private enum class Side(val rotation: Rotation) {
        Front(Rotation.Clockwise),
        Back(Rotation.CounterClockwise),
    }

    /** @property source The card, or the back if it is shared: equal sources with equal sizes and themes look the same. */
    private data class ImageKey(
        val source: Any,
        val size: PtSize,
        val theme: CardTheme,
        val bleed: Bleed,
        val rotation: Rotation?,
    )

    // Shared by all pages, so that the copies of an image are rendered and stored only once.
    private val images = HashMap<ImageKey, PDImageXObject>()

    /** Adds the pages of a group, and calls [onSheetAdded] with the number of cards of each sheet. */
    suspend fun addGroup(groupName: String, cards: List<Card>, onSheetAdded: suspend (Int) -> Unit) {
        val originalSize = cards.first().size
        val orientation = if (CardSize.isPortrait(originalSize)) Orientation.Portrait else Orientation.Landscape
        val rotate = config.forceImageOrientation && config.orientation != orientation
        val grid = PdfGrid.compute(
            groupName = groupName,
            pageSize = config.pageSize,
            cardSize = if (rotate) originalSize.flipped else originalSize,
            printerMargin = config.printerMargin,
        )

        val copies = cards.flatMap { card -> List(card.count) { card } }
        copies.chunked(grid.cardsPerPage).forEach { sheet ->
            addPage(grid, sheet, Side.Front, rotate)
            if (config.withBacks) addPage(grid, sheet, Side.Back, rotate)
            onSheetAdded(sheet.size)
        }
    }

    private suspend fun addPage(grid: PdfGrid, cards: List<Card>, side: Side, rotate: Boolean) {
        val placements = grid.placements(cards.size, mirrored = side == Side.Back)
        val keys = cards.zip(placements) { card, placement ->
            val face = card.faceOf(side)
            ImageKey(
                source = if (side == Side.Front) card else card.back.id ?: card.back,
                size = face.size,
                theme = face.theme,
                bleed = placement.bleed,
                rotation = side.rotation.takeIf { rotate },
            )
        }
        addImages(cards, keys, side)

        val page = PDPage(PDRectangle(config.pageSize.width.value, config.pageSize.height.value))
        PDPageContentStream(document, page).use { stream ->
            keys.zip(placements).forEach { (key, placement) ->
                val (offset, size) = placement
                stream.drawImage(images.getValue(key), offset.x.value, offset.y.value, size.width.value, size.height.value)
            }
            if (side == Side.Front) stream.drawCutMarks(grid)
        }
        document.addPage(page)
    }

    /** Renders, in parallel, the images that are not in the document yet. */
    private suspend fun addImages(cards: List<Card>, keys: List<ImageKey>, side: Side) = coroutineScope {
        cards.zip(keys)
            .distinctBy { (_, key) -> key }
            .filter { (_, key) -> key !in images }
            .map { (card, key) ->
                val name = "${card.fullName} - $side"
                val png = async { renderCardFaceBitmap(name, card.faceOf(side), key.bleed, key.rotation, config.pixelPerInch) }
                Triple(key, name, png)
            }
            .forEach { (key, name, png) ->
                images[key] = PDImageXObject.createFromByteArray(document, png.await(), "$name.png")
            }
    }

    private fun Card.faceOf(side: Side): CardFace = when (side) {
        Side.Front -> frontFace
        Side.Back -> backFace
    }

    private fun PDPageContentStream.drawCutMarks(grid: PdfGrid) {
        setLineWidth(0.1.mm.value)
        setStrokingColor(0f, 0f, 0f)
        grid.cutMarks.forEach { (start, end) ->
            moveTo(start.x.value, start.y.value)
            lineTo(end.x.value, end.y.value)
            stroke()
        }
    }
}
