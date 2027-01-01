package io.github.khaledbahaaeldin.emberbyte.ui.design.number

import org.junit.Assert.assertEquals
import org.junit.Test

/** The rolling number lines its digits up on the decimal point, whichever sign writes it. */
class ArabicDecimalPointTest {
    @Test
    fun digits_keep_their_places_around_an_arabic_decimal_point() {
        val western = "12.5".indices.map { digitSlotKey("12.5", it) }
        val arabic = "١٢٫٥".indices.map { digitSlotKey("١٢٫٥", it) }
        assertEquals(western, arabic)
    }
}
