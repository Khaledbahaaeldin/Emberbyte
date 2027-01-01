package io.github.khaledbahaaeldin.emberbyte.ui.design.format

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class DigitsTest {
    private val arabic = Locale.forLanguageTag("ar")

    @Test
    fun arabic_writes_its_own_digits_and_separators() {
        assertEquals("١٬٢٣٤٫٥ GB", localDigits("1,234.5 GB", arabic))
        assertEquals("٦٢٪", localDigits("62%", arabic))
        assertEquals("٧ PM، ٣ مارس.", localDigits("7 PM، 3 مارس.", arabic))
    }

    @Test
    fun other_languages_are_left_alone() {
        assertEquals("1,234.5 GB 62%", localDigits("1,234.5 GB 62%", Locale.ENGLISH))
    }

    @Test
    fun typed_arabic_digits_can_be_read_back() {
        assertEquals("1234.5", westernDigits("١٢٣٤٫٥"))
        assertEquals("12,5", westernDigits("۱۲,۵"))
    }

    @Test
    fun byte_amounts_use_the_phones_digits() {
        val before = Locale.getDefault()
        Locale.setDefault(arabic)
        try {
            assertEquals(FormattedBytes("١٫٥٠", "GB"), formatBytes(1_500_000_000L, ByteUnits.DECIMAL))
            assertEquals("١٫٥ GB", formatBarValue(1_500_000_000L, ByteUnits.DECIMAL))
            assertEquals("٠", formatBytes(0L, ByteUnits.DECIMAL).value)
        } finally {
            Locale.setDefault(before)
        }
    }
}
