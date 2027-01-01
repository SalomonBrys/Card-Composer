package fr.sb.card_composer.composable

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isUnspecified
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A piece of text that a [TextFlow] has written on one side of its obstacles.
 *
 * @property start The index of the first character, in the whole text.
 * @property end The index after the last character, in the whole text.
 * @property bounds The area given to this piece. The text is aligned inside it, and may be narrower.
 * @property baseline The height of the baseline.
 */
@Immutable
public class TextFlowFragment internal constructor(
    public val start: Int,
    public val end: Int,
    public val bounds: Rect,
    public val baseline: Float,
    internal val layout: TextLayoutResult,
    /** Where to draw the [layout], which is not always at the top of the [bounds]. */
    internal val origin: Offset,
) {
    /** The area that is really occupied by the text. */
    public val textBounds: Rect
        get() = Rect(bounds.left + layout.getLineLeft(0), bounds.top, bounds.left + layout.getLineRight(0), bounds.bottom)
}

/**
 * How a [TextFlow] has written its text. All values are in pixels, relatively to the [TextFlow].
 *
 * @property fragments The pieces of the text. A line that is cut by an obstacle has several of them.
 * @property fontSize The size of the font, which was chosen by the [TextFlow] if it sizes its text automatically.
 * @property hasOverflow Whether the text needs more space than there is. It is nonetheless entirely drawn.
 */
@Immutable
public class TextFlowLayoutResult internal constructor(
    public val fragments: List<TextFlowFragment>,
    public val fontSize: TextUnit,
    public val hasOverflow: Boolean,
    internal val inlineContents: List<Rect?>,
) {
    /** The top of the first line. */
    public val top: Float get() = fragments.firstOrNull()?.bounds?.top ?: 0f

    /** The bottom of the last line. */
    public val bottom: Float get() = fragments.maxOfOrNull { it.bounds.bottom } ?: 0f
}

/**
 * Writes a text around obstacles.
 *
 * Where a line can be cut depends on the font, the language and the styles, so this is left to Compose: the text that
 * remains to be written is measured in the width of the next free slot, and only the first line of the result is kept.
 *
 * @param width The width of the area. It must be finite.
 * @param height The height of the area, or [Float.POSITIVE_INFINITY], in which case the text is always at the top.
 */
internal class TextFlowEngine(
    private val measurer: TextMeasurer,
    private val density: Density,
    private val direction: LayoutDirection,
    private val text: AnnotatedString,
    private val placeholders: List<AnnotatedString.Range<Placeholder>>,
    private val obstacles: List<TextFlowObstacle>,
    private val width: Float,
    private val height: Float,
    private val verticalAlignment: Alignment.Vertical,
) {
    fun layout(style: TextStyle, autoSize: TextFlowAutoSize?): TextFlowLayoutResult {
        if (autoSize == null) return Writer(style).writeAligned()
        val sizes = autoSize.sizes()
        // Finds the largest size that fits, or the smallest one if there is none.
        var fitting = 0
        var tooLarge = sizes.count
        while (tooLarge - fitting > 1) {
            val middle = (fitting + tooLarge) / 2
            if (Writer(style.copy(fontSize = sizes[middle])).write(0f).hasOverflow) tooLarge = middle else fitting = middle
        }
        return Writer(style.copy(fontSize = sizes[fitting])).writeAligned()
    }

    /** Writes the text in a given style. Measures are kept, as finding the right position needs several attempts. */
    private inner class Writer(private val style: TextStyle) {
        private val text = this@TextFlowEngine.text.withAbsoluteFontSizes(style.fontSize)
        private val remainders = HashMap<Int, Remainder>()

        /**
         * Writes the text so that it is vertically aligned in the area.
         *
         * Moving the text changes which lines meet an obstacle, and therefore the height of the text, on which its
         * position depends. The position is found by dichotomy, as the text only gets lower when it starts lower.
         */
        fun writeAligned(): TextFlowLayoutResult {
            val highest = write(0f)
            if (highest.hasOverflow || height.isInfinite()) return highest

            fun misalignment(result: TextFlowLayoutResult): Float {
                val textHeight = (result.bottom - result.top).roundToInt()
                return result.top - verticalAlignment.align(textHeight, height.roundToInt())
            }

            var best = highest
            var above = 0
            var below = height.roundToInt()
            // Most of the time no obstacle changes the height of the text, and this first attempt is right.
            var start = (-misalignment(highest)).roundToInt()
            while (abs(misalignment(best)) > 0.5f && below - above > 1) {
                start = start.coerceIn(above + 1, below - 1)
                val result = write(start.toFloat())
                if (!result.hasOverflow && abs(misalignment(result)) < abs(misalignment(best))) best = result
                if (result.hasOverflow || misalignment(result) > 0) below = start else above = start
                start = (above + below) / 2
            }
            return best
        }

        /** Writes the text from a given height. */
        fun write(top: Float): TextFlowLayoutResult {
            val fragments = mutableListOf<TextFlowFragment>()
            val inlineContents = arrayOfNulls<Rect>(placeholders.size)
            var tooWide = false
            var y = top
            var position = 0
            while (position < text.length) {
                // The remaining text is first measured as if there was no obstacle, to know the height of the line.
                val line = remainder(position).measure(width.toInt())
                val slots = obstacles.freeSlots(width, y, y + line.height, direction)
                val isWhole = slots.singleOrNull()?.width == width
                val lineStart = position
                for (slot in if (direction == LayoutDirection.Ltr) slots else slots.asReversed()) {
                    val remainder = remainder(position)
                    if (remainder.firstWordWidth > slot.width) {
                        // No line can be wider than this one: the word has to be cut.
                        if (isWhole) tooWide = true else continue
                    }
                    val piece = if (isWhole) line else remainder.measure(slot.width.toInt())
                    val origin = Offset(slot.left, y + line.baseline - piece.layout.firstBaseline)
                    fragments += TextFlowFragment(
                        start = position,
                        end = position + piece.length,
                        bounds = Rect(Offset(slot.left, y + line.baseline - piece.baseline), Size(slot.width, piece.height)),
                        baseline = y + line.baseline,
                        layout = piece.layout,
                        origin = origin,
                    )
                    piece.inlineContents.forEach { (index, bounds) -> inlineContents[index] = bounds.translate(origin) }
                    position += piece.advance
                    if (piece.endsParagraph || position >= text.length) break
                }
                // If there is no room for a word here, there may be some a little lower.
                y += if (position > lineStart) line.height else 1f
            }
            val bottom = fragments.maxOfOrNull { it.bounds.bottom } ?: 0f
            return TextFlowLayoutResult(
                fragments = fragments,
                fontSize = style.fontSize,
                hasOverflow = tooWide || bottom > height + 0.5f,
                inlineContents = inlineContents.asList(),
            )
        }

        private fun remainder(start: Int) = remainders.getOrPut(start) { Remainder(start) }

        /** What remains to be written once everything before [start] has been. */
        private inner class Remainder(private val start: Int) {
            // For Compose, a line feed does not start a new paragraph: only a paragraph style does.
            private val isParagraphStart = start == 0 || text.paragraphStyles.any { it.start == start }
            private val remaining = text.subSequence(start, text.length).let { if (isParagraphStart) it else it.continued() }
            private val unshifted = remaining.withoutBaselineShifts()
            private val firstPlaceholder = placeholders.count { it.start < start }
            private val remainingPlaceholders = placeholders.drop(firstPlaceholder)
                .map { AnnotatedString.Range(it.item, it.start - start, it.end - start) }
            private val lines = HashMap<Int, Line>()

            /** The width without which the first word would be cut. */
            val firstWordWidth: Int by lazy {
                val end = remaining.text.indexOfFirst { it.isBreakingSpace() }.let { if (it < 0) remaining.length else it }
                if (end == 0) 0
                else measurer.measure(
                    text = remaining.subSequence(0, end),
                    style = lineStyle(isLast = false),
                    placeholders = remainingPlaceholders.filter { it.end <= end },
                    layoutDirection = direction,
                    density = density,
                ).multiParagraph.minIntrinsicWidth.ceilToInt()
            }

            /** Measures the first line of the remaining text. */
            fun measure(width: Int): Line = lines.getOrPut(width) {
                val line = line(width, isLast = false)
                if (start + line.advance < text.length) line else line(width, isLast = true)
            }

            private fun line(width: Int, isLast: Boolean): Line {
                val layout = layout(remaining, width, isLast)
                return Line(layout, metrics = if (unshifted == null) layout else layout(unshifted, width, isLast))
            }

            private fun layout(text: AnnotatedString, width: Int, isLast: Boolean) = measurer.measure(
                text = text,
                style = lineStyle(isLast),
                // Text would otherwise be clipped to its line, which cuts the accents of a small line height.
                overflow = TextOverflow.Visible,
                maxLines = 1,
                placeholders = remainingPlaceholders,
                // The width is imposed for the text to be aligned in it.
                constraints = Constraints.fixedWidth(width.coerceAtLeast(0)),
                layoutDirection = direction,
                density = density,
            )

            /**
             * Compose removes the space above the first line of a text and below its last one.
             * Each of our lines is a text for Compose, but only those of the whole text must be trimmed.
             */
            private fun lineStyle(isLast: Boolean): TextStyle {
                val lineHeightStyle = style.lineHeightStyle ?: LineHeightStyle.Default
                val top = start == 0 && lineHeightStyle.trim.let { it == LineHeightStyle.Trim.Both || it == LineHeightStyle.Trim.FirstLineTop }
                val bottom = isLast && lineHeightStyle.trim.let { it == LineHeightStyle.Trim.Both || it == LineHeightStyle.Trim.LastLineBottom }
                val trim = when {
                    top && bottom -> LineHeightStyle.Trim.Both
                    top -> LineHeightStyle.Trim.FirstLineTop
                    bottom -> LineHeightStyle.Trim.LastLineBottom
                    else -> LineHeightStyle.Trim.None
                }
                return style.copy(
                    lineHeightStyle = LineHeightStyle(lineHeightStyle.alignment, trim, lineHeightStyle.mode),
                    textIndent = if (isParagraphStart) style.textIndent else style.textIndent?.continued(),
                )
            }

            /**
             * The first line of a layout of the remaining text.
             *
             * @param metrics The same line without raised or lowered characters, as these would make it higher.
             */
            inner class Line(val layout: TextLayoutResult, metrics: TextLayoutResult) {
                val height = metrics.multiParagraph.height
                val baseline = metrics.firstBaseline

                /** The number of characters in this line. */
                val length = layout.getLineEnd(0).let { if (it > 0 && remaining[it - 1] == '\n') it - 1 else it }

                val endsParagraph = length < remaining.length && remaining[length] == '\n'

                /** The number of characters before the next line, which does not start with the spaces that separate them. */
                val advance: Int = when {
                    endsParagraph -> length + 1
                    else -> length + remaining.text.drop(length).takeWhile { it == ' ' }.length
                }.coerceAtLeast(1)

                /** The inline contents of this line, by their index in the whole text. */
                val inlineContents: List<Pair<Int, Rect>> = remainingPlaceholders.withIndex()
                    .filter { it.value.end <= length }
                    .mapNotNull { (i, _) -> layout.placeholderRects.getOrNull(i)?.let { firstPlaceholder + i to it } }
            }
        }
    }
}

/** Whether a line can be cut at this space. */
private fun Char.isBreakingSpace() = isWhitespace() && this != '\u00A0' && this != '\u2007' && this != '\u202F'

/** The size that Compose gives to a text whose style has none. */
private val defaultFontSize = 14.sp

/**
 * Replaces the font sizes that are relative to the text around them.
 *
 * Compose applies them twice, unless they start with the text: 0.8 em becomes 0.64 em in the middle of a line.
 */
private fun AnnotatedString.withAbsoluteFontSizes(fontSize: TextUnit): AnnotatedString {
    if (spanStyles.none { it.item.fontSize.isEm }) return this
    // Annotations are in the order in which they were started, so the styles around another one come before it.
    val sizes = mutableListOf<AnnotatedString.Range<TextUnit>>()
    return mapAnnotations { range ->
        val style = range.item as? SpanStyle
        if (style == null || style.fontSize.isUnspecified) return@mapAnnotations range
        val around = sizes.lastOrNull { it.start <= range.start && it.end >= range.end }?.item
            ?: fontSize.takeIf { it.isSp } ?: defaultFontSize
        val size = if (style.fontSize.isEm) around * style.fontSize.value else style.fontSize
        sizes += AnnotatedString.Range(size, range.start, range.end)
        AnnotatedString.Range(style.copy(fontSize = size), range.start, range.end, range.tag)
    }
}

/** The same text with all its characters on the baseline, or null if they already are. */
private fun AnnotatedString.withoutBaselineShifts(): AnnotatedString? {
    if (spanStyles.none { it.item.baselineShift != null }) return null
    return mapAnnotations { range ->
        val style = range.item
        if (style is SpanStyle) AnnotatedString.Range(style.copy(baselineShift = null), range.start, range.end, range.tag) else range
    }
}

/** The indentation of a text whose first line is not the first one of its paragraph. */
private fun TextIndent.continued() = TextIndent(firstLine = restLine, restLine = restLine)

private fun AnnotatedString.continued(): AnnotatedString = mapAnnotations { range ->
    val style = range.item
    if (range.start == 0 && style is ParagraphStyle) AnnotatedString.Range(style.copy(textIndent = style.textIndent?.continued()), range.start, range.end, range.tag)
    else range
}
