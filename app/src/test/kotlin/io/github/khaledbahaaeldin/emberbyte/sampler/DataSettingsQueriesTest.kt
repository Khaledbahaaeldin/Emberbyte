package io.github.khaledbahaaeldin.emberbyte.sampler

import org.robolectric.annotation.Config
import org.robolectric.RobolectricTestRunner
import org.junit.runner.RunWith
import android.content.Intent
import android.provider.Settings
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** With targetSdk 36, resolveActivity only sees what the manifest declares in <queries>. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DataSettingsQueriesTest {
    @Test
    fun manifest_declares_the_data_restriction_settings_page_in_queries() {
        val file = File("src/main/AndroidManifest.xml")
        assertTrue("AndroidManifest.xml should exist", file.exists())
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val queries = doc.getElementsByTagName("queries")
        assertTrue("manifest needs a <queries> block", queries.length > 0)
        val actions = doc.getElementsByTagName("action")
        val names = (0 until actions.length).map { actions.item(it).attributes.getNamedItem("android:name")?.nodeValue }
        assertTrue(
            "<queries> must list ${Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS}",
            names.contains("android.settings.IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS"),
        )
    }

    @Test
    fun the_app_info_page_is_the_fallback_intent() {
        val intent: Intent = DataSettingsIntent.appInfo("com.video")
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals("package:com.video", intent.dataString)
        assertTrue((intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
    }
}
