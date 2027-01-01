package fr.sb.card_composer.composable

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Gives the text of a [TextFlow] the largest size with which it fits.
 *
 * This is `TextAutoSize.StepBased` for a [TextFlow], as Compose does not let other composables use the original.
 *
 * @property minFontSize The smallest size, which is used even if the text does not fit.
 * @property maxFontSize The largest size.
 * @property stepSize The difference between two sizes.
 */
@Immutable
public data class TextFlowAutoSize(
    val minFontSize: TextUnit,
    val maxFontSize: TextUnit,
    val stepSize: TextUnit = 0.25.sp,
) {
    init {
        require(minFontSize.isSp && maxFontSize.isSp && stepSize.isSp) { "Font sizes must be in sp" }
        require(minFontSize.value > 0) { "minFontSize must be positive" }
        require(maxFontSize >= minFontSize) { "maxFontSize must not be smaller than minFontSize" }
        require(stepSize.value > 0) { "stepSize must be positive" }
    }

    internal class Sizes(val count: Int, private val size: (Int) -> TextUnit) {
        operator fun get(index: Int): TextUnit = size(index)
    }

    internal fun sizes(): Sizes {
        // The tolerance is for the last step not to be lost in a rounding.
        val steps = ((maxFontSize.value - minFontSize.value) / stepSize.value + 0.001f).toInt()
        return Sizes(steps + 1) { (minFontSize.value + it * stepSize.value).sp }
    }
}
