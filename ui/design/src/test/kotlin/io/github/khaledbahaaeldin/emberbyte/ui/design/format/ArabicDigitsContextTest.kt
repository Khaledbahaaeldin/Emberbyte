package io.github.khaledbahaaeldin.emberbyte.ui.design.format

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Outside Egypt, Android formats %d with 0-9 for Arabic unless the locale asks for its own digits. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ArabicDigitsContextTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    @Config(qualifiers = "ar-rAE")
    fun an_arabic_context_asks_for_arabic_digits() {
        val locale = context.withArabicDigits().resources.configuration.locales[0]
        assertEquals("arab", locale.getUnicodeLocaleType("nu"))
        assertEquals("AE", locale.country)
    }

    @Test
    @Config(qualifiers = "en-rUS")
    fun other_languages_keep_their_context() {
        assertSame(context, context.withArabicDigits())
    }
}
