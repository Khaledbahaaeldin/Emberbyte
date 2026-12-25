package io.github.khaledbahaaeldin.emberbyte.sampler

import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DataSettingsIntentTest {
    @Test
    fun fallback_to_app_details_when_no_data_restriction_handler() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val intent = DataSettingsIntent.forPackage(context, "com.video")
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals(Uri.parse("package:com.video"), intent.data)
        assertTrue((intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
    }

    @Test
    @Suppress("DEPRECATION")
    fun returns_ignore_background_data_restrictions_when_handler_available() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val restrictionIntent = Intent(
            Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS,
            Uri.parse("package:com.video"),
        )
        val resolveInfo = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = "com.android.settings"
                name = "DataSettingsActivity"
                applicationInfo = ApplicationInfo().apply {
                    packageName = "com.android.settings"
                }
            }
        }
        shadowOf(context.packageManager).addResolveInfoForIntent(restrictionIntent, resolveInfo)

        val intent = DataSettingsIntent.forPackage(context, "com.video")
        assertEquals(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS, intent.action)
        assertEquals(Uri.parse("package:com.video"), intent.data)
        assertTrue((intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
    }

    @Test
    fun resolve_flags_the_app_info_fallback_so_the_screen_can_show_the_hint() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val target = DataSettingsIntent.resolve(context, "com.video")
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, target.intent.action)
        assertTrue(target.appInfoOnly)
    }

    @Test
    @Suppress("DEPRECATION")
    fun resolve_does_not_flag_the_hint_when_the_data_restriction_page_exists() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val restrictionIntent = Intent(
            Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS,
            Uri.parse("package:com.video"),
        )
        val resolveInfo = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = "com.android.settings"
                name = "DataSettingsActivity"
                applicationInfo = ApplicationInfo().apply { packageName = "com.android.settings" }
            }
        }
        shadowOf(context.packageManager).addResolveInfoForIntent(restrictionIntent, resolveInfo)

        val target = DataSettingsIntent.resolve(context, "com.video")
        assertEquals(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS, target.intent.action)
        assertTrue(!target.appInfoOnly)
    }

    private class ThrowingContext(base: android.content.Context, private val failing: (Intent) -> Boolean) : android.content.ContextWrapper(base) {
        val started = mutableListOf<Intent>()
        override fun startActivity(intent: Intent) {
            if (failing(intent)) throw android.content.ActivityNotFoundException("none")
            started += intent
        }
    }

    @Test
    fun launch_falls_back_to_the_app_info_page_when_the_restriction_page_cannot_open() {
        val base = ApplicationProvider.getApplicationContext<Application>()
        val context = ThrowingContext(base) { it.action == Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS }
        val restriction = Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS, Uri.parse("package:com.video"))
        DataSettingsIntent.launch(context, restriction, "com.video")
        assertEquals(listOf(Settings.ACTION_APPLICATION_DETAILS_SETTINGS), context.started.map { it.action })
        assertEquals(Uri.parse("package:com.video"), context.started.single().data)
    }

    @Test
    fun launch_does_not_crash_when_no_settings_screen_exists_at_all() {
        val base = ApplicationProvider.getApplicationContext<Application>()
        val context = ThrowingContext(base) { true }
        DataSettingsIntent.launch(context, Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS), "com.video")
        assertTrue(context.started.isEmpty())
    }

    @Test
    fun launch_opens_the_given_page_when_it_works() {
        val base = ApplicationProvider.getApplicationContext<Application>()
        val context = ThrowingContext(base) { false }
        val restriction = Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS)
        DataSettingsIntent.launch(context, restriction, "com.video")
        assertEquals(listOf(restriction), context.started)
    }
}
