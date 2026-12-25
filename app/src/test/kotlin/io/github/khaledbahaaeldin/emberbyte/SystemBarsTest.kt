package io.github.khaledbahaaeldin.emberbyte

import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The phone is in light mode (Robolectric default); the app theme decides the bar icons. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SystemBarsTest {

    private fun icons(dark: Boolean): Pair<Boolean, Boolean> {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).create().get()
        activity.applySystemBars(darkTheme = dark)
        val c = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        return c.isAppearanceLightStatusBars to c.isAppearanceLightNavigationBars
    }

    @Test
    fun app_dark_on_a_light_phone_uses_light_icons_on_both_bars() {
        assertEquals(false to false, icons(dark = true))
    }

    @Test
    fun app_light_uses_dark_icons_on_both_bars() {
        assertEquals(true to true, icons(dark = false))
    }
}
