package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.ComponentName
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetManifestTest {
    @Test fun receivers_are_declared_and_exported() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pm = context.packageManager
        val intent = Intent("android.appwidget.action.APPWIDGET_UPDATE").setPackage(context.packageName)
        val receivers = pm.queryBroadcastReceivers(intent, 0)
        val names = receivers.map { it.activityInfo.name }
        assertTrue(names.contains("${context.packageName}.widget.TodayWidgetReceiver"))
        assertTrue(names.contains("${context.packageName}.widget.PlanWidgetReceiver"))
        assertTrue(names.contains("${context.packageName}.widget.HeroWidgetReceiver"))
        assertTrue(names.contains("${context.packageName}.widget.BentoWidgetReceiver"))
        assertTrue(names.contains("${context.packageName}.widget.DashboardWidgetReceiver"))

        val planReceiver = receivers.find { it.activityInfo.name == "${context.packageName}.widget.PlanWidgetReceiver" }
        assertTrue(planReceiver?.activityInfo?.exported == true)
        
        val heroReceiver = receivers.find { it.activityInfo.name == "${context.packageName}.widget.HeroWidgetReceiver" }
        assertTrue(heroReceiver?.activityInfo?.exported == true)

        val bentoReceiver = receivers.find { it.activityInfo.name == "${context.packageName}.widget.BentoWidgetReceiver" }
        assertTrue(bentoReceiver?.activityInfo?.exported == true)
    }

    @Test fun legacy_hero_provider_is_hidden_from_the_picker_but_still_declared() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val parser = context.resources.getXml(io.github.khaledbahaaeldin.emberbyte.R.xml.hero_widget_info)
        var features: String? = null
        var seen = emptyList<String>()
        while (parser.eventType != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == org.xmlpull.v1.XmlPullParser.START_TAG && parser.name == "appwidget-provider") {
                seen = (0 until parser.attributeCount).map { parser.getAttributeName(it) + "=" + parser.getAttributeValue(it) }
                for (i in 0 until parser.attributeCount) {
                    if (parser.getAttributeName(i) == "widgetFeatures") features = parser.getAttributeValue(i)
                }
            }
            parser.next()
        }
        assertTrue("widgetFeatures was $features, attrs=$seen", features?.contains("hide_from_picker") == true || ((features?.removePrefix("0x")?.toIntOrNull(16) ?: 0) and 2) != 0)
        // The receiver must stay declared: removing it would make already placed widgets disappear.
        val intent = Intent("android.appwidget.action.APPWIDGET_UPDATE").setPackage(context.packageName)
        val names = context.packageManager.queryBroadcastReceivers(intent, 0).map { it.activityInfo.name }
        assertTrue(names.contains("${context.packageName}.widget.HeroWidgetReceiver"))
    }

    @Test fun the_manifest_asks_to_see_the_three_settings_screens_the_app_opens_and_no_internet() {
        val manifest = listOf(java.io.File("src/main/AndroidManifest.xml"), java.io.File("app/src/main/AndroidManifest.xml"))
            .first { it.exists() }.readText()
        val queries = manifest.substringAfter("<queries>").substringBefore("</queries>")
        for (action in listOf(
            "android.settings.DATA_USAGE_SETTINGS",
            "android.settings.WIRELESS_SETTINGS",
            "android.settings.IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS",
        )) {
            assertTrue("queries must list $action", queries.contains("<action android:name=\"$action\" />"))
        }
        assertFalse(manifest.contains("android.permission.INTERNET"))
    }
}
