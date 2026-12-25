package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.khaledbahaaeldin.emberbyte.data.AppPreferences
import io.github.khaledbahaaeldin.emberbyte.data.ThemeMode
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.ThemePresets
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.compose.ui.graphics.Color
import io.github.khaledbahaaeldin.emberbyte.data.fake.FakeSettingsRepository
import org.junit.After
import org.junit.Before

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetThemeTest {

    private lateinit var fakeSettings: FakeSettingsRepository

    @Before
    fun setUp() {
        fakeSettings = FakeSettingsRepository()
        WidgetTheme.settingsProvider = { fakeSettings }
    }

    @After
    fun tearDown() {
        WidgetTheme.settingsProvider = null
    }

    private fun preset(id: String) = ThemePresets.first { it.id == id }

    @Test
    fun resolve_follows_theme_id_and_mode() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        fakeSettings.update {
            it.copy(
                themeId = "rosepine",
                themeMode = ThemeMode.LIGHT,
                amoledBlack = false,
                useWallpaperColors = false,
            )
        }

        val palette = WidgetTheme.resolve(context)
        val expected = preset("rosepine").light
        assertEquals(expected.primary, palette.primary)
        assertEquals(expected.background, palette.background)
    }

    @Test
    fun system_mode_follows_night_mode() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        fakeSettings.update {
            it.copy(
                themeId = "nord",
                themeMode = ThemeMode.SYSTEM,
                amoledBlack = false,
                useWallpaperColors = false,
            )
        }

        // Under Robolectric default night mode is not dark (or standard light mode)
        val lightConfig = context.resources.configuration
        lightConfig.uiMode = (lightConfig.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or
            android.content.res.Configuration.UI_MODE_NIGHT_NO
        val lightContext = context.createConfigurationContext(lightConfig)

        val paletteLight = WidgetTheme.resolve(lightContext)
        val expectedLight = preset("nord").light
        assertEquals(expectedLight.primary, paletteLight.primary)

        val darkConfig = context.resources.configuration
        darkConfig.uiMode = (darkConfig.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val darkContext = context.createConfigurationContext(darkConfig)

        val paletteDark = WidgetTheme.resolve(darkContext)
        val expectedDark = preset("nord").dark
        assertEquals(expectedDark.primary, paletteDark.primary)
    }

    @Test
    fun amoled_makes_the_background_black_in_dark_only() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        fakeSettings.update {
            it.copy(
                themeId = "dusk",
                themeMode = ThemeMode.DARK,
                amoledBlack = true,
                useWallpaperColors = false,
            )
        }

        val darkPalette = WidgetTheme.resolve(context)
        assertEquals(Color.Black, darkPalette.background)
        assertEquals(Color.Black, darkPalette.surface)

        fakeSettings.update {
            it.copy(
                themeId = "dusk",
                themeMode = ThemeMode.LIGHT,
                amoledBlack = true,
                useWallpaperColors = false,
            )
        }

        val lightPalette = WidgetTheme.resolve(context)
        val expectedLight = preset("dusk").light
        assertNotEquals(Color.Black, lightPalette.background)
        assertEquals(expectedLight.background, lightPalette.background)
    }

    @Test
    @Config(sdk = [30])
    fun wallpaper_colours_ignored_below_sdk_31() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        fakeSettings.update {
            it.copy(
                themeId = "catppuccin",
                themeMode = ThemeMode.DARK,
                amoledBlack = false,
                useWallpaperColors = true,
            )
        }

        val palette = WidgetTheme.resolve(context)
        val expectedCatppuccin = preset("catppuccin").dark
        assertEquals(expectedCatppuccin.primary, palette.primary)
    }

    private fun nightContext(night: Boolean): Context {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val cfg = android.content.res.Configuration(base.resources.configuration)
        cfg.uiMode = (cfg.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or
            (if (night) android.content.res.Configuration.UI_MODE_NIGHT_YES else android.content.res.Configuration.UI_MODE_NIGHT_NO)
        return base.createConfigurationContext(cfg)
    }

    @Test
    fun a_chosen_preset_beats_the_app_theme_and_ignores_wallpaper_colours() = runBlocking {
        val context = nightContext(false)
        fakeSettings.update {
            it.copy(themeId = "dusk", themeMode = ThemeMode.DARK, amoledBlack = false, useWallpaperColors = true)
        }
        val palette = WidgetTheme.resolve(context, WidgetConfig(themeId = "nord", mode = WidgetMode.LIGHT))
        assertEquals(preset("nord").light.primary, palette.primary)
        assertEquals(preset("nord").light.background, palette.background)
    }

    @Test
    fun a_preset_without_a_mode_is_auto_and_ignores_the_apps_mode() = runBlocking {
        fakeSettings.update { it.copy(themeId = "dusk", themeMode = ThemeMode.LIGHT, amoledBlack = false) }
        val cfg = WidgetConfig(themeId = "nord")
        assertEquals(preset("nord").dark.primary, WidgetTheme.resolve(nightContext(true), cfg).primary)
        assertEquals(preset("nord").light.primary, WidgetTheme.resolve(nightContext(false), cfg).primary)
    }

    @Test
    fun the_app_theme_without_a_mode_keeps_the_apps_mode() = runBlocking {
        fakeSettings.update { it.copy(themeId = "dusk", themeMode = ThemeMode.LIGHT, amoledBlack = false, useWallpaperColors = false) }
        val palette = WidgetTheme.resolve(nightContext(true), WidgetConfig())
        assertEquals(preset("dusk").light.primary, palette.primary)
    }

    @Test
    fun an_explicit_mode_beats_the_apps_mode_on_the_app_theme() = runBlocking {
        fakeSettings.update { it.copy(themeId = "dusk", themeMode = ThemeMode.LIGHT, amoledBlack = false, useWallpaperColors = false) }
        val palette = WidgetTheme.resolve(nightContext(false), WidgetConfig(mode = WidgetMode.DARK))
        assertEquals(preset("dusk").dark.primary, palette.primary)
    }

    @Test
    fun amoled_still_applies_to_a_preset_in_dark_but_not_in_light() = runBlocking {
        fakeSettings.update { it.copy(themeId = "dusk", amoledBlack = true, useWallpaperColors = false) }
        val dark = WidgetTheme.resolve(nightContext(false), WidgetConfig(themeId = "nord", mode = WidgetMode.DARK))
        assertEquals(Color.Black, dark.background)
        val light = WidgetTheme.resolve(nightContext(false), WidgetConfig(themeId = "nord", mode = WidgetMode.LIGHT))
        assertEquals(preset("nord").light.background, light.background)
    }

    @Test
    fun auto_mode_gives_a_day_and_a_night_palette_that_differ() = runBlocking {
        fakeSettings.update { it.copy(themeId = "dusk", themeMode = ThemeMode.SYSTEM, amoledBlack = false, useWallpaperColors = false) }
        val p = WidgetTheme.resolvePalettes(nightContext(false), WidgetConfig())
        assertEquals(preset("dusk").light.surface, p.day.surface)
        assertEquals(preset("dusk").dark.surface, p.night.surface)
        assertNotEquals(p.day.surface, p.night.surface)
    }

    @Test
    fun a_fixed_mode_gives_the_same_palette_for_day_and_night() = runBlocking {
        fakeSettings.update { it.copy(themeId = "dusk", amoledBlack = false, useWallpaperColors = false) }
        val p = WidgetTheme.resolvePalettes(nightContext(false), WidgetConfig(mode = WidgetMode.LIGHT))
        assertEquals(p.day, p.night)
    }

    private fun resolvedSurface(night: Boolean): Color = runBlocking {
        fakeSettings.update { it.copy(themeId = "dusk", themeMode = ThemeMode.SYSTEM, amoledBlack = false, useWallpaperColors = false) }
        val context = nightContext(night)
        val provider = WidgetTheme.resolvePalettes(context, WidgetConfig()).colour { it.surface }
        provider.getColor(context)
    }

    @Test
    @Config(sdk = [34], qualifiers = "night")
    fun the_day_night_colour_resolves_to_the_night_colour_under_the_night_qualifier() {
        assertEquals(preset("dusk").dark.surface, resolvedSurface(night = true))
    }

    @Test
    @Config(sdk = [34], qualifiers = "notnight")
    fun the_day_night_colour_resolves_to_the_day_colour_under_the_notnight_qualifier() {
        assertEquals(preset("dusk").light.surface, resolvedSurface(night = false))
    }
}
