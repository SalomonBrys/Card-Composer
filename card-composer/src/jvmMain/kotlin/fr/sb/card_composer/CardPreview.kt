package fr.sb.card_composer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.min

private val cornerRadius = 2.mm

@Composable
internal fun CardPreview(
    face: CardFace,
    hideBleed: Boolean,
    showSafeArea: Boolean,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.Center,
) {
    var boxSize: IntSize by remember { mutableStateOf(IntSize.Zero) }
    Box(
        contentAlignment = contentAlignment,
        modifier = modifier
            .padding(16.dp)
            .onSizeChanged { boxSize = it }
    ) {
        if (boxSize != IntSize.Zero) {
            val fullCardSize = CardSize.fullSize(face.size)
            val widthRatio = boxSize.width / fullCardSize.width.value
            val heightRatio = boxSize.height / fullCardSize.height.value
            val safeAreaColor = MaterialTheme.colorScheme.primaryContainer
            val backgroundColor = MaterialTheme.colorScheme.background

            CompositionLocalProvider(LocalDensity provides Density(min(widthRatio, heightRatio))) {
                CardFaceContent(
                    face = face,
                    modifier = Modifier
                        .size(fullCardSize)
                        .clipToBounds()
                        .drawWithContent {
                            drawContent()
                            if (showSafeArea) drawSafeArea(safeAreaColor)
                            drawBleedMask(backgroundColor, alpha = if (hideBleed) 1f else 0.2f)
                        }
                )
            }
        }
    }
}

private fun DrawScope.drawSafeArea(color: Color) {
    val padding = CardSize.safePadding.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(padding, padding),
        size = Size(size.width - padding * 2, size.height - padding * 2),
        cornerRadius = CornerRadius(cornerRadius.toPx()),
        style = Stroke(
            width = .6.mm.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.mm.toPx(), 1.mm.toPx())),
        ),
        alpha = .8f,
    )
}

/** Covers what is outside the cut line. */
private fun DrawScope.drawBleedMask(color: Color, alpha: Float) {
    val bleed = CardSize.bleed.toPx()
    val cutLine = Path().apply {
        addRoundRect(
            RoundRect(
                left = bleed,
                top = bleed,
                right = size.width - bleed,
                bottom = size.height - bleed,
                cornerRadius = CornerRadius(cornerRadius.toPx()),
            )
        )
    }
    clipPath(cutLine, clipOp = ClipOp.Difference) {
        drawRect(color, alpha = alpha)
    }
}
