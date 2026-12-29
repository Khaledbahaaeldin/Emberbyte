package io.github.khaledbahaaeldin.emberbyte.ui.design.progress

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalReduceMotion
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class WavyBarRtlTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun a_quarter_full_bar_fills_from_the_right_in_rtl() {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalReduceMotion provides true) {
                EmberbyteTheme(EmberbyteThemeSpec.Default) {
                    CompositionLocalProvider(LocalReduceMotion provides true) {
                        WavyBar(fraction = 0.25f, color = Color.Red, modifier = Modifier.width(200.dp).testTag("bar"))
                    }
                }
            }
        }
        val pixels = rule.onNodeWithTag("bar").captureToImage().toPixelMap()
        fun redIn(columns: IntRange) = columns.any { x ->
            (0 until pixels.height).any { y -> pixels[x, y].let { it.red > 0.9f && it.green < 0.1f && it.blue < 0.1f } }
        }
        val quarter = pixels.width / 4
        assertTrue("no fill at the right edge", redIn(pixels.width - quarter until pixels.width))
        assertTrue("fill starts from the left", !redIn(0 until quarter))
    }
}
