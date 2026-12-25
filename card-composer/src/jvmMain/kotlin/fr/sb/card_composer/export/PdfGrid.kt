package fr.sb.card_composer.export

import fr.sb.card_composer.CardSize
import fr.sb.card_composer.Pt
import fr.sb.card_composer.PtOffset
import fr.sb.card_composer.PtSize
import fr.sb.card_composer.mm
import kotlin.math.floor

/** The layout of a PDF page: a centered grid of adjacent cards, surrounded by their bleed, then by cut marks. */
internal class PdfGrid(
    val cardsPerRow: Int,
    val rowsPerPage: Int,
    val topLeft: PtOffset,
    val markLength: Pt,
) {
    companion object {
        private val minMarkLength = 2.mm
        private val maxMarkLength = 5.mm

        // The tolerance absorbs rounding errors when cards exactly fill the available space.
        private fun countFitting(available: Pt, size: Pt): Int = floor(available / size + 0.001f).toInt()

        /** @param printerMargin The area along the edges of the page where nothing must be printed. */
        fun compute(groupName: String, pageSize: PtSize, cardSize: PtSize, printerMargin: Pt): PdfGrid {
            val margin = printerMargin + minMarkLength + CardSize.bleed
            val available = PtSize(pageSize.width - margin * 2, pageSize.height - margin * 2)
            val cardsPerRow = countFitting(available.width, cardSize.width)
            require(cardsPerRow > 0) {
                "The width of the cards of group '$groupName' is too large to fit on the requested page"
            }
            val rowsPerPage = countFitting(available.height, cardSize.height)
            require(rowsPerPage > 0) {
                "The height of the cards of group '$groupName' is too large to fit on the requested page"
            }
            val topLeft = PtOffset(
                x = (pageSize.width - cardSize.width * cardsPerRow) / 2,
                y = (pageSize.height - cardSize.height * rowsPerPage) / 2,
            )
            return PdfGrid(
                cardsPerRow = cardsPerRow,
                rowsPerPage = rowsPerPage,
                topLeft = topLeft,
                markLength = (minOf(topLeft.x, topLeft.y) - CardSize.bleed - printerMargin)
                    .coerceIn(minMarkLength, maxMarkLength),
            )
        }
    }
}
