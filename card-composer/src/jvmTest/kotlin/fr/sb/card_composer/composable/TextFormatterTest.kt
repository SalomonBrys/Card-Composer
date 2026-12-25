package fr.sb.card_composer.composable

import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import kotlin.test.Test
import kotlin.test.assertEquals

class TextFormatterTest {
    @Test
    fun appliesStylesToTheirContent() {
        val text = TextFormatter().formatted("a <b>bold</b> word")
        assertEquals("a bold word", text.text)
        val span = text.spanStyles.single()
        assertEquals(FontWeight.Bold, span.item.fontWeight)
        assertEquals("bold", text.text.substring(span.start, span.end))
    }

    @Test
    fun closesTheLastOrAllStyles() {
        val last = TextFormatter().formatted("<b>a<i>b<//>c</b>")
        assertEquals(setOf(0 to 3, 1 to 2), last.spanStyles.map { it.start to it.end }.toSet())
        val all = TextFormatter().formatted("<b>a<i>b</*>c")
        assertEquals(setOf(0 to 2, 1 to 2), all.spanStyles.map { it.start to it.end }.toSet())
    }

    @Test
    fun insertsUnicodeCharacters() {
        assertEquals("♥ 🂡", TextFormatter().formatted("<#2665> <#1F0A1>").text)
    }

    @Test
    fun appendsAfterExistingText() {
        val text = buildAnnotatedString {
            append("Cost: ")
            append(TextFormatter(), "<b>3</b> gold")
        }
        val span = text.spanStyles.single()
        assertEquals("3", text.text.substring(span.start, span.end))
    }
}
