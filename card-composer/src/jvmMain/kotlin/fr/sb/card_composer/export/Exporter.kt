package fr.sb.card_composer.export

import androidx.compose.runtime.Composable
import fr.sb.card_composer.Card
import kotlinx.coroutines.flow.Flow
import java.awt.Dialog
import java.nio.file.Path

/** An export format, with the state of its settings in the export dialog. */
internal sealed interface Exporter {
    val name: String

    val isConfigValid: Boolean

    /** The form that edits the configuration, to be displayed in a column. */
    @Composable
    fun Settings()

    /**
     * Asks the user where to export, and returns null if they cancel.
     *
     * Must be called on the UI thread, which it blocks until the user answers.
     */
    fun requestOutput(parent: Dialog): Path?

    /** Exports with the configuration as it is when this function is called: later changes are ignored. */
    fun export(cards: List<Card>, output: Path): Flow<ExportProgress>
}

internal data class ExportProgress(
    val current: Int,
    val total: Int,
) {
    val fraction: Float get() = current.toFloat() / total

    companion object {
        val Initial = ExportProgress(0, 1)
    }
}

/** The cards that have at least one copy, after having checked that shared backs are consistent. */
internal fun List<Card>.exported(): List<Card> {
    val exported = filter { it.count > 0 }
    require(exported.isNotEmpty()) { "There is no card to export" }
    exported.filter { it.back.id != null }.groupBy { it.back.id }.forEach { (id, cards) ->
        require(cards.distinctBy { it.size }.size == 1) { "All cards that share the back '$id' must be of the same size" }
    }
    return exported
}
