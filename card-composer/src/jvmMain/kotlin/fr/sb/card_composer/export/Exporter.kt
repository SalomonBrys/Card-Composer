package fr.sb.card_composer.export

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import fr.sb.card_composer.Card
import kotlinx.coroutines.flow.Flow

internal sealed interface Exporter {
    val name: String

    @Composable
    fun ColumnScope.Config()
    fun isConfigValid(): Boolean

    fun export(cards: List<Card>): Flow<Progress>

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
