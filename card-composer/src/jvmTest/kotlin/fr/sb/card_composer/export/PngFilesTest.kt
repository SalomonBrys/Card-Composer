package fr.sb.card_composer.export

import fr.sb.card_composer.Card
import fr.sb.card_composer.CardSize
import fr.sb.card_composer.CardTheme
import kotlin.io.path.Path
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal fun testCard(name: String, group: String? = null, backId: String? = "shared", count: Int = 1) = Card(
    size = CardSize.Poker.portrait,
    theme = CardTheme.default,
    name = name,
    back = Card.Back(backId) {},
    group = group,
    count = count,
) {}

class PngFilesTest {
    private val directory = Path("out")

    private fun filesOf(vararg cards: Card) = planPngFiles(cards.toList(), directory)
        .map { (path, _) -> directory.relativize(path).invariantSeparatorsPathString }

    @Test
    fun forbiddenCharactersAreReplaced() {
        assertEquals(
            listOf("_/Fire_Ice_ - Front.png", "_/Fire_Ice_ - Back.png"),
            filesOf(testCard("Fire/Ice?", group = "..", backId = null)),
        )
    }

    @Test
    fun conflictingFilesAreRejected() {
        assertFailsWith<IllegalArgumentException> { filesOf(testCard("Fire"), testCard("fire")) }
        assertFailsWith<IllegalArgumentException> { filesOf(testCard("a/b"), testCard("a:b")) }
        assertEquals(3, filesOf(testCard("C", group = "A - B"), testCard("B - C", group = "A")).size)
    }

    @Test
    fun sharedBacksAreExportedOnceInTheRootDirectory() {
        assertEquals(
            listOf("G/a - Front.png", "Back - shared.png", "H/b - Front.png"),
            filesOf(testCard("a", group = "G"), testCard("b", group = "H")),
        )
    }

    @Test
    fun manifestListsCounts() {
        assertEquals(null, pngManifest(listOf(testCard("a"))))
        assertEquals(
            "\"Group\",\"Name\",\"Count\"\n\"G\",\"a \"\"b\"\"\",\"3\"\n",
            pngManifest(listOf(testCard("a \"b\"", group = "G", count = 3))),
        )
    }

    @Test
    fun exportedCardsAreChecked() {
        assertEquals(listOf("b"), listOf(testCard("a", count = 0), testCard("b")).exported().map { it.name })
        assertFailsWith<IllegalArgumentException> { listOf(testCard("a", count = 0)).exported() }
        assertFailsWith<IllegalArgumentException> { testCard("a", count = -1) }
        assertFailsWith<IllegalArgumentException> {
            listOf(testCard("a"), testCard("b").copy(size = CardSize.Tarot.portrait)).exported()
        }
    }
}
