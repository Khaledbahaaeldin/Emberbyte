package io.github.khaledbahaaeldin.emberbyte.sampler

import android.app.Application
import android.graphics.drawable.Icon
import androidx.test.core.app.ApplicationProvider
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SpeedIconTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()

    private fun text(on: Boolean, offline: Boolean = false) = liveNotificationText(
        0L, 340_000L, ByteUnits.DECIMAL, showSpeed = false, offline = offline, statusBarSpeed = on,
    )

    @Test fun the_label_is_a_short_number_over_its_unit() {
        assertEquals(SpeedIconLabel("340", "KB/s"), speedIconLabel(340_000L, ByteUnits.DECIMAL))
        assertEquals(SpeedIconLabel("0", "B/s"), speedIconLabel(-1L, ByteUnits.DECIMAL))
        listOf(1_240_000L, 12_500_000L, 999_000_000L).forEach {
            val value = speedIconLabel(it, ByteUnits.DECIMAL).value
            assertTrue("too wide for an icon: $value", value.length <= 4)
        }
    }

    @Test fun there_is_no_speed_icon_when_the_setting_is_off_or_offline() {
        assertNull(text(on = false).speedIcon)
        assertNull(text(on = true, offline = true).speedIcon)
        assertEquals(SpeedIconLabel("340", "KB/s"), text(on = true).speedIcon)
    }

    @Test fun the_notification_uses_the_drawn_icon_only_when_the_setting_is_on() {
        val builder = LiveNotificationBuilder(context)
        assertEquals(Icon.TYPE_BITMAP, builder.build(text(on = true)).smallIcon.type)
        assertEquals(Icon.TYPE_RESOURCE, builder.build(text(on = false)).smallIcon.type)
    }
}
