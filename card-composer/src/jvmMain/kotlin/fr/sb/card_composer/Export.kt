package fr.sb.card_composer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.onClick
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import fr.sb.card_composer.export.ExportProgress
import fr.sb.card_composer.export.Exporter
import fr.sb.card_composer.widget.Dropdown
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.awt.Dialog


private class ExportResult(val message: String, val isError: Boolean)

/** The content of the export dialog. */
@Composable
internal fun Export(
    cards: List<Card>,
    exporters: List<Exporter>,
    window: Dialog,
) {
    // Cards may change while the dialog is opened: they are selected by key, and removed ones are ignored.
    val selection = remember { mutableStateSetOf(*cards.map { it.key }.toTypedArray()) }
    var progress: ExportProgress? by remember { mutableStateOf(null) }

    Surface(Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .padding(8.dp)
        ) {
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .width(192.dp)
            ) {
                ExportSettings(
                    cards = cards.filter { it.key in selection },
                    exporters = exporters,
                    window = window,
                    progress = progress,
                    onProgress = { progress = it },
                )
            }
            CardSelection(
                cards = cards,
                selection = selection,
                modifier = Modifier
                    .weight(1f)
            )
        }

        progress?.let { ProgressOverlay(it) }
    }
}

@Composable
private fun ExportSettings(
    cards: List<Card>,
    exporters: List<Exporter>,
    window: Dialog,
    progress: ExportProgress?,
    onProgress: (ExportProgress?) -> Unit,
) {
    var exporter by remember { mutableStateOf(exporters.first()) }
    var result: ExportResult? by remember { mutableStateOf(null) }
    val scope = rememberCoroutineScope()

    fun export() {
        val output = exporter.requestOutput(window) ?: return
        onProgress(ExportProgress.Initial)
        result = null
        scope.launch {
            result = try {
                exporter.export(cards, output).collect { onProgress(it) }
                ExportResult("Exported to $output", isError = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                ExportResult("Export failed: ${e.message ?: e}", isError = true)
            } finally {
                onProgress(null)
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Dropdown(
            value = exporter,
            options = exporters,
            label = { it.name },
            onSelect = { exporter = it },
            modifier = Modifier.width(120.dp),
        )
        exporter.Settings()
        Button(
            onClick = ::export,
            enabled = progress == null && cards.isNotEmpty() && exporter.isConfigValid,
        ) {
            Text("Export")
        }
        result?.let {
            Text(
                text = it.message,
                color = if (it.isError) MaterialTheme.colorScheme.error else Color.Unspecified,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        }
    }
}

/** Shows the progress of an export and prevents clicks meanwhile. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProgressOverlay(progress: ExportProgress) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
            .onClick {}
    ) {
        CircularProgressIndicator(
            progress = { progress.fraction },
            strokeWidth = 8.dp,
            modifier = Modifier
                .size(128.dp)
        )
    }
}
