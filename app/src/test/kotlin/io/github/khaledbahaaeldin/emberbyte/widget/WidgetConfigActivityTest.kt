package io.github.khaledbahaaeldin.emberbyte.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.test.core.app.ApplicationProvider
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.data.ThemeMode
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.ThemePresets
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetConfigActivityTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val twoByTwo = DpSize(110.dp, 110.dp)

    // ---- the screen's state

    @Test fun only_the_shapes_the_widget_allows_are_offered() {
        assertEquals(setOf(WidgetShape.ROUNDED, WidgetShape.PILL), WidgetConfigModel(WidgetKind.DATA_BAR, DpSize(250.dp, 40.dp), WidgetConfig()).shapes.toSet())
        assertEquals(
            setOf(WidgetShape.ROUNDED, WidgetShape.SCALLOPED, WidgetShape.LEAF),
            WidgetConfigModel(WidgetKind.WEEK, DpSize(250.dp, 110.dp), WidgetConfig()).shapes.toSet(),
        )
    }

    @Test fun a_shape_the_widget_does_not_allow_cannot_be_picked() {
        val m = WidgetConfigModel(WidgetKind.DATA_BAR, DpSize(250.dp, 40.dp), WidgetConfig())
        m.selectShape(WidgetShape.COOKIE)
        assertEquals(WidgetShape.ROUNDED, m.config.shape)
        m.selectShape(WidgetShape.PILL)
        assertEquals(WidgetShape.PILL, m.config.shape)
    }

    @Test fun a_saved_shape_that_no_longer_fits_shows_the_fallback_but_is_not_overwritten_until_the_user_picks() {
        val m = WidgetConfigModel(WidgetKind.TODAY, DpSize(250.dp, 110.dp), WidgetConfig(shape = WidgetShape.COOKIE))
        assertEquals(WidgetShape.ROUNDED, m.shownShape)
        assertEquals(WidgetShape.COOKIE, m.config.shape)
    }

    @Test fun the_theme_grid_is_same_as_app_then_the_twelve_presets() {
        val m = WidgetConfigModel(WidgetKind.TODAY, twoByTwo, WidgetConfig())
        assertEquals(listOf(WidgetConfig.APP_THEME) + ThemePresets.map { it.id }, m.themeIds)
        assertEquals(12, ThemePresets.size)
    }

    @Test fun mode_shows_the_apps_mode_for_the_app_theme_and_auto_for_a_preset() {
        val m = WidgetConfigModel(WidgetKind.TODAY, twoByTwo, WidgetConfig())
        assertEquals(WidgetMode.DARK, m.shownMode(appThemeMode = ThemeMode.DARK))
        assertEquals(WidgetMode.AUTO, m.shownMode(appThemeMode = ThemeMode.SYSTEM))
        m.selectTheme("nord")
        assertEquals(WidgetMode.AUTO, m.shownMode(appThemeMode = ThemeMode.DARK))
        m.selectMode(WidgetMode.LIGHT)
        assertEquals(WidgetMode.LIGHT, m.shownMode(appThemeMode = ThemeMode.DARK))
    }

    @Test fun every_receiver_maps_to_a_widget_kind_and_hero_is_today() {
        val expected = mapOf(
            "TodayWidgetReceiver" to WidgetKind.TODAY, "HeroWidgetReceiver" to WidgetKind.TODAY,
            "PlanWidgetReceiver" to WidgetKind.PLAN, "BentoWidgetReceiver" to WidgetKind.OVERVIEW,
            "DashboardWidgetReceiver" to WidgetKind.DASHBOARD, "AllowanceWidgetReceiver" to WidgetKind.ALLOWANCE,
            "DataBarWidgetReceiver" to WidgetKind.DATA_BAR, "WeekWidgetReceiver" to WidgetKind.WEEK,
            "TopAppsWidgetReceiver" to WidgetKind.TOP_APPS, "PlansWidgetReceiver" to WidgetKind.ALL_PLANS,
        )
        for ((cls, kind) in expected) assertEquals(cls, kind, kindOfReceiver("io.github.khaledbahaaeldin.emberbyte.widget.$cls"))
        assertNull(kindOfReceiver("com.other.Receiver"))
        assertTrue(glanceWidgetOf("io.github.khaledbahaaeldin.emberbyte.widget.HeroWidgetReceiver") is HeroWidget)
        assertTrue(glanceWidgetOf("io.github.khaledbahaaeldin.emberbyte.widget.WeekWidgetReceiver") is WeekWidget)
    }

    @Test fun the_size_comes_from_the_widget_options_with_a_default_when_missing() {
        assertEquals(DpSize(110.dp, 110.dp), configSize(WidgetKind.TODAY, minWidthDp = 0, minHeightDp = 0))
        assertEquals(DpSize(250.dp, 110.dp), configSize(WidgetKind.TODAY, minWidthDp = 250, minHeightDp = 110))
        assertEquals(DpSize(250.dp, 40.dp), configSize(WidgetKind.DATA_BAR, minWidthDp = 0, minHeightDp = 0))
    }

    // ---- provider XML

    private fun attrs(resId: Int): Map<String, String> {
        val p = context.resources.getXml(resId)
        while (p.eventType != XmlPullParser.END_DOCUMENT) {
            if (p.eventType == XmlPullParser.START_TAG && p.name == "appwidget-provider") {
                return (0 until p.attributeCount).associate { p.getAttributeName(it) to p.getAttributeValue(it) }
            }
            p.next()
        }
        error("no appwidget-provider")
    }

    private val providers = listOf(
        R.xml.today_widget_info, R.xml.hero_widget_info, R.xml.plan_widget_info, R.xml.bento_widget_info,
        R.xml.dashboard_widget_info, R.xml.allowance_widget_info, R.xml.data_bar_widget_info,
        R.xml.week_widget_info, R.xml.top_apps_widget_info, R.xml.plans_widget_info,
    )

    @Test fun every_provider_points_at_the_config_screen() {
        for (id in providers) {
            val a = attrs(id)
            assertEquals("$id", "io.github.khaledbahaaeldin.emberbyte.widget.WidgetConfigActivity", a["configure"])
        }
    }

    /** The framework stores widgetFeatures as flags: reconfigurable 1, hide_from_picker 2, configuration_optional 4. */
    private fun features(resId: Int): Int = attrs(resId)["widgetFeatures"]!!.removePrefix("0x").toInt(16)

    @Test @Config(sdk = [34])
    fun on_android_12_plus_every_provider_is_reconfigurable_and_the_screen_is_optional() {
        for (id in providers) {
            val f = features(id)
            assertTrue("$id features=$f", f and 1 != 0 && f and 4 != 0)
        }
    }

    @Test fun the_legacy_hero_provider_stays_hidden_from_the_picker_and_no_other_is() {
        assertTrue(features(R.xml.hero_widget_info) and 2 != 0)
        for (id in providers - R.xml.hero_widget_info) assertTrue("$id", features(id) and 2 == 0)
    }

    @Test fun the_base_provider_files_stay_valid_below_android_12() {
        // widgetFeatures and the target cells only exist from API 31: the base files must not use them.
        for (name in listOf("today", "hero", "plan", "bento", "dashboard", "allowance", "data_bar", "week", "top_apps", "plans")) {
            val text = java.io.File("src/main/res/xml/${name}_widget_info.xml").readText()
            assertFalse("$name base has widgetFeatures", text.contains("widgetFeatures"))
            assertFalse("$name base has targetCell", text.contains("targetCell"))
            assertTrue("$name base has configure", text.contains("android:configure=\"io.github.khaledbahaaeldin.emberbyte.widget.WidgetConfigActivity\""))
        }
    }

    @Test fun today_defaults_to_2x2_on_android_10_and_11_and_can_shrink_to_2x1() {
        val text = java.io.File("src/main/res/xml/today_widget_info.xml").readText()
        assertTrue(text, text.contains("android:minHeight=\"110dp\""))
        assertTrue(text, text.contains("android:minResizeHeight=\"60dp\""))
    }

    @Test fun the_config_activity_is_exported_and_listens_for_the_configure_action() {
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).setPackage(context.packageName)
        val found = context.packageManager.queryIntentActivities(intent, 0)
        val a = found.firstOrNull { it.activityInfo.name == "io.github.khaledbahaaeldin.emberbyte.widget.WidgetConfigActivity" }
        assertNotNull(found.toString(), a)
        assertTrue(a!!.activityInfo.exported)
    }

    // ---- the activity

    /** A widget the launcher has placed: provider info bound to an id, as the framework would hold it. */
    private fun placedWidget(receiver: Class<*> = TodayWidgetReceiver::class.java, id: Int = 7): Int {
        val info = android.appwidget.AppWidgetProviderInfo().apply {
            provider = android.content.ComponentName(context, receiver)
            minWidth = 110; minHeight = 110
        }
        val shadow = shadowOf(AppWidgetManager.getInstance(context))
        shadow.addInstalledProvider(info)
        shadow.addBoundWidget(id, info)
        return id
    }

    private fun launch(widgetId: Int?) = Robolectric.buildActivity(
        WidgetConfigActivity::class.java,
        Intent(context, WidgetConfigActivity::class.java).apply {
            if (widgetId != null) putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        },
    )

    @Test fun without_a_widget_id_it_finishes_cancelled() {
        val controller = launch(null).create()
        assertTrue(controller.get().isFinishing)
        assertEquals(Activity.RESULT_CANCELED, shadowOf(controller.get()).resultCode)
    }

    @Test fun with_an_invalid_widget_id_it_finishes_cancelled() {
        val controller = launch(AppWidgetManager.INVALID_APPWIDGET_ID).create()
        assertTrue(controller.get().isFinishing)
        assertEquals(Activity.RESULT_CANCELED, shadowOf(controller.get()).resultCode)
    }

    @Test fun the_result_is_cancelled_before_anything_is_chosen_and_carries_the_widget_id() {
        val id = placedWidget()
        val controller = launch(id).create()
        val activity = controller.get()
        assertFalse(activity.isFinishing)
        val shadow = shadowOf(activity)
        assertEquals(Activity.RESULT_CANCELED, shadow.resultCode)
        assertEquals(id, shadow.resultIntent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1))
    }

    @Test fun save_writes_that_widgets_state_sets_ok_and_finishes() = runBlocking {
        val id = placedWidget()
        val controller = launch(id).create().start().resume()
        val activity = controller.get()
        activity.save(WidgetConfig(WidgetShape.CLOVER, "nord", WidgetMode.DARK))
        val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(id)
        assertEquals(WidgetConfig(WidgetShape.CLOVER, "nord", WidgetMode.DARK), WidgetConfigStore.read(context, glanceId))
        assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
        assertTrue(activity.isFinishing)
    }

    @Test fun backing_out_writes_nothing_and_stays_cancelled() = runBlocking {
        val id = placedWidget()
        val controller = launch(id).create().start().resume()
        val activity = controller.get()
        activity.onBackPressedDispatcher.onBackPressed()
        val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(id)
        assertEquals(WidgetConfig(), WidgetConfigStore.read(context, glanceId))
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
    }

    @Test fun save_redraws_only_that_widget_and_never_all_of_them() = runBlocking {
        val id = placedWidget()
        val activity = launch(id).create().start().resume().get()
        val redrawn = mutableListOf<Pair<androidx.glance.appwidget.GlanceAppWidget, androidx.glance.GlanceId>>()
        activity.redraw = { widget, _, glanceId -> redrawn += widget to glanceId }
        activity.save(WidgetConfig(WidgetShape.COOKIE))
        val expected = GlanceAppWidgetManager(context).getGlanceIdBy(id)
        assertEquals(redrawn.toString(), 1, redrawn.size)
        assertTrue(redrawn.single().first is TodayWidget)
        assertEquals(expected, redrawn.single().second)
    }

    @Test @Config(sdk = [29])
    fun the_new_settings_are_already_stored_when_the_redraw_starts() = runBlocking {
        val id = placedWidget(AllowanceWidgetReceiver::class.java)
        val activity = launch(id).create().start().resume().get()
        val seenByRedraw = mutableListOf<WidgetConfig>()
        activity.redraw = { _, ctx, glanceId -> seenByRedraw += WidgetConfigStore.read(ctx, glanceId) }
        val chosen = WidgetConfig(WidgetShape.SUNNY, WidgetConfig.APP_THEME, WidgetMode.DARK)
        activity.save(chosen)
        assertEquals(listOf(chosen), seenByRedraw)
    }

    @Test fun save_with_an_invalid_widget_id_cancels_and_closes_instead_of_crashing() = runBlocking {
        val activity = launch(null).create().get()
        activity.save(WidgetConfig(WidgetShape.COOKIE))
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
        assertTrue(activity.isFinishing)
    }

    @Test fun save_with_a_widget_id_the_launcher_never_placed_cancels() = runBlocking {
        val activity = launch(9999).create().get()
        activity.save(WidgetConfig(WidgetShape.COOKIE))
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
        assertTrue(activity.isFinishing)
    }
}
