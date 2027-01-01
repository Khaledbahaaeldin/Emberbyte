package io.github.khaledbahaaeldin.emberbyte.ui.design.number

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Real pixels (native graphics): the unit node's semantics are cleared and bounds are clamped, so neither can show whether the
 * text was cut with an ellipsis or just clipped mid-letter. Clipped text leaves ink in the very last columns; an ellipsis
 * ends before the edge.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MorphingNumberEllipsisTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun a_long_unit_ends_in_an_ellipsis_so_the_last_columns_of_a_narrow_tile_carry_no_ink() {
        rule.setContent {
            EmberbyteTheme(EmberbyteThemeSpec.Default) {
                Box(Modifier.width(160.dp)) {
                    MorphingNumber(value = "123.4", unit = "M".repeat(200), animate = false)
                }
            }
        }
        val bitmap = rule.onNodeWithTag("morphing_unit", useUnmergedTree = true).captureToImage().asAndroidBitmap()
        val pixels = IntArray(bitmap.width * bitmap.height).also { bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height) }
        val background = pixels.groupBy { it }.maxByOrNull { it.value.size }!!.key
        val inkInColumn = IntArray(bitmap.width) { x -> (0 until bitmap.height).count { y -> pixels[y * bitmap.width + x] != background } }

        assertTrue("the unit has some ink at all (width ${bitmap.width})", inkInColumn.sum() > 0)
        val edge = inkInColumn.takeLast(4)
        assertEquals("ink in the 4 rightmost columns: $edge", 0, edge.sum())
    }
}
