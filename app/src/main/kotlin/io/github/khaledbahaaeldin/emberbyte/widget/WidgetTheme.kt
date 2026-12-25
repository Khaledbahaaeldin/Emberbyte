package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import androidx.annotation.VisibleForTesting
import io.github.khaledbahaaeldin.emberbyte.EmberbyteApplication
import io.github.khaledbahaaeldin.emberbyte.data.AppPreferences
import io.github.khaledbahaaeldin.emberbyte.data.SettingsRepository
import io.github.khaledbahaaeldin.emberbyte.data.ThemeMode
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.EmberbytePalette
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.ThemePresets
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.fromDynamic
import kotlinx.coroutines.flow.first

/**
 * The palette a widget draws with in light (day) and dark (night) phone mode.
 *
 * When [day] equals [night] the widget has a fixed mode and [colour] gives a plain colour.
 * Otherwise [colour] gives a day/night [GlanceColorProvider], which Android 12+ resolves from
 * resources, so the widget follows the phone without a redraw (spec 8.5, finding T1-06).
 */
data class WidgetPalettes(val day: EmberbytePalette, val night: EmberbytePalette) {
    val isFixed: Boolean get() = day == night

    fun colour(select: (EmberbytePalette) -> Color): GlanceColorProvider {
        val d = select(day)
        val n = select(night)
        return if (d == n) androidx.glance.unit.ColorProvider(d) else ColorProvider(day = d, night = n)
    }

    /** The palette for the phone mode of [context]: what bitmaps are drawn with. */
    fun forContext(context: Context): EmberbytePalette {
        val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        return if (night) this.night else day
    }
}

/**
 * Resolves the palette for Glance app widgets (Contract 13.7, spec 8.2).
 *
 * "Same as app" ([WidgetConfig.APP_THEME]) follows the app's theme, wallpaper colours (API 31+) and mode.
 * A chosen preset ignores wallpaper colours. AMOLED black applies in dark either way.
 */
object WidgetTheme {
    @VisibleForTesting
    internal var settingsProvider: ((Context) -> SettingsRepository)? = null

    suspend fun resolve(context: Context, config: WidgetConfig = WidgetConfig()): EmberbytePalette =
        resolvePalettes(context, config).forContext(context)

    suspend fun resolvePalettes(context: Context, config: WidgetConfig = WidgetConfig()): WidgetPalettes {
        val settingsRepo = settingsProvider?.invoke(context)
            ?: (context.applicationContext as? EmberbyteApplication)?.graph?.settings
            ?: AppPreferences.create(context).settings
        val settings = settingsRepo.observe().first()
        val followApp = config.themeId == WidgetConfig.APP_THEME

        val themeMode = when (config.mode) {
            WidgetMode.AUTO -> ThemeMode.SYSTEM
            WidgetMode.LIGHT -> ThemeMode.LIGHT
            WidgetMode.DARK -> ThemeMode.DARK
            null -> if (followApp) settings.themeMode else ThemeMode.SYSTEM
        }
        val presetId = if (followApp) settings.themeId else config.themeId
        val wallpaper = followApp && settings.useWallpaperColors && Build.VERSION.SDK_INT >= 31

        fun paletteFor(dark: Boolean): EmberbytePalette {
            val base = if (wallpaper) {
                val scheme: ColorScheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                EmberbytePalette.fromDynamic(scheme)
            } else {
                val preset = ThemePresets.firstOrNull { it.id == presetId } ?: ThemePresets.first { it.id == "dusk" }
                if (dark) preset.dark else preset.light
            }
            return if (dark && settings.amoledBlack) base.copy(background = Color.Black, surface = Color.Black) else base
        }

        return when (themeMode) {
            ThemeMode.SYSTEM -> WidgetPalettes(paletteFor(false), paletteFor(true))
            ThemeMode.LIGHT -> paletteFor(false).let { WidgetPalettes(it, it) }
            ThemeMode.DARK -> paletteFor(true).let { WidgetPalettes(it, it) }
        }
    }
}
