package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.EmittableImage
import androidx.glance.Emittable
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
 * A saved Dark mode and shape must show on Android 10 and 11 while the phone itself is in day mode
 * (device finding: Android 10, saved shape=SUNNY mode=DARK, widget stayed light and rounded).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 30], qualifiers = "notnight")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetSavedModeOldSdkTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val settings = FakeSettingsRepository()

    @Before fun setUp() {
        settings.let { WidgetTheme.settingsProvider = { _ -> it } }
        runBlocking { settings.update { it.copy(themeId = "dusk", themeMode = ThemeMode.SYSTEM, amoledBlack = false, useWallpaperColors = false) } }
    }
    @After fun tearDown() { WidgetTheme.settingsProvider = null }

    private fun images(root: Emittable) = W.images(root)

    @Test fun a_saved_dark_sunny_allowance_draws_the_sunny_shape_in_the_dark_surface_colour() = runBlocking {
        val config = WidgetConfig(WidgetShape.SUNNY, WidgetConfig.APP_THEME, WidgetMode.DARK)
        val palettes = WidgetTheme.resolvePalettes(context, config)
        val size = DpSize(110.dp, 110.dp)
        val root = renderGlanceTree(context, size) {
            AllowanceLayout(W.data(allowance = 2_000_000_000L), palettes, config, ImageBudget(), size)
        }
        val shape = images(root).first()
        val provider = shape.provider.toString()
        assertTrue(provider, provider.contains(shapeDrawable(WidgetShape.SUNNY).toString()))
        val tint = (shape.colorFilterParams as androidx.glance.TintColorFilterParams).colorProvider
        assertEquals(ThemePresets.first { it.id == "dusk" }.dark.surface.let { androidx.compose.ui.graphics.Color(it.value) }, tint.getColor(context))
    }

    @Test fun the_sunny_shape_is_allowed_on_the_2x2_allowance() {
        assertTrue(WidgetShape.SUNNY in allowedShapes(WidgetKind.ALLOWANCE, DpSize(110.dp, 110.dp)))
        assertEquals(WidgetShape.SUNNY, effectiveShape(WidgetKind.ALLOWANCE, DpSize(110.dp, 110.dp), WidgetShape.SUNNY))
    }
}
