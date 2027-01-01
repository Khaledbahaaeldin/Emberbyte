package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.Preferences
import androidx.glance.LocalState
import androidx.test.core.app.ApplicationProvider
import io.github.khaledbahaaeldin.emberbyte.data.ThemeMode
import io.github.khaledbahaaeldin.emberbyte.data.fake.FakeSettingsRepository
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.ThemePresets
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Glance keeps one session per widget alive, and `provideGlance` runs once in it: a config read there is
 * the config from when the session started. The widget must draw the config in the Glance state, which
 * Glance re-reads on every update, so a Save that arrives while a session is alive is not ignored.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 30], qualifiers = "notnight")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetAppearanceTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val settings = FakeSettingsRepository()
    private val size = DpSize(110.dp, 110.dp)
    private val dusk = ThemePresets.first { it.id == "dusk" }

    @Before fun setUp() {
        WidgetTheme.settingsProvider = { _ -> settings }
        runBlocking { settings.update { it.copy(themeId = "dusk", themeMode = ThemeMode.SYSTEM, amoledBlack = false, useWallpaperColors = false) } }
    }
    @After fun tearDown() { WidgetTheme.settingsProvider = null }

    private fun stateOf(config: WidgetConfig): Preferences = mutablePreferencesOf().also { config.writeTo(it) }

    private fun render(state: Preferences?, readAtStart: WidgetConfig) = runBlocking {
        val palettes = WidgetTheme.resolvePalettes(context, readAtStart)
        renderGlanceTree(context, size) {
            CompositionLocalProvider(LocalState provides state) {
                WithAppearance(readAtStart, palettes) { config, p ->
                    AllowanceLayout(W.data(allowance = 2_000_000_000L), p, config, ImageBudget(), size)
                }
            }
        }
    }

    @Test fun the_state_saved_after_the_session_started_wins_over_the_config_read_at_the_start() {
        val saved = WidgetConfig(WidgetShape.SUNNY, WidgetConfig.APP_THEME, WidgetMode.DARK)
        val shape = W.images(render(stateOf(saved), readAtStart = WidgetConfig())).first()
        assertTrue(shape.provider.toString(), shape.provider.toString().contains(shapeDrawable(WidgetShape.SUNNY).toString()))
        val tint = (shape.colorFilterParams as androidx.glance.TintColorFilterParams).colorProvider
        assertEquals(androidx.compose.ui.graphics.Color(dusk.dark.surface.value), tint.getColor(context))
    }

    @Test fun without_any_state_the_config_read_at_the_start_is_used() {
        val start = WidgetConfig(WidgetShape.CLOVER, WidgetConfig.APP_THEME, WidgetMode.LIGHT)
        val shape = W.images(render(null, readAtStart = start)).first()
        assertTrue(shape.provider.toString().contains(shapeDrawable(WidgetShape.CLOVER).toString()))
    }

    @Test fun a_state_that_changes_after_the_first_frame_switches_shape_and_palette_in_the_same_session() {
        val initial = WidgetConfig()
        val saved = WidgetConfig(WidgetShape.SUNNY, WidgetConfig.APP_THEME, WidgetMode.DARK)
        var state by mutableStateOf<Preferences>(stateOf(initial))
        val tree = runBlocking {
            val palettes = WidgetTheme.resolvePalettes(context, initial)
            renderGlanceTree(context, size, afterFirstSettle = { state = stateOf(saved) }) {
                CompositionLocalProvider(LocalState provides state) {
                    WithAppearance(initial, palettes) { config, p ->
                        AllowanceLayout(W.data(allowance = 2_000_000_000L), p, config, ImageBudget(), size)
                    }
                }
            }
        }
        val shape = W.images(tree).first()
        assertTrue(shape.provider.toString(), shape.provider.toString().contains(shapeDrawable(WidgetShape.SUNNY).toString()))
        val tint = (shape.colorFilterParams as androidx.glance.TintColorFilterParams).colorProvider
        assertEquals(androidx.compose.ui.graphics.Color(dusk.dark.surface.value), tint.getColor(context))
    }
}
