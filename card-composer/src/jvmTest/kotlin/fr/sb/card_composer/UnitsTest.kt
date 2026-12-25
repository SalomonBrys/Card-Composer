package fr.sb.card_composer

import kotlin.test.Test
import kotlin.test.assertEquals

class UnitsTest {
    @Test
    fun physicalUnitsAreConvertedToPoints() {
        assertEquals(72f, 1.inch.value)
        assertEquals(72f, 25.4.mm.value, 0.001f)
        assertEquals(12f, 12.pt.value)
    }

    @Test
    fun fullSizeAddsTheBleedOnEverySide() {
        val full = CardSize.fullSize(PtSize(63.mm, 88.mm))
        assertEquals(69.36.mm.value, full.width.value, 0.001f)
        assertEquals(94.36.mm.value, full.height.value, 0.001f)
    }
}
