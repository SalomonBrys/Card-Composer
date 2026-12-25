package fr.sb.card_composer

import androidx.compose.runtime.mutableStateOf
import fr.sb.card_composer.export.testCard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class ViewerStateTest {
    private val deck = mutableStateOf(
        listOf(testCard("a", group = "G"), testCard("b", group = "G"), testCard("c"))
    )
    private val viewer = ViewerState(deck)

    private val displayed get() = viewer.cards[viewer.index].name

    @Test
    fun navigationStopsAtBothEnds() {
        viewer.previous()
        assertEquals("a", displayed)
        repeat(5) { viewer.next() }
        assertEquals("c", displayed)
        assertFalse(viewer.hasNext)
    }

    @Test
    fun cardsCanBeFilteredByGroup() {
        assertEquals(listOf("G", UNGROUPED_LABEL), viewer.filters.map { it.label })
        viewer.next()
        viewer.filterBy(GroupFilter(null))
        assertEquals(listOf("c"), viewer.cards.map { it.name })
        assertEquals("c", displayed)
        viewer.filterBy(null)
        assertEquals(3, viewer.cards.size)
    }

    @Test
    fun removedGroupsAndCardsAreNotDisplayed() {
        viewer.filterBy(GroupFilter("G"))
        viewer.next()
        deck.value = listOf(testCard("d"))
        assertNull(viewer.filter)
        assertEquals("d", displayed)

        deck.value = emptyList()
        viewer.next()
        viewer.previous()
        deck.value = listOf(testCard("e"))
        assertEquals("e", displayed)
    }

    @Test
    fun duplicateNamesAreRejected() {
        deck.value = listOf(testCard("a"), testCard("a"))
        assertFailsWith<IllegalStateException> { viewer.filters }
    }
}
