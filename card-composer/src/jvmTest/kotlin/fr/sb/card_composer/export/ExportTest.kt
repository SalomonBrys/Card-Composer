package fr.sb.card_composer.export

import fr.sb.card_composer.Card
import kotlin.io.path.div
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.relativeTo
import kotlin.io.path.walk
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalPathApi::class)
class ExportTest {
    private val directory = createTempDirectory("card-composer")

    @AfterTest
    fun cleanup() = directory.deleteRecursively()

    private fun checkPdf(cards: List<Card>, config: PdfConfig = PdfConfig(), check: (PDDocument, List<ExportProgress>) -> Unit) {
        val output = directory / "cards.pdf"
        val progress = runBlocking { exportPdf(cards, config, output).toList() }
        Loader.loadPDF(output.toFile()).use { check(it, progress) }
    }

    @Test
    fun exportsPngFiles() {
        val cards = listOf(testCard("a", group = "G", count = 2), testCard("b"))
        val progress = runBlocking { exportPng(cards, PngConfig(), directory).toList() }
        assertEquals((0..3).map { ExportProgress(it, 3) }, progress)
        assertEquals(
            setOf("G/a - Front.png", "b - Front.png", "Back - shared.png", "Cards.csv"),
            directory.walk().map { it.relativeTo(directory).invariantSeparatorsPathString }.toSet(),
        )
    }

    @Test
    fun exportsPdfPages() {
        // 9 poker cards per A4 page, each followed by its backs.
        checkPdf(listOf(testCard("a", count = 10))) { document, _ ->
            assertEquals(4, document.numberOfPages)
        }
    }

    @Test
    fun resolutionIsBounded() {
        assertNotNull(parsePixelPerInch("300"))
        listOf("", "x", "0", "-1", "100000").forEach { assertNull(parsePixelPerInch(it)) }
    }

    @Test
    fun pdfProgressCountsCopies() {
        checkPdf(listOf(testCard("a", group = "G", count = 10), testCard("b", count = 2))) { _, progress ->
            assertEquals(listOf(9, 10, 12).map { ExportProgress(it, 12) }, progress)
        }
    }

    @Test
    fun pdfStoresTheImagesOfCopiesOnce() {
        checkPdf(listOf(testCard("a", count = 36))) { document, _ ->
            assertEquals(8, document.numberOfPages)
            val images = document.pages.flatMap { page ->
                page.resources.xObjectNames.map { page.resources.getXObject(it).cosObject }
            }
            // One image per position in the 3x3 grid, since the bleed differs, for each side.
            assertEquals(18, images.distinctBy { System.identityHashCode(it) }.size)
        }
    }

    @Test
    fun backsAreOptional() {
        checkPdf(listOf(testCard("a")), PdfConfig(withBacks = false)) { document, _ ->
            assertEquals(1, document.numberOfPages)
        }
    }

    @Test
    fun imagesCanBeRotatedToFillThePage() {
        val config = PdfConfig(orientation = Orientation.Landscape, withBacks = false)
        // 4x2 cards that keep their orientation, 3x3 rotated ones.
        checkPdf(listOf(testCard("a", count = 9)), config) { document, _ -> assertEquals(2, document.numberOfPages) }
        checkPdf(listOf(testCard("a", count = 9)), config.copy(forceImageOrientation = true)) { document, _ ->
            assertEquals(1, document.numberOfPages)
        }
    }

    @Test
    fun defaultSettingsAreValid() {
        listOf(PngExporter(), PdfExporter()).forEach { assertTrue(it.isConfigValid, it.name) }
    }
}
