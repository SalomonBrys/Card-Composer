package fr.sb.card_composer.export

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import fr.sb.card_composer.Card
import java.awt.Dialog
import java.nio.file.Path
import kotlinx.coroutines.flow.Flow

internal sealed interface Exporter {
    val name: String

    @Composable
    fun ColumnScope.Config()
    fun isConfigValid(): Boolean

    /**
     * Asks the user where to export, and returns null if they cancel.
     *
     * Must be called on the UI thread, which it blocks until the user answers.
     */
    fun requestOutput(parent: Dialog): Path?

    /** Exports with the configuration as it is when this function is called: later changes are ignored. */
    fun export(cards: List<Card>, output: Path): Flow<Progress>

    data class Progress(
        val current: Int,
        val count: Int,
    ) {
        fun progress() = current.toFloat() / count.toFloat()

        companion object {
            val Initial = Progress(0, Int.MAX_VALUE)
        }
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

private const val MAX_PIXEL_PER_INCH = 1200

/** Returns null if the text is not a supported resolution. */
internal fun parsePixelPerInch(text: String): Int? =
    text.trim().toIntOrNull()?.takeIf { it in 1..MAX_PIXEL_PER_INCH }
