package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.khaledbahaaeldin.emberbyte.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** The launcher picker: nine entries, each with a name, a one-line description and a theme-aware static preview. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetPickerTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private class Entry(val receiver: String, val xml: Int, val label: Int)

    private val entries = listOf(
        Entry("TodayWidgetReceiver", R.xml.today_widget_info, R.string.widget_hero_label),
        Entry("PlanWidgetReceiver", R.xml.plan_widget_info, R.string.widget_plan_label),
        Entry("BentoWidgetReceiver", R.xml.bento_widget_info, R.string.w_label_overview),
        Entry("DashboardWidgetReceiver", R.xml.dashboard_widget_info, R.string.widget_dashboard_label),
        Entry("AllowanceWidgetReceiver", R.xml.allowance_widget_info, R.string.w_label_allowance),
        Entry("DataBarWidgetReceiver", R.xml.data_bar_widget_info, R.string.w_label_data_bar),
        Entry("WeekWidgetReceiver", R.xml.week_widget_info, R.string.w_label_week),
        Entry("TopAppsWidgetReceiver", R.xml.top_apps_widget_info, R.string.w_label_top_apps),
        Entry("PlansWidgetReceiver", R.xml.plans_widget_info, R.string.w_label_all_plans),
    )

    private fun attr(resId: Int, name: String): String? {
        val p = context.resources.getXml(resId)
        while (p.eventType != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (p.eventType == org.xmlpull.v1.XmlPullParser.START_TAG && p.name == "appwidget-provider") {
                return p.getAttributeValue("http://schemas.android.com/apk/res/android", name)
            }
            p.next()
        }
        return null
    }

    @Test fun the_picker_shows_nine_entries_with_a_different_name_each() {
        val names = entries.map { context.getString(it.label) }
        assertEquals(9, names.size)
        assertEquals("duplicate names: $names", 9, names.toSet().size)
        assertEquals(1, names.count { it == "Today" })
    }

    @Test fun every_entry_has_a_one_line_description_and_they_all_differ() {
        val descriptions = entries.map { context.getString(attr(it.xml, "description")!!.removePrefix("@").toInt()) }
        for (d in descriptions) {
            assertTrue(d, d.isNotBlank())
            assertFalse("one line: $d", d.contains('\n'))
            assertTrue("short enough for a picker: $d", d.length <= 90)
        }
        assertEquals(descriptions.toString(), 9, descriptions.toSet().size)
    }

    @Test fun every_entry_is_wired_to_its_receiver_in_the_manifest_and_only_the_legacy_hero_is_hidden() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        for (e in entries) {
            assertTrue(e.receiver, manifest.contains(".widget.${e.receiver}"))
        }
        // The Hero receiver stays declared so placed 1.0.x widgets keep working, but never appears in the picker.
        assertTrue(manifest.contains(".widget.HeroWidgetReceiver"))
        val hero = File("src/main/res/xml-v31/hero_widget_info.xml").readText()
        assertTrue(hero.contains("hide_from_picker"))
        for (e in entries) {
            val name = context.resources.getResourceEntryName(e.xml).replace("_widget_info", "")
            assertFalse(name, File("src/main/res/xml-v31/${name}_widget_info.xml").readText().contains("hide_from_picker"))
        }
    }

    @Test fun every_entry_has_a_preview_layout_that_exists() {
        for (e in entries) {
            val id = context.resources.getAttrPreview(e.xml)
            assertNotEquals("${e.receiver} has no previewLayout", 0, id)
            assertEquals("layout", context.resources.getResourceTypeName(id))
        }
    }

    private fun android.content.res.Resources.getAttrPreview(xml: Int): Int {
        val p = getXml(xml)
        while (p.eventType != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (p.eventType == org.xmlpull.v1.XmlPullParser.START_TAG && p.name == "appwidget-provider") {
                return p.getAttributeResourceValue("http://schemas.android.com/apk/res/android", "previewLayout", 0)
            }
            p.next()
        }
        return 0
    }

    @Test fun previews_take_their_colours_from_theme_resources_not_fixed_values() {
        for (f in File("src/main/res/layout").listFiles { x -> x.name.startsWith("widget_preview_") }!!) {
            val text = f.readText()
            assertFalse("${f.name} has a fixed colour", Regex("""(textColor|background)="#""").containsMatchIn(text))
        }
        val bg = File("src/main/res/drawable/widget_preview_today_bg.xml").readText()
        assertFalse("preview background has a fixed colour", bg.contains("#"))
    }

    @Test @Config(sdk = [34], qualifiers = "night")
    fun the_preview_palette_is_dark_at_night() {
        assertTrue(luma(context.getColor(R.color.w_pv_bg)) < 0.3)
        assertTrue(luma(context.getColor(R.color.w_pv_text)) > 0.7)
    }

    @Test @Config(sdk = [34], qualifiers = "notnight")
    fun the_preview_palette_is_light_by_day() {
        assertTrue(luma(context.getColor(R.color.w_pv_bg)) > 0.7)
        assertTrue(luma(context.getColor(R.color.w_pv_text)) < 0.3)
    }

    private fun luma(c: Int): Double =
        (0.2126 * android.graphics.Color.red(c) + 0.7152 * android.graphics.Color.green(c) + 0.0722 * android.graphics.Color.blue(c)) / 255.0
}
