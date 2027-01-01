package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition

/** The ten widget background shapes (spec 8.3). Which ones a widget may use lives in [allowedShapes]. */
enum class WidgetShape { ROUNDED, COOKIE, SUNNY, SOFT_BURST, CLOVER, CIRCLE, LEAF, SCALLOPED, PILL, ARCH }

/** AUTO follows the phone's light/dark setting. */
enum class WidgetMode { AUTO, LIGHT, DARK }

/**
 * Per-widget-instance settings (spec 8.2), kept in Glance state so they die with the widget.
 *
 * [mode] is null until the user picks one: with the app theme that means "use the app's mode",
 * with a preset it means [WidgetMode.AUTO].
 */
data class WidgetConfig(
    val shape: WidgetShape = WidgetShape.ROUNDED,
    val themeId: String = APP_THEME,
    val mode: WidgetMode? = null,
) {
    fun writeTo(prefs: MutablePreferences) {
        prefs[KEY_SHAPE] = shape.name
        prefs[KEY_THEME] = themeId
        if (mode == null) prefs.remove(KEY_MODE) else prefs[KEY_MODE] = mode.name
    }

    companion object {
        /** "Same as app": follow the app's theme, wallpaper colours and AMOLED included. */
        const val APP_THEME = "app"

        private val KEY_SHAPE = stringPreferencesKey("shape")
        private val KEY_THEME = stringPreferencesKey("theme")
        private val KEY_MODE = stringPreferencesKey("mode")

        /** Missing or unknown values read as the defaults, so widgets placed before 1.1 keep working. */
        fun fromPreferences(prefs: Preferences): WidgetConfig = WidgetConfig(
            shape = prefs[KEY_SHAPE]?.let { n -> WidgetShape.values().firstOrNull { it.name == n } } ?: WidgetShape.ROUNDED,
            themeId = prefs[KEY_THEME] ?: APP_THEME,
            mode = prefs[KEY_MODE]?.let { n -> WidgetMode.values().firstOrNull { it.name == n } },
        )
    }
}

/** Reads and writes [WidgetConfig] in the Glance state of one widget instance. */
object WidgetConfigStore {
    suspend fun read(context: Context, id: GlanceId): WidgetConfig =
        WidgetConfig.fromPreferences(getAppWidgetState<Preferences>(context, PreferencesGlanceStateDefinition, id))

    suspend fun write(context: Context, id: GlanceId, config: WidgetConfig) {
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, id) { prefs ->
            val m = prefs.toMutablePreferences()
            config.writeTo(m)
            m
        }
    }
}
