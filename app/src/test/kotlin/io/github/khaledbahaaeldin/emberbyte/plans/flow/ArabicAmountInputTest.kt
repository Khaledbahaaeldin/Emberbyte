package io.github.khaledbahaaeldin.emberbyte.plans.flow

import io.github.khaledbahaaeldin.emberbyte.data.UnitSystem
import io.github.khaledbahaaeldin.emberbyte.plans.CapUnit
import io.github.khaledbahaaeldin.emberbyte.plans.bytesOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** An amount shown or typed in Arabic digits must stay editable and keep its value. */
class ArabicAmountInputTest {
    @Test
    fun the_arabic_decimal_sign_is_accepted_whatever_the_locale_says() {
        assertEquals("١٫٥", filterDecimalInput("١٫٥", '.'))
        assertEquals("١٫", filterDecimalInput("١٫", ','))
        assertNull(filterDecimalInput("١٫٥.", '.'))
    }

    @Test
    fun it_reads_back_as_the_same_amount() {
        assertEquals(1_500_000_000L, bytesOf("١٫٥", CapUnit.GB, UnitSystem.DECIMAL))
    }
}
