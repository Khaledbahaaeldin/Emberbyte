package io.github.khaledbahaaeldin.emberbyte.widget

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.datastore.preferences.core.Preferences
import androidx.glance.LocalContext
import androidx.glance.LocalState

/**
 * Gives [content] the config and palettes to draw with, read from the widget's Glance state.
 *
 * Glance keeps one session per widget and runs `provideGlance` once in it, so a config read there is the
 * one from when the session started. A Save from the settings screen that arrives while that session is
 * alive only changes the state, which Glance hands to the composition again on every update. Reading the
 * config here, not in `provideGlance`, is what makes that Save show (device finding, Android 10: saved
 * Sunny and Dark, the widget stayed light and rounded).
 *
 * [initialConfig] and [initialPalettes] are what the widget read before it started composing: they draw the
 * first frame, and are used when the state is not provided. While palettes for a changed config are being
 * resolved the previous, matching pair stays on screen, so no frame mixes the new shape with old colours.
 */
@Composable
internal fun WithAppearance(
    initialConfig: WidgetConfig,
    initialPalettes: WidgetPalettes,
    content: @Composable (WidgetConfig, WidgetPalettes) -> Unit,
) {
    val context = LocalContext.current
    val config = (LocalState.current as? Preferences)?.let(WidgetConfig::fromPreferences) ?: initialConfig
    // First frame: the palettes last resolved for this config, if any, so a changed config does not flash the old look.
    val first = when (config) {
        initialConfig -> initialConfig to initialPalettes
        else -> AppearanceCache.get(config)?.let { config to it } ?: (initialConfig to initialPalettes)
    }
    val drawn by produceState(first, config) {
        val palettes = if (config == initialConfig) initialPalettes else WidgetTheme.resolvePalettes(context, config)
        AppearanceCache.put(config, palettes)
        value = config to palettes
    }
    content(drawn.first, drawn.second)
}

/** Palettes last resolved per config in this process, used only to draw a frame sooner; always re-resolved after. */
private object AppearanceCache {
    private const val LIMIT = 16
    private val entries = object : LinkedHashMap<WidgetConfig, WidgetPalettes>(LIMIT, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<WidgetConfig, WidgetPalettes>?) = size > LIMIT
    }
    @Synchronized fun get(config: WidgetConfig): WidgetPalettes? = entries[config]
    @Synchronized fun put(config: WidgetConfig, palettes: WidgetPalettes) { entries[config] = palettes }
}
