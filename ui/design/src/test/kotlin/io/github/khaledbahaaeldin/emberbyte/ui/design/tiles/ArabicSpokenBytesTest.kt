package io.github.khaledbahaaeldin.emberbyte.ui.design.tiles

import androidx.compose.ui.test.junit4.createComposeRule
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rEG")
class ArabicSpokenBytesTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun empty_decimals_are_not_read_aloud() {
        var spoken = ""
        rule.setContent { spoken = spokenNetworkBytes(2_000_000_000L, ByteUnits.DECIMAL) }
        rule.waitForIdle()
        assertEquals("٢", spoken.substringBefore(' '))
        assertEquals("ar", Locale.getDefault().language)
    }
}
