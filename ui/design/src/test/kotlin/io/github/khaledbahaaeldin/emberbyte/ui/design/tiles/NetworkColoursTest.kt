package io.github.khaledbahaaeldin.emberbyte.ui.design.tiles

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.shapes.AppShape
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalEmberbytePalette
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalReduceMotion
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Wi-Fi is always the palette's primary colour and mobile its accent colour, on every screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class NetworkColoursTest {
    @get:Rule val rule = createComposeRule()

    private var primary = Color.Unspecified
    private var accent = Color.Unspecified

    private fun pixelOf(tag: String): Color {
        val image = rule.onNodeWithTag(tag, useUnmergedTree = true).captureToImage().toPixelMap()
        return image[image.width / 2, image.height / 2]
    }

    private fun assertClose(expected: Color, actual: Color, what: String) {
        assertEquals("$what red", expected.red, actual.red, 0.02f)
        assertEquals("$what green", expected.green, actual.green, 0.02f)
        assertEquals("$what blue", expected.blue, actual.blue, 0.02f)
    }

    @Test
    fun the_network_tile_draws_wifi_in_primary_and_mobile_in_accent() {
        rule.setContent {
            EmberbyteTheme(EmberbyteThemeSpec.Default) {
                val palette = LocalEmberbytePalette.current
                SideEffect { primary = palette.primary; accent = palette.accent }
                androidx.compose.runtime.CompositionLocalProvider(LocalReduceMotion provides true) {
                    Box(Modifier.width(360.dp)) {
                        NetworkBentoTile(mobileBytes = 1_000_000_000L, wifiBytes = 1_000_000_000L, units = ByteUnits.DECIMAL, playEntrance = false)
                    }
                }
            }
        }
        rule.waitForIdle()
        assertClose(primary, pixelOf("network_bar_wifi"), "Wi-Fi segment")
        assertClose(accent, pixelOf("network_bar_mobile"), "mobile segment")
    }

    @Test
    fun the_app_row_draws_wifi_in_primary_and_mobile_in_accent() {
        rule.setContent {
            EmberbyteTheme(EmberbyteThemeSpec.Default) {
                val palette = LocalEmberbytePalette.current
                SideEffect { primary = palette.primary; accent = palette.accent }
                Box(Modifier.width(360.dp)) {
                    AppRow(
                        icon = null, shape = AppShape.Cookie, label = "Chrome", bytes = 2_000_000_000L, fraction = 1f,
                        mobileBytes = 1_000_000_000L, wifiBytes = 1_000_000_000L, onClick = {}, units = ByteUnits.DECIMAL,
                    )
                }
            }
        }
        rule.waitForIdle()
        assertClose(primary, pixelOf("network_bar_wifi"), "Wi-Fi segment")
        assertClose(accent, pixelOf("network_bar_mobile"), "mobile segment")
    }
}
