package fr.sb.card_composer.export

import fr.sb.card_composer.Card
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.div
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

    private fun export(exporter: Exporter, output: Path, cards: List<Card>) = runBlocking {
        exporter.export(cards, output).toList()
    }

    private fun <T> exportPdf(cards: List<Card>, check: (PDDocument, List<Exporter.Progress>) -> T): T {
        val output = directory / "cards.pdf"
        val progress = export(PdfExporter, output, cards)
        return Loader.loadPDF(output.toFile()).use { check(it, progress) }
    }

    @Test
    fun exportsPngFiles() {
        export(PngExporter, directory, listOf(testCard("a", group = "G", count = 2), testCard("b")))
        assertEquals(
            setOf("G/a - Front.png", "b - Front.png", "Back - shared.png", "Cards.csv"),
            directory.walk().map { it.relativeTo(directory).invariantSeparatorsPathString }.toSet(),
        )
    }

    @Test
    fun exportsPdfPages() {
        // 9 poker cards per A4 page, each followed by its backs.
        exportPdf(listOf(testCard("a", count = 10))) { document, _ ->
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
        exportPdf(listOf(testCard("a", group = "G", count = 10), testCard("b", count = 2))) { _, progress ->
            assertEquals(listOf(9, 10, 12).map { Exporter.Progress(it, 12) }, progress)
        }
    }

    @Test
    fun pdfStoresTheImagesOfCopiesOnce() {
        exportPdf(listOf(testCard("a", count = 36))) { document, _ ->
            assertEquals(8, document.numberOfPages)
            val images = document.pages.flatMap { page ->
                page.resources.xObjectNames.map { page.resources.getXObject(it).cosObject }
            }
            // One image per position in the 3x3 grid, since the bleed differs, for each side.
            assertEquals(18, images.distinctBy { System.identityHashCode(it) }.size)
        }
    }
}
