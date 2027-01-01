package fr.sb.card_composer.composable

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.use
import kotlin.math.abs
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val WIDTH = 400
private const val HEIGHT = 300

private val words = "Once in the entire game, before hand limits are checked, place any number of cards under the bank. " +
    "Each of them is worth one point at the end of the game, unless it is discarded before."
private val style = TextStyle(fontSize = 20.sp, lineHeight = 1.2.em, textAlign = TextAlign.Center)

class TextFlowTest {
    private val density = Density(1f)

    private lateinit var measurer: TextMeasurer

    /** Compose can only measure texts and create paths once a scene has been created. */
    @BeforeTest
    fun createMeasurer() = render { measurer = rememberTextMeasurer(cacheSize = 0) }

    private fun obstacle(rect: Rect, margin: Float = 0f, side: TextFlowSide = TextFlowSide.Both) =
        TextFlowObstacle(Outline.Rectangle(Rect(Offset.Zero, rect.size)), rect.topLeft, margin, side)

    private fun flow(
        text: AnnotatedString,
        vararg obstacles: TextFlowObstacle,
        style: TextStyle = fr.sb.card_composer.composable.style,
        height: Float = HEIGHT.toFloat(),
        alignment: Alignment.Vertical = Alignment.Top,
        autoSize: TextFlowAutoSize? = null,
        direction: LayoutDirection = LayoutDirection.Ltr,
    ) = TextFlowEngine(measurer, density, direction, text, emptyList(), obstacles.toList(), WIDTH.toFloat(), height, alignment)
        .layout(style, autoSize)

    private fun flow(
        text: String,
        vararg obstacles: TextFlowObstacle,
        style: TextStyle = fr.sb.card_composer.composable.style,
        height: Float = HEIGHT.toFloat(),
        alignment: Alignment.Vertical = Alignment.Top,
        autoSize: TextFlowAutoSize? = null,
    ) = flow(AnnotatedString(text), *obstacles, style = style, height = height, alignment = alignment, autoSize = autoSize)

    private fun TextFlowLayoutResult.pieces(text: String) = fragments.map { text.substring(it.start, it.end).trim(' ') }

    private fun assertAvoids(result: TextFlowLayoutResult, rect: Rect) = result.fragments.forEach {
        assertFalse(it.textBounds.deflate(0.01f).overlaps(rect), "${it.textBounds} is over $rect")
    }

    @Test
    fun withoutObstacleTheTextIsTheOneOfCompose() {
        val texts = listOf(words, "One line", "First\nSecond, which is long enough to need more than one line\n\nLast", "Costs 10\u00A0VP\u00A0; ".repeat(12))
        val styles = listOf(style, style.copy(textAlign = TextAlign.Start, textIndent = TextIndent(firstLine = 30.sp)), TextStyle(fontSize = 17.sp))
        for (text in texts) for (style in styles) {
            val expected = measurer.measure(text, style, constraints = Constraints.fixedWidth(WIDTH))
            val result = flow(text, style = style)
            assertEquals((0 until expected.lineCount).map { expected.getLineStart(it) }, result.fragments.map { it.start }, text)
            result.fragments.forEachIndexed { i, fragment ->
                assertEquals(expected.getLineBaseline(i), fragment.baseline, 1f, "baseline of line $i of $text")
                assertEquals(expected.getLineLeft(i), fragment.textBounds.left, 1f, "left of line $i of $text")
            }
            assertEquals(expected.size.height.toFloat(), result.bottom, 1.5f, text)
        }
    }

    @Test
    fun textAvoidsObstaclesAndIsComplete() {
        val corner = Rect(0f, 60f, 150f, 300f)
        val middle = Rect(180f, 40f, 240f, 90f)
        for (rects in listOf(listOf(corner), listOf(middle), listOf(corner, middle))) {
            val result = flow(words, *rects.map { obstacle(it) }.toTypedArray(), height = 1000f)
            rects.forEach { assertAvoids(result, it) }
            assertEquals(words, result.pieces(words).joinToString(" "))
        }
    }

    @Test
    fun aLineContinuesOnTheOtherSideOfAnObstacle() {
        val result = flow(words, obstacle(Rect(180f, 0f, 220f, 20f)))
        assertEquals(result.fragments[0].baseline, result.fragments[1].baseline)
        assertTrue(result.fragments[0].bounds.right <= 180f && result.fragments[1].bounds.left >= 220f)
    }

    @Test
    fun wordsAreNotCutToFitBesideAnObstacle() {
        val text = "Extraordinarily incomprehensible"
        val result = flow(text, obstacle(Rect(60f, 0f, 340f, 50f)), height = 1000f)
        assertEquals(listOf("Extraordinarily", "incomprehensible"), result.pieces(text).flatMap { it.split(' ') })
        assertTrue(result.top >= 50f)
    }

    @Test
    fun nonBreakingSpacesAreKept() {
        val text = "Receive 10\u00A0VP\u00A0; ".repeat(10).trim(' ')
        val result = flow(text, obstacle(Rect(0f, 0f, 170f, 500f)), height = 1000f)
        assertTrue(result.fragments.size > 4)
        result.pieces(text).forEach { assertTrue(it.startsWith("Receive") || it.startsWith("10\u00A0VP\u00A0;"), it) }
    }

    @Test
    fun obstaclesCanOccupyTheWholeWidth() {
        assertTrue(flow(words, obstacle(Rect(-10f, -10f, 500f, 100f)), height = 1000f).top >= 100f)
        assertTrue(flow(words, obstacle(Rect(100f, 0f, 150f, 80f), side = TextFlowSide.None), height = 1000f).top >= 80f)
        // A word that is too wide for the area is cut, but not lost.
        assertTrue(flow("i".repeat(300), obstacle(Rect(0f, 0f, 100f, 50f)), height = 1000f).hasOverflow)
    }

    @Test
    fun textIsCenteredInTheWholeHeight() {
        for (length in 20..words.length step 7) for (top in 100..280 step 20) {
            val text = words.take(length).trim(' ')
            val rect = Rect(0f, top.toFloat(), 120f, 320f)
            val result = flow(text, obstacle(rect), alignment = Alignment.CenterVertically)
            assertAvoids(result, rect)
            if (result.hasOverflow) continue
            // When a line cannot be both centered and beside the obstacle, less than a line is missing.
            val difference = abs(result.top - (HEIGHT - result.bottom))
            assertTrue(difference <= 25f, "Off by $difference for $length characters at $top")
        }
        val free = flow(words, alignment = Alignment.CenterVertically)
        assertEquals(free.top, HEIGHT - free.bottom, 1.5f)
        assertEquals(HEIGHT.toFloat(), flow(words, alignment = Alignment.Bottom).bottom, 1f)
    }

    @Test
    fun autoSizeFindsTheLargestSizeThatFits() {
        val coins = obstacle(Rect(0f, 100f, 150f, 300f))
        val autoSize = TextFlowAutoSize(minFontSize = 8.sp, maxFontSize = 60.sp, stepSize = 0.5.sp)
        val result = flow(words, coins, autoSize = autoSize)
        assertFalse(result.hasOverflow)
        assertTrue(flow(words, coins, style = style.copy(fontSize = (result.fontSize.value + 0.5f).sp)).hasOverflow)

        assertEquals(60.sp, flow("Hi", autoSize = autoSize).fontSize)
        val tooLong = flow(words.repeat(50), autoSize = autoSize)
        assertEquals(8.sp, tooLong.fontSize)
        assertTrue(tooLong.hasOverflow)
    }

    @Test
    fun relativeFontSizesAreTheSameEverywhere() {
        val formatter = TextFormatter { style("l") { SpanStyle(fontSize = 0.8.em) } }
        val start = TextStyle(fontSize = 20.sp)
        fun lastWidth(text: String) = flow(formatter.formatted(text), style = start).fragments.last().layout.let { it.getBoundingBox(it.layoutInput.text.length - 1).width }

        val normal = lastWidth("H")
        assertEquals(normal * 0.8f, lastWidth("<l>H</l>"), 0.1f)
        assertEquals(normal * 0.8f, lastWidth("a <l>H</l>"), 0.1f)
        assertEquals(normal * 0.8f, lastWidth("<b>a</b> <i>b</i> <l>c H</l>"), 0.1f)
        assertEquals(normal * 0.8f, lastWidth("${"word ".repeat(30)}<l>${"word ".repeat(30)}H</l>"), 0.1f)
        assertEquals(normal * 0.64f, lastWidth("a <l>b <l>H</l></l>"), 0.1f)
        assertEquals(normal, lastWidth("a <l>b</l> H"), 0.1f)
    }

    @Test
    fun raisedCharactersDoNotMoveTheLines() {
        val formatter = TextFormatter { style("up") { SpanStyle(fontSize = 0.8.em, baselineShift = BaselineShift(0.4f)) } }
        for (style in listOf(style, TextStyle(fontSize = 20.sp))) {
            fun result(text: String) = flow(formatter.formatted(text), style = style, alignment = Alignment.CenterVertically)
            val expected = result("a\nb\nc")
            for (text in listOf("a<up>+</up>\nb\nc", "a\nb<up>+</up>\nc", "a\nb\nc<up>+</up>", "<up>+</up>a\nb<up>+</up>\nc<up>+</up>")) {
                val result = result(text)
                assertEquals(expected.fragments.map { it.baseline }, result.fragments.map { it.baseline }, text)
                // The baseline of what is drawn is the one that is announced.
                result.fragments.forEach { assertEquals(it.baseline, it.origin.y + it.layout.firstBaseline, 0.01f, text) }
            }
        }
    }

    @Test
    fun emptyTextHasNoFragment() {
        val result = flow("", alignment = Alignment.CenterVertically)
        assertEquals(emptyList(), result.fragments)
        assertFalse(result.hasOverflow)
    }

    @Test
    fun obstaclesLeaveSlots() {
        fun slots(top: Float, vararg obstacles: TextFlowObstacle, direction: LayoutDirection = LayoutDirection.Ltr) =
            obstacles.toList().freeSlots(100f, top, top + 10f, direction).map { it.left to it.right }

        val rect = Rect(40f, 20f, 60f, 40f)
        assertEquals(listOf(0f to 100f), slots(10f, obstacle(rect)))
        assertEquals(listOf(0f to 40f, 60f to 100f), slots(11f, obstacle(rect)))
        assertEquals(listOf(0f to 40f, 60f to 100f), slots(25f, obstacle(rect)))
        assertEquals(listOf(0f to 100f), slots(40f, obstacle(rect)))
        assertEquals(listOf(0f to 35f, 65f to 100f), slots(44f, obstacle(rect, margin = 5f)))
        assertEquals(listOf(0f to 40f), slots(25f, obstacle(rect, side = TextFlowSide.Start)))
        assertEquals(listOf(60f to 100f), slots(25f, obstacle(rect, side = TextFlowSide.End)))
        assertEquals(listOf(60f to 100f), slots(25f, obstacle(rect, side = TextFlowSide.Start), direction = LayoutDirection.Rtl))
        assertEquals(emptyList(), slots(25f, obstacle(rect, side = TextFlowSide.None)))
        assertEquals(listOf(0f to 10f, 60f to 100f), slots(25f, obstacle(rect), obstacle(Rect(10f, 0f, 50f, 100f))))

        // Near the top of a circle, text is allowed to be closer than beside its center.
        val circle = TextFlowObstacle(CircleShape.createOutline(Size(100f, 100f), LayoutDirection.Ltr, density), Offset.Zero, 0f, TextFlowSide.End)
        assertEquals(90f, slots(10f, circle).single().first, 0.2f)
        assertEquals(emptyList(), slots(45f, circle))
        assertEquals(80f, listOf(circle).freeSlots(100f, 0f, 10f, LayoutDirection.Ltr).single().left, 0.2f)
    }

    @Test
    fun silhouetteFollowsTheOpaquePixels() {
        val image = ImageBitmap(100, 50)
        // The canvas keeps the bitmap transparent where nothing is drawn.
        Canvas(image).drawRect(Rect(20f, 10f, 70f, 40f), Paint())
        val outline = SilhouetteShape(image).createOutline(Size(200f, 100f), LayoutDirection.Ltr, density)
        assertEquals(Rect(40f, 20f, 140f, 80f), outline.bounds)
        SilhouetteShape(ImageBitmap(10, 10)).createOutline(Size(10f, 10f), LayoutDirection.Ltr, density).let {
            assertEquals(null, TextFlowObstacle(it, Offset.Zero, 5f, TextFlowSide.Both).excluded(0f, 10f, LayoutDirection.Ltr))
        }
    }

    private fun render(content: @Composable () -> Unit) =
        ImageComposeScene(WIDTH, HEIGHT, density) { content() }.use { it.render().close() }

    @Test
    fun obstaclesArePlacedWhereTheTextAvoidsThem() {
        var result: TextFlowLayoutResult? = null
        var position = Offset.Unspecified
        render {
            TextFlow(words, style = style, verticalAlignment = Alignment.Bottom, onTextLayout = { result = it }) {
                Box(
                    Modifier.onPlaced { position = it.positionInParent() }.size(120.dp, 200.dp)
                        .obstacle(Alignment.BottomStart, offset = DpOffset((-20).dp, 30.dp), side = TextFlowSide.End)
                )
            }
        }
        assertEquals(Offset(-20f, 130f), position)
        assertAvoids(assertNotNull(result), Rect(position, Size(120f, 200f)))
        assertTrue(result.fragments.any { it.bounds.left == 100f })
    }

    @Test
    fun inlineContentFollowsTheText() {
        val text = buildAnnotatedString {
            repeat(12) {
                append("Pay one ")
                appendInlineContent("coin", "coin")
                append(" now. ")
            }
        }
        val positions = mutableMapOf<Int, Offset>()
        var result: TextFlowLayoutResult? = null
        var index = 0
        render {
            TextFlow(
                text = text,
                style = style,
                onTextLayout = { result = it },
                inlineContent = mapOf(
                    "coin" to InlineTextContent(Placeholder(1.em, 1.em, PlaceholderVerticalAlign.TextCenter)) {
                        val i = remember { index++ }
                        Box(Modifier.fillMaxSize().onPlaced { positions[i] = it.parentLayoutCoordinates!!.positionInParent() })
                    },
                ),
            ) {
                Box(Modifier.size(150.dp, 60.dp).obstacle())
            }
        }
        assertEquals(12, positions.size)
        positions.values.forEach { position ->
            val icon = Rect(position, Size(20f, 20f))
            assertFalse(icon.overlaps(Rect(0f, 0f, 150f, 60f)), "$icon is over the obstacle")
            assertTrue(result!!.fragments.any { it.textBounds.inflate(1f).run { contains(icon.topLeft) && contains(icon.bottomRight) } }, "$icon is out of the text")
        }
        assertEquals(12, positions.values.toSet().size)
    }

    @Test
    fun heightFollowsTheTextWhenItIsNotLimited() {
        var height = 0
        render {
            Column(Modifier.size(WIDTH.dp, HEIGHT.dp)) {
                Layout({
                    TextFlow("One line", style = style, verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(50.dp, 90.dp).obstacle()) }
                }) { measurables, constraints ->
                    val placeable = measurables.single().measure(Constraints(maxWidth = constraints.maxWidth))
                    height = placeable.height
                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                }
            }
        }
        assertEquals(90, height)
    }
}
