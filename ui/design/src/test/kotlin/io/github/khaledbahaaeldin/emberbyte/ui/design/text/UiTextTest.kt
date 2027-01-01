package io.github.khaledbahaaeldin.emberbyte.ui.design.text

import io.github.khaledbahaaeldin.emberbyte.ui.design.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UiTextTest {
    private val resources get() = RuntimeEnvironment.getApplication().resources

    @Test
    fun raw_text_is_returned_unchanged() {
        assertEquals("Pixel 9 · Wi-Fi", UiText.raw("Pixel 9 · Wi-Fi").resolve(resources))
    }

    @Test
    fun resource_arguments_fill_the_placeholders_in_order() {
        assertEquals("3.71 GB on Friday", UiText.res(R.string.design_amount_on_weekday, "3.71", "GB", "Friday").resolve(resources))
    }

    @Test
    fun an_argument_may_itself_be_a_ui_text() {
        val inner = UiText.res(R.string.design_wifi_amount, "1.2", "GB")
        assertEquals("Wi-Fi 1.2 GB on Friday", UiText.res(R.string.design_amount_on_weekday, "Wi-Fi 1.2", "GB", UiText.raw("Friday")).resolve(resources))
        assertEquals("Wi-Fi 1.2 GB", inner.resolve(resources))
    }

    @Test
    fun joined_parts_are_resolved_each_and_concatenated() {
        assertEquals("Mobile 1 GB, x", UiText.joined(UiText.res(R.string.design_mobile_amount, "1", "GB"), UiText.raw(", x")).resolve(resources))
    }

    @Test
    fun equal_texts_are_equal_so_state_flows_do_not_re_emit() {
        assertEquals(UiText.res(R.string.design_pinned), UiText.res(R.string.design_pinned))
    }
}
