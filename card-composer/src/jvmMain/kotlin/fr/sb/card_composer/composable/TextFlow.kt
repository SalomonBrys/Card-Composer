@file:Suppress("DuplicatedCode")

package fr.sb.card_composer.composable

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.LayoutScopeMarker
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
import fr.sb.card_composer.CardTheme
import kotlin.math.roundToInt

/**
 * Displays a text that flows around obstacles, such as an image that overlaps the text box of a card.
 *
 * ```
 * TextFlow(
 *     text = card.text,
 *     textAlign = TextAlign.Center,
 *     verticalAlignment = Alignment.CenterVertically,
 *     autoSize = TextFlowAutoSize(minFontSize = 5.sp, maxFontSize = 9.sp),
 * ) {
 *     Image(coins, Modifier.size(12.mm).obstacle(Alignment.BottomStart, shape = CircleShape, margin = 1.mm))
 * }
 * ```
 *
 * It takes all the available space, in which both the text and the obstacles are placed.
 * The text is aligned in the whole height, whatever the obstacles, and each line in the width that they leave to it.
 *
 * Raised and lowered characters do not change the height of their line, which keeps the lines regular.
 *
 * A text that does not fit is entirely drawn, below the bottom of the [TextFlow]: see [TextFlowLayoutResult.hasOverflow].
 *
 * @param verticalAlignment The position of the text in the height of the [TextFlow].
 * @param autoSize Chooses the size of the font, in which case [fontSize] is ignored.
 * @param onTextLayout Called each time the text is laid out.
 * @param obstacles The composables to avoid. They are placed with [TextFlowScope.obstacle], and drawn over the text.
 */
@Composable
public fun TextFlow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    fontStyle: FontStyle? = null,
    fontSynthesis: FontSynthesis? = null,
    fontFamily: FontFamily? = null,
    fontFeatureSettings: String? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    baselineShift: BaselineShift? = null,
    textGeometricTransform: TextGeometricTransform? = null,
    localeList: LocaleList? = null,
    background: Color = Color.Unspecified,
    textDecoration: TextDecoration? = null,
    shadow: Shadow? = null,
    drawStyle: DrawStyle? = null,
    textAlign: TextAlign = TextAlign.Unspecified,
    textDirection: TextDirection = TextDirection.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified,
    textIndent: TextIndent? = null,
    lineHeightStyle: LineHeightStyle? = null,
    lineBreak: LineBreak = LineBreak.Unspecified,
    hyphens: Hyphens = Hyphens.Unspecified,
    platformStyle: PlatformTextStyle? = null,
    textMotion: TextMotion? = null,
    style: TextStyle = CardTheme.textStyle,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
    onTextLayout: ((TextFlowLayoutResult) -> Unit)? = null,
    autoSize: TextFlowAutoSize? = null,
    obstacles: @Composable TextFlowScope.() -> Unit,
) {
    TextFlow(
        text = AnnotatedString(text),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        fontStyle = fontStyle,
        fontSynthesis = fontSynthesis,
        fontFamily = fontFamily,
        fontFeatureSettings = fontFeatureSettings,
        letterSpacing = letterSpacing,
        baselineShift = baselineShift,
        textGeometricTransform = textGeometricTransform,
        localeList = localeList,
        background = background,
        textDecoration = textDecoration,
        shadow = shadow,
        drawStyle = drawStyle,
        textAlign = textAlign,
        textDirection = textDirection,
        lineHeight = lineHeight,
        textIndent = textIndent,
        lineHeightStyle = lineHeightStyle,
        lineBreak = lineBreak,
        hyphens = hyphens,
        platformStyle = platformStyle,
        textMotion = textMotion,
        style = style,
        verticalAlignment = verticalAlignment,
        onTextLayout = onTextLayout,
        autoSize = autoSize,
        obstacles = obstacles,
    )
}

/**
 * Displays a text with several styles that flows around obstacles.
 *
 * See the other [TextFlow] for details.
 *
 * @param inlineContent The composables to insert in the text, where `appendInlineContent` was called with their key.
 */
@Composable
public fun TextFlow(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    fontStyle: FontStyle? = null,
    fontSynthesis: FontSynthesis? = null,
    fontFamily: FontFamily? = null,
    fontFeatureSettings: String? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    baselineShift: BaselineShift? = null,
    textGeometricTransform: TextGeometricTransform? = null,
    localeList: LocaleList? = null,
    background: Color = Color.Unspecified,
    textDecoration: TextDecoration? = null,
    shadow: Shadow? = null,
    drawStyle: DrawStyle? = null,
    textAlign: TextAlign = TextAlign.Unspecified,
    textDirection: TextDirection = TextDirection.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified,
    textIndent: TextIndent? = null,
    lineHeightStyle: LineHeightStyle? = null,
    lineBreak: LineBreak = LineBreak.Unspecified,
    hyphens: Hyphens = Hyphens.Unspecified,
    platformStyle: PlatformTextStyle? = null,
    textMotion: TextMotion? = null,
    style: TextStyle = CardTheme.textStyle,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
    onTextLayout: ((TextFlowLayoutResult) -> Unit)? = null,
    autoSize: TextFlowAutoSize? = null,
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    obstacles: @Composable TextFlowScope.() -> Unit,
) {
    val mergedStyle = style.merge(
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        fontStyle = fontStyle,
        fontSynthesis = fontSynthesis,
        fontFamily = fontFamily,
        fontFeatureSettings = fontFeatureSettings,
        letterSpacing = letterSpacing,
        baselineShift = baselineShift,
        textGeometricTransform = textGeometricTransform,
        localeList = localeList,
        background = background,
        textDecoration = textDecoration,
        shadow = shadow,
        drawStyle = drawStyle,
        textAlign = textAlign,
        textDirection = textDirection,
        lineHeight = lineHeight,
        textIndent = textIndent,
        lineHeightStyle = lineHeightStyle,
        lineBreak = lineBreak,
        hyphens = hyphens,
        platformStyle = platformStyle,
        textMotion = textMotion,
    )
    // Measures are kept by the engine, for as long as they are useful.
    val measurer = rememberTextMeasurer(cacheSize = 0)
    var result by remember { mutableStateOf<TextFlowLayoutResult?>(null) }

    val inlines = text.getStringAnnotations(INLINE_CONTENT_TAG, 0, text.length)
        .mapNotNull { range -> inlineContent[range.item]?.let { AnnotatedString.Range(it, range.start, range.end) } }

    Layout(
        contents = listOf(
            { TextFlowScopeInstance.obstacles() },
            {
                inlines.forEach {
                    // The box guarantees that there is exactly one element per inline content.
                    Box { it.item.children(text.text.substring(it.start, it.end)) }
                }
            },
        ),
        modifier = modifier
            .semantics { this.text = text }
            .drawBehind {
                result?.fragments?.forEach { drawText(it.layout, topLeft = it.origin) }
            },
    ) { (obstacleMeasurables, inlineMeasurables), constraints ->
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = obstacleMeasurables.map { it.measure(childConstraints) }
        val placeholders = inlines.map { AnnotatedString.Range(it.item.placeholder, it.start, it.end) }

        val width =
            if (constraints.hasBoundedWidth) constraints.maxWidth
            else maxOf(
                constraints.minWidth,
                placeables.maxOfOrNull { it.width } ?: 0,
                measurer.measure(
                    text = text,
                    style = if (autoSize != null) mergedStyle.copy(fontSize = autoSize.maxFontSize) else mergedStyle,
                    placeholders = placeholders,
                    layoutDirection = layoutDirection,
                    density = this,
                ).size.width,
            )
        val obstaclesHeight =
            if (constraints.hasBoundedHeight) constraints.maxHeight
            else maxOf(constraints.minHeight, placeables.maxOfOrNull { it.height } ?: 0)

        val data = obstacleMeasurables.map { it.parentData as? ObstacleData ?: ObstacleData() }
        val positions = placeables.zip(data) { placeable, obstacle ->
            val x = obstacle.offset.x.roundToPx().let { if (layoutDirection == LayoutDirection.Ltr) it else -it }
            obstacle.alignment.align(IntSize(placeable.width, placeable.height), IntSize(width, obstaclesHeight), layoutDirection) +
                IntOffset(x, obstacle.offset.y.roundToPx())
        }

        val layout = TextFlowEngine(
            measurer = measurer,
            density = this,
            direction = layoutDirection,
            text = text,
            placeholders = placeholders,
            obstacles = placeables.indices.map {
                TextFlowObstacle(
                    outline = data[it].shape.createOutline(IntSize(placeables[it].width, placeables[it].height).toSize(), layoutDirection, this),
                    position = positions[it].toOffset(),
                    margin = data[it].margin.toPx(),
                    side = data[it].side,
                )
            },
            width = width.toFloat(),
            height = if (constraints.hasBoundedHeight) constraints.maxHeight.toFloat() else Float.POSITIVE_INFINITY,
            verticalAlignment = verticalAlignment,
        ).layout(mergedStyle, autoSize)
        result = layout
        onTextLayout?.invoke(layout)

        val inlinePlaceables = inlineMeasurables.mapIndexed { i, measurable ->
            layout.inlineContents[i]?.let { bounds ->
                measurable.measure(Constraints(maxWidth = bounds.width.ceilToInt(), maxHeight = bounds.height.ceilToInt())) to bounds.topLeft
            }
        }

        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else maxOf(obstaclesHeight, layout.bottom.ceilToInt())
        layout(width, height) {
            placeables.forEachIndexed { i, placeable -> placeable.place(positions[i]) }
            inlinePlaceables.filterNotNull().forEach { (placeable, position) ->
                placeable.place(position.x.roundToInt(), position.y.roundToInt())
            }
        }
    }
}

/** The scope of the obstacles of a [TextFlow]. */
@LayoutScopeMarker
@Immutable
public sealed interface TextFlowScope {
    /**
     * Places an obstacle, and describes how the text avoids it.
     *
     * An obstacle without this modifier is a rectangle in the top start corner.
     *
     * @param alignment The position of the obstacle in the [TextFlow].
     * @param offset Moves the obstacle from its [alignment]. It can partly leave the [TextFlow].
     * Do not use `Modifier.offset` instead: it would move what is displayed, but the text would not know about it.
     * @param shape The area to avoid. It does not clip the obstacle. See [SilhouetteShape] for transparent images.
     * @param margin The minimum distance between the text and the [shape].
     * @param side Where the text can be. An obstacle that is close to an edge often needs to choose one,
     * for no small word to be written between them.
     */
    @Stable
    public fun Modifier.obstacle(
        alignment: Alignment = Alignment.TopStart,
        offset: DpOffset = DpOffset.Zero,
        shape: Shape = RectangleShape,
        margin: Dp = 0.dp,
        side: TextFlowSide = TextFlowSide.Both,
    ): Modifier
}

private object TextFlowScopeInstance : TextFlowScope {
    override fun Modifier.obstacle(alignment: Alignment, offset: DpOffset, shape: Shape, margin: Dp, side: TextFlowSide) =
        this then ObstacleData(alignment, offset, shape, margin, side)
}

private data class ObstacleData(
    val alignment: Alignment = Alignment.TopStart,
    val offset: DpOffset = DpOffset.Zero,
    val shape: Shape = RectangleShape,
    val margin: Dp = 0.dp,
    val side: TextFlowSide = TextFlowSide.Both,
) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = this@ObstacleData
}

/** The annotation that is created by `appendInlineContent`, whose name is not public. */
private const val INLINE_CONTENT_TAG = "androidx.compose.foundation.text.inlineContent"
