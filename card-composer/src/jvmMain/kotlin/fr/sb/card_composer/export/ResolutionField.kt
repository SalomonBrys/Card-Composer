package fr.sb.card_composer.export

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.sb.card_composer.widget.ValidatedTextField

private const val MAX_PIXEL_PER_INCH = 1200

internal const val DEFAULT_PIXEL_PER_INCH = "300"

/** Returns null if the text is not a supported resolution. */
internal fun parsePixelPerInch(text: String): Int? =
    text.trim().toIntOrNull()?.takeIf { it in 1..MAX_PIXEL_PER_INCH }

@Composable
internal fun ResolutionField(value: String, onValueChange: (String) -> Unit) {
    ValidatedTextField(
        label = "Pixel per inch",
        value = value,
        isValid = parsePixelPerInch(value) != null,
        onValueChange = onValueChange,
        modifier = Modifier
            .width(128.dp)
    )
}
