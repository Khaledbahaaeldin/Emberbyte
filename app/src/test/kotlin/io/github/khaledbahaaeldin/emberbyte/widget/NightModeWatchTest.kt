package io.github.khaledbahaaeldin.emberbyte.widget

import android.app.Application
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Android 10 and 11 do not redraw a widget when the phone flips light/dark, so the app notices the flip and asks
 * for one redraw. The decision is tested here; whether a real launcher then shows the right colours is not.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)   // not the app itself, which installs its own watch
class NightModeWatchTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()

    private fun config(night: Boolean) = Configuration().apply {
        uiMode = (if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO) or Configuration.UI_MODE_TYPE_NORMAL
    }

    @Before fun clean() {
        app.getSharedPreferences(NightModeWatch.PREFS, 0).edit().clear().commit()
    }

    @Test fun refresh_is_wanted_only_when_a_known_night_flag_changed() {
        assertFalse(NightModeWatch.shouldRefresh(stored = null, current = true))
        assertFalse(NightModeWatch.shouldRefresh(stored = true, current = true))
        assertFalse(NightModeWatch.shouldRefresh(stored = false, current = false))
        assertTrue(NightModeWatch.shouldRefresh(stored = false, current = true))
        assertTrue(NightModeWatch.shouldRefresh(stored = true, current = false))
    }

    @Test fun night_is_read_from_the_ui_mode_bits_only() {
        assertTrue(NightModeWatch.isNight(config(true)))
        assertFalse(NightModeWatch.isNight(config(false)))
        assertFalse(NightModeWatch.isNight(Configuration().apply { uiMode = Configuration.UI_MODE_TYPE_NORMAL }))
    }

    @Test fun check_remembers_the_flag_and_reports_a_flip_once() {
        assertFalse("first sight is not a flip", NightModeWatch.check(app, config(false)))
        assertFalse(NightModeWatch.check(app, config(false)))
        assertTrue(NightModeWatch.check(app, config(true)))
        assertFalse("the same flip is not reported twice", NightModeWatch.check(app, config(true)))
        assertTrue(NightModeWatch.check(app, config(false)))
    }

    @Test fun a_configuration_change_that_flips_night_asks_for_exactly_one_redraw() {
        var redraws = 0
        NightModeWatch.install(app, startConfig = config(false)) { redraws++ }
        app.onConfigurationChanged(config(false))     // nothing changed
        assertEquals(0, redraws)
        app.onConfigurationChanged(config(true))      // flipped to dark
        assertEquals(1, redraws)
        app.onConfigurationChanged(config(true))      // a rotation or font change while dark
        assertEquals(1, redraws)
        app.onConfigurationChanged(config(false))     // and back
        assertEquals(2, redraws)
    }

    @Test fun starting_the_app_after_the_phone_flipped_while_it_was_not_running_asks_for_a_redraw() {
        NightModeWatch.check(app, config(false))      // last run was light
        var redraws = 0
        NightModeWatch.install(app, startConfig = config(true)) { redraws++ }
        assertEquals(1, redraws)
    }
}
