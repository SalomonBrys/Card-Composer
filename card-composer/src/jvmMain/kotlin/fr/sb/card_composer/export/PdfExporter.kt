package fr.sb.card_composer.export

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.sb.card_composer.Card
import fr.sb.card_composer.Pt
import fr.sb.card_composer.mm
import fr.sb.card_composer.widget.Dropdown
import fr.sb.card_composer.widget.LabeledCheckbox
import fr.sb.card_composer.widget.ValidatedTextField
import kotlinx.coroutines.flow.Flow
import java.awt.Dialog
import java.nio.file.Path

internal class PdfExporter : Exporter {
    override val name: String get() = "PDF"

    private var format by mutableStateOf(PageFormat.A4)
    private var orientation by mutableStateOf(Orientation.Portrait)
    private var withBacks by mutableStateOf(true)
    private var forceImageOrientation by mutableStateOf(false)
    private var pixelPerInch by mutableStateOf(DEFAULT_PIXEL_PER_INCH)
    private var printerMargin by mutableStateOf("2.5")

    /** Null if the settings are not valid. */
    private val config: PdfConfig?
        get() = PdfConfig(
            format = format,
            orientation = orientation,
            withBacks = withBacks,
            forceImageOrientation = forceImageOrientation,
            pixelPerInch = parsePixelPerInch(pixelPerInch) ?: return null,
            printerMargin = parsePrinterMargin(printerMargin) ?: return null,
        )

    override val isConfigValid: Boolean get() = config != null

    @Composable
    override fun Settings() {
        Dropdown(
            value = format,
            options = PageFormat.entries,
            label = { it.label },
            onSelect = { format = it },
            modifier = Modifier.width(160.dp),
        )
        Dropdown(
            value = orientation,
            options = Orientation.entries,
            label = { it.name },
            onSelect = { orientation = it },
            modifier = Modifier.width(160.dp),
        )
        ResolutionField(pixelPerInch) { pixelPerInch = it }
        ValidatedTextField(
            label = "Printer margin (mm)",
            value = printerMargin,
            isValid = parsePrinterMargin(printerMargin) != null,
            onValueChange = { printerMargin = it },
            modifier = Modifier.width(192.dp),
        )
        LabeledCheckbox("Include backs", withBacks) { withBacks = it }
        LabeledCheckbox("Force image orientation", forceImageOrientation) { forceImageOrientation = it }
    }

    private fun parsePrinterMargin(text: String): Pt? =
        text.trim().replace(',', '.').toFloatOrNull()?.takeIf { it in 0f..50f }?.mm

    override fun requestOutput(parent: Dialog): Path? = requestPdfFile(parent)

    override fun export(cards: List<Card>, output: Path): Flow<ExportProgress> =
        exportPdf(cards, requireNotNull(config) { "Invalid settings" }, output)
}
