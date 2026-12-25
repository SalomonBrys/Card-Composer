package fr.sb.card_composer.composable

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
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

    private val colors = TextFormatter {
        style("c") { SpanStyle(color = if (it == "red") Color.Red else Color.Blue) }
    }

    // Compose applies spans in order: the last one that covers a character wins.
    private fun AnnotatedString.colorOf(char: Char): Color {
        val index = text.indexOf(char)
        return spanStyles.last { index in it.start until it.end }.item.color
    }

    @Test
    fun innerStyleOverridesOuterStyleStartingAtTheSamePosition() {
        val nested = colors.formatted("<c:red><c:blue>B</c>A</c>")
        assertEquals(Color.Blue, nested.colorOf('B'))
        assertEquals(Color.Red, nested.colorOf('A'))
        assertEquals(Color.Blue, colors.formatted("<c:red,c:blue>B</*>").colorOf('B'))
    }

    @Test
    fun stylesCanOverlap() {
        val text = TextFormatter().formatted("<b>a<i>b</b>c</i>d")
        fun covered(select: (SpanStyle) -> Boolean) = text.text.indices
            .filter { i -> text.spanStyles.any { i in it.start until it.end && select(it.item) } }
        assertEquals(listOf(0, 1), covered { it.fontWeight != null })
        assertEquals(listOf(1, 2), covered { it.fontStyle != null })
    }

    @Test
    fun unknownStylesAreIgnored() {
        val text = TextFormatter().formatted("<nope>a<b>b</nope>c</b>")
        assertEquals("abc", text.text)
        assertEquals(setOf(1 to 2, 2 to 3), text.spanStyles.map { it.start to it.end }.toSet())
    }

    @Test
    fun warningsMentionTheFaultyText() {
        val warnings = ArrayList<String>()
        TextFormatter { onWarning { warnings.add(it) } }.formatted("a <nope>b")
        assertEquals(listOf("Unknown style id 'nope' in \"a <nope>b\""), warnings)
    }

    @Test
    fun tagsCanBeEscaped() {
        val text = TextFormatter().formatted("a \\<3> <b>b</b> \\<b>")
        assertEquals("a <3> b <b>", text.text)
        assertEquals(6 to 7, text.spanStyles.single().let { it.start to it.end })
    }

    @Test
    fun idsCanContainUnderscores() {
        val formatter = TextFormatter { style("my_style") { SpanStyle(color = Color.Red) } }
        val text = formatter.formatted("<my_style>x</my_style>")
        assertEquals("x", text.text)
        assertEquals(Color.Red, text.colorOf('x'))
    }

    @Test
    fun invalidUnicodeCodesAreReported() {
        val warnings = ArrayList<String>()
        val formatter = TextFormatter { onWarning { warnings.add(it) } }
        assertEquals("ab", formatter.formatted("a<#110000><#D800><#xyz>b").text)
        assertEquals(3, warnings.size)
    }
}
