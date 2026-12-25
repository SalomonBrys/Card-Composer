package fr.sb.card_composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue

/** Shows only the cards of a [group], or the cards without a group if it is null. */
internal data class GroupFilter(val group: String?) {
    val label: String get() = group ?: UNGROUPED_LABEL
}

/**
 * What is displayed by the viewer.
 *
 * The deck may change at any time: the selected group and index are only used as long as they exist.
 */
@Stable
internal class ViewerState(deck: State<List<Card>>) {
    private val deck by deck
    private var selectedFilter: GroupFilter? by mutableStateOf(null)
    private var selectedIndex by mutableStateOf(0)

    private val groups by derivedStateOf {
        val duplicate = this.deck.groupBy { it.key }.values.firstOrNull { it.size > 1 }
        if (duplicate != null) error("Duplicate card name '${duplicate.first().fullName}'")
        this.deck.groupBy { it.groupKey }
    }

    val filters: List<GroupFilter> get() = groups.keys.map(::GroupFilter)

    /** The filter that is applied, or null if all cards are displayed. */
    val filter: GroupFilter? get() = selectedFilter?.takeIf { it.group in groups }

    /** The cards that can be browsed. */
    val cards: List<Card> by derivedStateOf { filter?.let { groups.getValue(it.group) } ?: this.deck }

    val index: Int get() = selectedIndex.coerceIn(0, cards.lastIndex.coerceAtLeast(0))

    val hasPrevious: Boolean get() = index > 0
    val hasNext: Boolean get() = index < cards.lastIndex

    fun filterBy(filter: GroupFilter?) {
        selectedFilter = filter
        selectedIndex = 0
    }

    fun select(index: Int) {
        selectedIndex = index
    }

    fun previous() {
        if (hasPrevious) select(index - 1)
    }

    fun next() {
        if (hasNext) select(index + 1)
    }
}

@Composable
internal fun rememberViewerState(cards: List<Card>): ViewerState {
    val deck = rememberUpdatedState(cards)
    return remember { ViewerState(deck) }
}
