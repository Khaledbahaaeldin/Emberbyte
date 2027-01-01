package io.github.khaledbahaaeldin.emberbyte.widget

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetConfigTest {

    @Test
    fun defaults_are_rounded_app_theme_and_no_mode_override() {
        val c = WidgetConfig()
        assertEquals(WidgetShape.ROUNDED, c.shape)
        assertEquals(WidgetConfig.APP_THEME, c.themeId)
        assertNull(c.mode)
    }

    @Test
    fun an_empty_state_reads_as_the_defaults_so_placed_1_0_3_widgets_keep_working() {
        assertEquals(WidgetConfig(), WidgetConfig.fromPreferences(mutablePreferencesOf()))
    }

    @Test
    fun writes_and_reads_back_every_field() {
        val prefs = mutablePreferencesOf()
        val c = WidgetConfig(WidgetShape.CLOVER, "nord", WidgetMode.DARK)
        c.writeTo(prefs)
        assertEquals(c, WidgetConfig.fromPreferences(prefs))
    }

    @Test
    fun every_shape_and_mode_survives_a_round_trip() {
        for (shape in WidgetShape.values()) for (mode in listOf(null) + WidgetMode.values()) {
            val prefs = mutablePreferencesOf()
            val c = WidgetConfig(shape, "dusk", mode)
            c.writeTo(prefs)
            assertEquals(c, WidgetConfig.fromPreferences(prefs))
        }
    }

    @Test
    fun a_stored_mode_of_null_clears_an_earlier_override() {
        val prefs = mutablePreferencesOf()
        WidgetConfig(mode = WidgetMode.LIGHT).writeTo(prefs)
        WidgetConfig(mode = null).writeTo(prefs)
        assertNull(WidgetConfig.fromPreferences(prefs).mode)
    }

    @Test
    fun unknown_stored_values_fall_back_to_the_defaults() {
        val prefs: Preferences = mutablePreferencesOf(
            stringPreferencesKey("shape") to "HEXAGON",
            stringPreferencesKey("mode") to "SEPIA",
        )
        val c = WidgetConfig.fromPreferences(prefs)
        assertEquals(WidgetShape.ROUNDED, c.shape)
        assertNull(c.mode)
    }

    @Test
    fun the_ten_shapes_of_the_spec_exist() {
        assertEquals(
            listOf("ROUNDED", "COOKIE", "SUNNY", "SOFT_BURST", "CLOVER", "CIRCLE", "LEAF", "SCALLOPED", "PILL", "ARCH"),
            WidgetShape.values().map { it.name },
        )
    }
}
