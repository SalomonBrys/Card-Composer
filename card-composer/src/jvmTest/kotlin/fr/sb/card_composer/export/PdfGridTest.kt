package fr.sb.card_composer.export

import fr.sb.card_composer.CardSize
import fr.sb.card_composer.PtSize
import fr.sb.card_composer.inch
import fr.sb.card_composer.mm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PdfGridTest {
    private val a4 = PtSize(210.mm, 297.mm)
    private val a4Landscape = PtSize(297.mm, 210.mm)
    private val letter = PtSize(8.5.inch, 11.inch)

    private fun grid(page: PtSize, card: PtSize) = PdfGrid.compute("G", page, card, printerMargin = 2.5.mm)

    @Test
    fun pokerCardsFitThreeByThree() {
        for (page in listOf(a4, letter)) {
            val grid = grid(page, CardSize.Poker.portrait)
            assertEquals(3 to 3, grid.cardsPerRow to grid.rowsPerPage)
        }
    }

    @Test
    fun marksUseTheAvailableSpace() {
        assertEquals(4.82.mm.value, grid(a4, CardSize.Poker.portrait).markLength.value, 0.01f)
        assertEquals(5.mm, grid(a4, PtSize(80.mm, 80.mm)).markLength)
    }

    @Test
    fun bleedAndMarksStayInThePrintableArea() {
        val sizes = listOf(CardSize.Bridge, CardSize.Domino, CardSize.MiniEuropean, CardSize.MiniUS, CardSize.Poker, CardSize.Trump, CardSize.Square)
        for (page in listOf(a4, a4Landscape, letter)) for (size in sizes) {
            val grid = grid(page, size.portrait)
            val margin = minOf(grid.topLeft.x, grid.topLeft.y) - CardSize.bleed - grid.markLength
            assertTrue(margin.value >= 2.5.mm.value - 0.01f, "$size on $page: $margin")
        }
    }

    @Test
    fun tooLargeCardsAreRejected() {
        assertFailsWith<IllegalArgumentException> { grid(a4, PtSize(209.mm, 50.mm)) }
        assertFailsWith<IllegalArgumentException> { grid(a4, PtSize(50.mm, 296.mm)) }
    }

    @Test
    fun cardsCanExactlyFillThePage() {
        for (width in 20..200) for (count in 1..8) {
            val page = PtSize((width * count).mm + (2.5.mm + 2.mm + CardSize.bleed) * 2, 297.mm)
            assertEquals(count, grid(page, PtSize(width.mm, 50.mm)).cardsPerRow, "$count cards of $width mm")
        }
    }
}
