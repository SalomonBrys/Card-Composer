package fr.sb.card_composer

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf


public interface CardSize {
    public val portrait: PtSize
    public val landscape: PtSize

    public companion object {
        /** The area printed around the card, beyond the cut line, on each side. */
        public val bleed: Pt = 3.18.mm

        /** The area inside the card, along the cut line, that may be cut because of printing imprecision. */
        public val safeMargin: Pt = 3.18.mm

        @Deprecated("This is the bleed, not a safe margin.", ReplaceWith("bleed"))
        public val standardSafeMargin: Pt get() = bleed

        /** The size of a card with its bleed. */
        public fun fullSize(size: PtSize): PtSize = PtSize(size.width + bleed * 2, size.height + bleed * 2)

        /** The padding, from the edge of the bleed, that keeps content in the safe area. */
        public val safePadding: Pt get() = bleed + safeMargin

        public fun isPortrait(size: PtSize): Boolean = size.width <= size.height
        public fun isLandscape(size: PtSize): Boolean = size.width > size.height
    }

    public object Bridge : CardSize {
        override val portrait: PtSize = PtSize(57.mm, 89.mm)
        override val landscape: PtSize = PtSize(89.mm, 57.mm)
    }

    public object Domino : CardSize {
        override val portrait: PtSize = PtSize(44.mm, 89.mm)
        override val landscape: PtSize = PtSize(89.mm, 44.mm)
    }

    public object MiniEuropean : CardSize {
        override val portrait: PtSize = PtSize(44.mm, 67.mm)
        override val landscape: PtSize = PtSize(67.mm, 44.mm)
    }

    public object MiniUS : CardSize {
        override val portrait: PtSize = PtSize(41.mm, 63.mm)
        override val landscape: PtSize = PtSize(63.mm, 41.mm)
    }

    public object Poker : CardSize {
        override val portrait: PtSize = PtSize(63.mm, 88.mm)
        override val landscape: PtSize = PtSize(88.mm, 63.mm)
    }

    public object Trump : CardSize {
        override val portrait: PtSize = PtSize(62.mm, 100.mm)
        override val landscape: PtSize = PtSize(100.mm, 62.mm)
    }

    public object Square : CardSize {
        override val portrait: PtSize = PtSize(70.mm, 70.mm)
        override val landscape: PtSize = PtSize(70.mm, 70.mm)
    }

    public object SquareSmall : CardSize {
        override val portrait: PtSize = PtSize(50.8.mm, 50.8.mm)
        override val landscape: PtSize = PtSize(50.8.mm, 50.8.mm)
    }

    public object Tarot : CardSize {
        override val portrait: PtSize = PtSize(70.mm, 121.mm)
        override val landscape: PtSize = PtSize(121.mm, 70.mm)
    }
}

/**
 * @property name The name of the card, which must be unique in its group.
 * @property group The group of the card, used to browse and to organize exports.
 * @property count The number of copies to print. A card with a count of 0 is not exported.
 */
public data class Card(
    val size: PtSize,
    val theme: CardTheme,
    val name: String,
    val back: Back,
    val group: String? = null,
    val count: Int = 1,
    val front: @Composable BoxScope.() -> Unit,
) {
    init {
        require(count >= 0) { "The count of card '$name' must not be negative" }
    }

    /**
     * @property id Identifies a back shared by several cards, which must then have the same size.
     *   Only one of the backs that have the same id is exported: their contents must be the same.
     *   If null, the back is specific to its card.
     */
    public data class Back(
        val id: String? = null,
        val theme: CardTheme? = null,
        val content: @Composable BoxScope.() -> Unit,
    )
}

internal val Card.frontFace get() = CardFace(size, theme, front)

internal val Card.backFace get() = CardFace(size, back.theme ?: theme, back.content)

/** The group of the card, or null if it has none. */
internal val Card.groupKey: String? get() = group?.ifEmpty { null }

internal const val UNGROUPED_LABEL = "Ungrouped"

/** Identifies a card in a deck. */
internal val Card.key: Pair<String?, String> get() = groupKey to name

internal val Card.fullName get() = groupKey?.let { "$it - $name" } ?: name

internal class CardFace(
    val size: PtSize,
    val theme: CardTheme,
    val content: @Composable BoxScope.() -> Unit,
)

public val LocalCardSize: ProvidableCompositionLocal<PtSize> = compositionLocalOf<PtSize> { error("No card size provided") }
