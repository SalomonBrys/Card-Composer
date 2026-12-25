package fr.sb.card_composer

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.use
import fr.sb.card_composer.export.testCard
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlin.test.Test
import kotlin.test.assertEquals

class CardComposerTest {
    @Test
    fun followsChangesOfTheCardList() {
        var displayed: String? = null
        fun card(name: String) = testCard(name).copy(front = { displayed = name; Box(Modifier) })

        var cards by mutableStateOf(listOf(card("a"), card("b"), card("c")))
        val keyEvents = MutableSharedFlow<ComposerKeyEvent>(extraBufferCapacity = 1)
        ImageComposeScene(1400, 800) { CardComposer(cards, keyEvents) }.use { scene ->
            // The preview needs a second frame, once its size is known.
            var time = 0L
            fun render() = repeat(3) { time += 16_000_000; scene.render(time).close() }

            render()
            assertEquals("a", displayed)

            repeat(2) {
                keyEvents.tryEmit(ComposerKeyEvent.Next)
                render()
            }
            assertEquals("c", displayed)

            cards = listOf(card("a"), card("b"))
            render()
            assertEquals("b", displayed)

            cards = emptyList()
            render()

            cards = listOf(card("d"))
            render()
            assertEquals("d", displayed)
        }
    }
}
