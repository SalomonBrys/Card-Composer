package fr.sb.card_composer.composable

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathIterator
import androidx.compose.ui.graphics.PathSegment
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** The sides of an obstacle on which the text of a [TextFlow] can be. */
public enum class TextFlowSide {
    /** Lines are cut in two by the obstacle, and continue on the other side. */
    Both,

    /** The text stays before the obstacle: on its left for a text that is read from left to right. */
    Start,

    /** The text stays after the obstacle: on its right for a text that is read from left to right. */
    End,

    /** The text stays above and below the obstacle. */
    None,
}

/** An horizontal range in which text can be written. */
@Immutable
internal data class Slot(val left: Float, val right: Float) {
    val width: Float get() = right - left
}

/**
 * An area that text must avoid, in the pixels of the [TextFlow].
 *
 * Its outline is reduced to straight edges, from which the range it occupies at any height is easily found.
 */
internal class TextFlowObstacle(
    outline: Outline,
    position: Offset,
    private val margin: Float,
    private val side: TextFlowSide,
) {
    private class Edge(val start: Offset, val end: Offset) {
        val top get() = min(start.y, end.y)
        val bottom get() = max(start.y, end.y)

        fun xAt(y: Float) = start.x + (end.x - start.x) * (y - start.y) / (end.y - start.y)
    }

    private val edges: List<Edge> = Path().apply { addOutline(outline) }.edges(position)

    /**
     * Finds what the obstacle and its margin occupy between two heights, or null if they are entirely elsewhere.
     *
     * An obstacle is considered to be full: text is never written in its holes, nor between its parts.
     */
    fun excluded(top: Float, bottom: Float, direction: LayoutDirection): Slot? {
        var left = Float.POSITIVE_INFINITY
        var right = Float.NEGATIVE_INFINITY
        edges.forEach { edge ->
            val from = max(edge.top, top - margin)
            val to = min(edge.bottom, bottom + margin)
            // Text can touch an obstacle that has no margin.
            if (from > to || edge.top >= bottom + margin || edge.bottom <= top - margin) return@forEach
            val x1 = if (edge.top == edge.bottom) edge.start.x else edge.xAt(from)
            val x2 = if (edge.top == edge.bottom) edge.end.x else edge.xAt(to)
            left = minOf(left, x1, x2)
            right = maxOf(right, x1, x2)
        }
        if (left > right) return null

        val textOnLeft = side == TextFlowSide.Both || side == (if (direction == LayoutDirection.Ltr) TextFlowSide.Start else TextFlowSide.End)
        val textOnRight = side == TextFlowSide.Both || side == (if (direction == LayoutDirection.Ltr) TextFlowSide.End else TextFlowSide.Start)
        return Slot(
            left = if (textOnLeft) left - margin else Float.NEGATIVE_INFINITY,
            right = if (textOnRight) right + margin else Float.POSITIVE_INFINITY,
        )
    }

    private companion object {
        /** The number of edges that replace a curve. Curves are at most a quarter of an ellipse in usual shapes. */
        const val CURVE_EDGES = 16

        fun Path.edges(position: Offset): List<Edge> = buildList {
            var first = position
            var last = position
            fun edgeTo(point: Offset) {
                if (point != last) add(Edge(last, point))
                last = point
            }

            val points = FloatArray(8)
            val iterator = iterator(PathIterator.ConicEvaluation.AsConic)
            while (iterator.hasNext()) {
                val type = iterator.next(points)
                fun point(index: Int) = position + Offset(points[2 * index], points[2 * index + 1])
                when (type) {
                    PathSegment.Type.Move -> {
                        edgeTo(first)
                        first = point(0)
                        last = first
                    }
                    PathSegment.Type.Line -> edgeTo(point(1))
                    // A conic is a quadratic curve whose control point has a weight: this is how circles are described.
                    PathSegment.Type.Quadratic, PathSegment.Type.Conic -> for (i in 1..CURVE_EDGES) {
                        val weight = if (type == PathSegment.Type.Conic) points[6] else 1f
                        val t = i.toFloat() / CURVE_EDGES
                        val u = 1 - t
                        val control = 2 * u * t * weight
                        edgeTo((point(0) * (u * u) + point(1) * control + point(2) * (t * t)) / (u * u + control + t * t))
                    }
                    PathSegment.Type.Cubic -> for (i in 1..CURVE_EDGES) {
                        val t = i.toFloat() / CURVE_EDGES
                        val u = 1 - t
                        edgeTo(point(0) * (u * u * u) + point(1) * (3 * u * u * t) + point(2) * (3 * u * t * t) + point(3) * (t * t * t))
                    }
                    PathSegment.Type.Close -> edgeTo(first)
                    PathSegment.Type.Done -> {}
                }
            }
            edgeTo(first)
        }
    }
}

/** Finds the ranges that the obstacles leave free between two heights, from left to right. */
internal fun List<TextFlowObstacle>.freeSlots(width: Float, top: Float, bottom: Float, direction: LayoutDirection): List<Slot> =
    mapNotNull { it.excluded(top, bottom, direction) }
        .fold(listOf(Slot(0f, width))) { slots, excluded ->
            slots.flatMap {
                if (excluded.right <= it.left || excluded.left >= it.right) listOf(it)
                else listOf(Slot(it.left, excluded.left), Slot(excluded.right, it.right)).filter { part -> part.width > 0 }
            }
        }

/** The width of a text as whole pixels, which are what texts are measured with. */
internal fun Float.ceilToInt(): Int = ceil(this).toInt()
