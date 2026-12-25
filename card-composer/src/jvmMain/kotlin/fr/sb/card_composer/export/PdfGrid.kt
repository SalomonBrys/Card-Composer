package fr.sb.card_composer.export

import fr.sb.card_composer.CardSize
import fr.sb.card_composer.Pt
import fr.sb.card_composer.PtOffset
import fr.sb.card_composer.PtSize
import fr.sb.card_composer.mm
import kotlin.math.floor

/**
 * The layout of a PDF page: a centered grid of adjacent cards, surrounded by their bleed, then by cut marks.
 *
 * All positions are in PDF coordinates: the origin is the bottom left corner of the page.
 */
internal class PdfGrid private constructor(
    private val cardSize: PtSize,
    val cardsPerRow: Int,
    val rowsPerPage: Int,
    /** The bottom left corner of the grid, without its bleed. */
    val origin: PtOffset,
    val markLength: Pt,
) {
    /** Where to draw a card, [bleed] included. */
    data class Placement(
        val offset: PtOffset,
        val size: PtSize,
        val bleed: Bleed,
    )

    data class Line(val start: PtOffset, val end: PtOffset)

    val cardsPerPage: Int get() = cardsPerRow * rowsPerPage

    /**
     * Places cards row by row, from the top left corner, or from the top right one if [mirrored].
     *
     * Cards only have a bleed on the sides that have no neighbour.
     */
    fun placements(cardCount: Int, mirrored: Boolean): List<Placement> {
        require(cardCount <= cardsPerPage) { "$cardCount cards do not fit in a page of $cardsPerPage" }
        return List(cardCount) { index ->
            val row = index / cardsPerRow
            val position = index % cardsPerRow
            val isFirst = position == 0
            val isLast = position == cardsPerRow - 1 || index == cardCount - 1
            val bleed = Bleed(
                top = row == 0,
                bottom = index + cardsPerRow >= cardCount,
                left = if (mirrored) isLast else isFirst,
                right = if (mirrored) isFirst else isLast,
            )
            val column = if (mirrored) cardsPerRow - 1 - position else position
            val cardX = origin.x + cardSize.width * column
            val cardY = origin.y + cardSize.height * (rowsPerPage - 1 - row)
            Placement(
                offset = PtOffset(
                    x = if (bleed.left) cardX - CardSize.bleed else cardX,
                    y = if (bleed.bottom) cardY - CardSize.bleed else cardY,
                ),
                size = PtSize(
                    width = cardSize.width + CardSize.bleed * bleed.horizontalCount,
                    height = cardSize.height + CardSize.bleed * bleed.verticalCount,
                ),
                bleed = bleed,
            )
        }
    }

    /** The marks that show where to cut, on the four sides of the grid. */
    val cutMarks: List<Line> get() {
        val left = origin.x - CardSize.bleed
        val right = origin.x + cardSize.width * cardsPerRow + CardSize.bleed
        val bottom = origin.y - CardSize.bleed
        val top = origin.y + cardSize.height * rowsPerPage + CardSize.bleed
        return buildList {
            for (column in 0..cardsPerRow) {
                val x = origin.x + cardSize.width * column
                add(Line(PtOffset(x, top), PtOffset(x, top + markLength)))
                add(Line(PtOffset(x, bottom), PtOffset(x, bottom - markLength)))
            }
            for (row in 0..rowsPerPage) {
                val y = origin.y + cardSize.height * row
                add(Line(PtOffset(left, y), PtOffset(left - markLength, y)))
                add(Line(PtOffset(right, y), PtOffset(right + markLength, y)))
            }
        }
    }

    companion object {
        private val minMarkLength = 2.mm
        private val maxMarkLength = 5.mm

        // The tolerance absorbs rounding errors when cards exactly fill the available space.
        private fun countFitting(available: Pt, size: Pt): Int = floor(available / size + 0.001f).toInt()

        /** @param printerMargin The area along the edges of the page where nothing must be printed. */
        fun compute(groupName: String, pageSize: PtSize, cardSize: PtSize, printerMargin: Pt): PdfGrid {
            val margin = printerMargin + minMarkLength + CardSize.bleed
            val cardsPerRow = countFitting(pageSize.width - margin * 2, cardSize.width)
            require(cardsPerRow > 0) {
                "The width of the cards of group '$groupName' is too large to fit on the requested page"
            }
            val rowsPerPage = countFitting(pageSize.height - margin * 2, cardSize.height)
            require(rowsPerPage > 0) {
                "The height of the cards of group '$groupName' is too large to fit on the requested page"
            }
            val origin = PtOffset(
                x = (pageSize.width - cardSize.width * cardsPerRow) / 2,
                y = (pageSize.height - cardSize.height * rowsPerPage) / 2,
            )
            return PdfGrid(
                cardSize = cardSize,
                cardsPerRow = cardsPerRow,
                rowsPerPage = rowsPerPage,
                origin = origin,
                markLength = (minOf(origin.x, origin.y) - CardSize.bleed - printerMargin)
                    .coerceIn(minMarkLength, maxMarkLength),
            )
        }
    }
}
