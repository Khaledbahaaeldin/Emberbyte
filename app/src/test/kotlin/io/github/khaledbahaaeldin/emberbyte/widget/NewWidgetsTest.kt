package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.provider.Settings
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.test.core.app.ApplicationProvider
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppUsage
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.ThemePresets
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Daily allowance, Data bar, This week, Top apps and All plans (spec 8.1). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NewWidgetsTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val palette = ThemePresets.first { it.id == "dusk" }.dark
    private val s2x2 = DpSize(110.dp, 110.dp)
    private val s4x2 = DpSize(250.dp, 110.dp)
    private val s4x4 = DpSize(250.dp, 180.dp)
    private val s4x1 = DpSize(250.dp, 40.dp)

    private fun apps(n: Int) = (1..n).map { AppUsage("com.example.app$it", "App $it", 10000 + it, (n - it + 1) * 100_000_000L, 0, null) }

    private fun allowance(d: WidgetData, config: WidgetConfig = WidgetConfig()) =
        renderGlanceTree(context, s2x2) { AllowanceWidget().AllowanceContent(d, palette, ImageBudget(), s2x2, config = config) }

    private fun dataBar(d: WidgetData) =
        renderGlanceTree(context, s4x1) { DataBarWidget().DataBarContent(d, palette, ImageBudget(), s4x1) }

    private fun week(d: WidgetData, size: DpSize = s4x2) =
        renderGlanceTree(context, size) { WeekWidget().WeekContent(d, palette, ImageBudget(), size) }

    private fun topApps(d: WidgetData, size: DpSize = s4x2) =
        renderGlanceTree(context, size) { TopAppsWidget().TopAppsContent(d, palette, ImageBudget(), size) }

    private fun plans(d: WidgetData, size: DpSize = s4x2) =
        renderGlanceTree(context, size) { PlansWidget().PlansContent(d, palette, ImageBudget(), size) }

    // ---- Daily allowance

    @Test fun allowance_shows_the_figure_per_day_and_opens_that_plan() {
        val root = allowance(W.data(plan = W.planState(id = 5L), allowance = 200_000_000L))
        val texts = W.texts(root)
        assertTrue(texts.toString(), "200" in texts && "MB" in texts && "Per day" in texts)
        assertTrue(W.intents(root).contains("emberbyte://plans/5"))
    }

    @Test fun allowance_with_nothing_left_says_over_the_cap_and_shows_no_figure() {
        val texts = W.texts(allowance(W.data(plan = W.planState(used = 10_300_000_000L), allowance = null)))
        assertTrue(texts.toString(), "Over the cap" in texts)
        assertFalse(texts.toString(), "Per day" in texts)
    }

    @Test fun allowance_states_and_shape_rules() {
        assertTrue("Can't read usage" in W.texts(allowance(W.data(permission = false))))
        val none = W.texts(allowance(W.data(plan = null, allPlans = emptyList())))
        assertTrue(none.toString(), "No plan yet" in none && "Set up" in none)
        assertTrue("Primary SIM" in W.texts(allowance(W.data(allowance = 1L))))
        assertFalse("Primary SIM" in W.texts(allowance(W.data(allowance = 1L), WidgetConfig(shape = WidgetShape.SUNNY))))
    }

    @Test fun allowance_notes_when_the_sample_is_old_in_every_state_but_never_when_it_is_fresh() {
        val old = W.NOW.minusSeconds(45 * 60)
        val fresh = W.NOW.minusSeconds(5 * 60)
        val states = mapOf(
            "per day" to W.data(plan = W.planState(id = 5L), allowance = 200_000_000L, lastSampleAt = old),
            "over the cap" to W.data(plan = W.planState(used = 10_300_000_000L), allowance = null, lastSampleAt = old),
            "starts later" to W.data(plan = W.planState(dormant = true, used = 0L), lastSampleAt = old),
            "no plan" to W.data(plan = null, allPlans = emptyList(), lastSampleAt = old),
        )
        for ((name, d) in states) {
            val texts = W.texts(allowance(d))
            assertTrue("$name: $texts", texts.any { it.startsWith("Updated 11:15") })
        }
        for ((name, d) in states) {
            val texts = W.texts(allowance(d.copy(lastSampleAt = fresh)))
            assertFalse("$name fresh: $texts", texts.any { it.startsWith("Updated") })
        }
    }

    // ---- Data bar

    @Test fun data_bar_button_opens_android_data_settings_and_the_bar_opens_home() {
        val root = dataBar(W.data())
        assertTrue(W.texts(root).toString(), "Data settings" in W.texts(root))
        assertTrue(W.intents(root).contains("emberbyte://home"))
        // In this sandbox no screen answers the data-usage action, so the fallback is on the tree.
        assertTrue(W.intentActions(root).toString(), W.intentActions(root).any { it == Settings.ACTION_WIRELESS_SETTINGS || it == Settings.ACTION_DATA_USAGE_SETTINGS })
    }

    @Test fun data_settings_uses_the_data_usage_screen_when_the_phone_has_one() {
        val pm = shadowOf(context.packageManager)
        val info = ResolveInfo().apply { activityInfo = ActivityInfo().apply { packageName = "com.android.settings"; name = "DataUsage" } }
        pm.addResolveInfoForIntent(Intent(Settings.ACTION_DATA_USAGE_SETTINGS), info)
        assertEquals(Settings.ACTION_DATA_USAGE_SETTINGS, dataSettingsIntent(context).action)
    }

    @Test fun data_settings_falls_back_to_wireless_settings_when_there_is_no_data_usage_screen() {
        assertEquals(Settings.ACTION_WIRELESS_SETTINGS, dataSettingsIntent(context).action)
    }

    @Test fun data_bar_states() {
        assertTrue("Can't read usage" in W.texts(dataBar(W.data(permission = false))))
        val over = W.texts(dataBar(W.data(plan = W.planState(used = 10_500_000_000L))))
        assertTrue(over.toString(), "Over the cap" in over && "1.24" in over)
    }

    // ---- This week

    @Test fun week_shows_seven_labelled_bars_with_today_last_and_the_total() {
        val d = W.data()
        val root = week(d)
        val days = W.descriptions(root).filter { it.contains(", ") && !it.startsWith("Last 7") }
        assertEquals(W.descriptions(root).toString(), 7, days.size)
        assertTrue(days.last().startsWith("Sat")) // 2026-10-10 is a Saturday
        assertTrue("This week" in W.texts(root))
        assertTrue("2.80 GB" in W.texts(root)) // 100+200+...+700 MB
    }

    @Test fun week_opens_history_and_still_shows_usage_without_a_plan() {
        val root = week(W.data(plan = null, allPlans = emptyList()))
        assertTrue(W.intents(root).contains("emberbyte://history"))
        assertTrue("This week" in W.texts(root))
    }

    @Test fun week_without_usage_access() {
        assertTrue("Can't read usage" in W.texts(week(W.data(permission = false))))
    }

    @Test fun bar_heights_are_proportional_and_an_empty_day_is_a_stub() {
        val h = barHeights(listOf(0L, 50L, 100L), 40.dp, 3.dp)
        assertEquals(3f, h[0].value, 0.01f)
        assertEquals(21.5f, h[1].value, 0.01f)
        assertEquals(40f, h[2].value, 0.01f)
        assertTrue(barHeights(listOf(0L, 0L), 40.dp).all { it.value == 3f })
    }

    // ---- Top apps

    @Test fun top_apps_rows_open_their_app_and_the_card_opens_apps() {
        val root = topApps(W.data(apps = apps(4)))
        val intents = W.intents(root)
        assertTrue(intents.toString(), "emberbyte://apps" in intents)
        assertTrue(intents.toString(), "emberbyte://apps/com.example.app1" in intents)
        assertTrue("Top apps" in W.texts(root))
    }

    @Test fun top_apps_shows_three_rows_in_4x2_and_four_when_taller() {
        val three = W.texts(topApps(W.data(apps = apps(4)))).filter { it.startsWith("App ") }
        val four = W.texts(topApps(W.data(apps = apps(4)), s4x4)).filter { it.startsWith("App ") }
        assertEquals(3, three.size)
        assertEquals(4, four.size)
    }

    @Test fun top_apps_empty_and_blocked() {
        assertTrue("No app usage yet" in W.texts(topApps(W.data(apps = emptyList()))))
        assertTrue("Can't read usage" in W.texts(topApps(W.data(permission = false))))
    }

    // ---- All plans

    @Test fun all_plans_lists_plans_in_order_and_each_row_opens_its_plan() {
        val a = W.planState(id = 1L, name = "Urgent", used = 9_000_000_000L)
        val b = W.planState(id = 2L, name = "Safe", used = 1_000_000_000L)
        val root = plans(W.data(plan = a, allPlans = listOf(a, b)))
        val names = W.texts(root).filter { it == "Urgent" || it == "Safe" }
        assertEquals(listOf("Urgent", "Safe"), names)
        val intents = W.intents(root)
        assertTrue(intents.toString(), "emberbyte://plans/1" in intents && "emberbyte://plans/2" in intents)
    }

    @Test fun all_plans_row_states() {
        val over = W.planState(id = 1L, name = "Over", used = 11_000_000_000L)
        val later = W.planState(id = 2L, name = "Later", dormant = true, startsAt = Instant.parse("2026-11-01T00:00:00Z"))
        val texts = W.texts(plans(W.data(plan = over, allPlans = listOf(over, later))))
        assertTrue(texts.toString(), "Over the cap" in texts)
        assertTrue(texts.toString(), "Starts 1 Nov" in texts)
    }

    private fun manyPlans(n: Int) = (1..n).map { W.planState(id = it.toLong(), name = "Plan $it", used = it * 100_000_000L) }

    @Test fun all_plans_says_how_many_more_there_are_and_that_line_opens_the_plans_screen() {
        val six = manyPlans(6)
        val small = plans(W.data(plan = six.first(), allPlans = six), s4x2)       // 2 rows
        assertEquals(listOf("Plan 1", "Plan 2"), W.texts(small).filter { it.startsWith("Plan ") })
        assertTrue(W.texts(small).toString(), "+4 more" in W.texts(small))
        assertTrue(W.descriptions(small).toString(), W.descriptions(small).any { it.contains("+4 more") })
        assertTrue(W.intents(small).toString(), "emberbyte://plans" in W.intents(small))

        val tall = plans(W.data(plan = six.first(), allPlans = six), s4x4)         // 4 rows
        assertTrue(W.texts(tall).toString(), "+2 more" in W.texts(tall))
    }

    @Test fun all_plans_has_no_more_line_when_everything_fits() {
        val two = manyPlans(2)
        assertFalse(W.texts(plans(W.data(plan = two.first(), allPlans = two), s4x2)).any { it.endsWith(" more") })
        val four = manyPlans(4)
        assertFalse(W.texts(plans(W.data(plan = four.first(), allPlans = four), s4x4)).any { it.endsWith(" more") })
    }

    @Test fun all_plans_empty_and_blocked() {
        val none = W.texts(plans(W.data(plan = null, allPlans = emptyList())))
        assertTrue(none.toString(), "No plans yet" in none && "Set up" in none)
        assertTrue("Can't read usage" in W.texts(plans(W.data(permission = false))))
    }

    @Test fun plan_bar_width_is_clamped() {
        assertEquals(0f, planBarWidth(0f, 100.dp).value, 0.01f)
        assertEquals(3f, planBarWidth(0.001f, 100.dp).value, 0.01f)
        assertEquals(50f, planBarWidth(0.5f, 100.dp).value, 0.01f)
        assertEquals(100f, planBarWidth(7f, 100.dp).value, 0.01f)
        assertEquals(0f, planBarWidth(Float.NaN, 100.dp).value, 0.01f)
    }

    // ---- The family

    @Test fun every_declared_receiver_is_refreshed_by_update_all() {
        val intent = Intent("android.appwidget.action.APPWIDGET_UPDATE").setPackage(context.packageName)
        val receivers = context.packageManager.queryBroadcastReceivers(intent, 0)
            .map { it.activityInfo.name }
            .filter { it.startsWith("${context.packageName}.widget.") }
        assertEquals(receivers.toString(), 10, receivers.size)
        val declared = receivers.map { name ->
            (Class.forName(name).getDeclaredConstructor().newInstance() as GlanceAppWidgetReceiver).glanceAppWidget::class
        }.toSet()
        assertEquals(declared, WidgetUpdater.widgets().map { it::class }.toSet())
    }
}
