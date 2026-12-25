package fr.sb.card_composer.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.sb.card_composer.Card
import fr.sb.card_composer.widget.LabeledCheckbox
import kotlinx.coroutines.flow.Flow
import java.awt.Dialog
import java.nio.file.Path

internal class PngExporter : Exporter {
    override val name: String get() = "PNG"

    private var withBleed by mutableStateOf(true)
    private var forcePortrait by mutableStateOf(false)
    private var pixelPerInch by mutableStateOf(DEFAULT_PIXEL_PER_INCH)

    /** Null if the settings are not valid. */
    private val config: PngConfig?
        get() = PngConfig(
            withBleed = withBleed,
            forcePortrait = forcePortrait,
            pixelPerInch = parsePixelPerInch(pixelPerInch) ?: return null,
        )

    override val isConfigValid: Boolean get() = config != null

    @Composable
    override fun Settings() {
        ResolutionField(pixelPerInch) { pixelPerInch = it }
        LabeledCheckbox("With bleed", withBleed) { withBleed = it }
        LabeledCheckbox("Force Portrait", forcePortrait) { forcePortrait = it }
    }

    override fun requestOutput(parent: Dialog): Path? = requestDirectory(parent)

    override fun export(cards: List<Card>, output: Path): Flow<ExportProgress> =
        exportPng(cards, requireNotNull(config) { "Invalid settings" }, output)
}
