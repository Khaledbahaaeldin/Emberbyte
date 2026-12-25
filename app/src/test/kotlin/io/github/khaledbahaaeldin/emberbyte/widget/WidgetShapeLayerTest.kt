package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetShapeLayerTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun the_outline_progress_bitmap_never_exceeds_360px_on_its_long_side() {
        for (size in listOf(DpSize(110.dp, 110.dp), DpSize(180.dp, 180.dp), DpSize(300.dp, 120.dp))) {
            val bmp = WidgetShapes.outlineProgress(context, WidgetShape.COOKIE, size, 0.6f, 0xFF444444.toInt(), 0xFFFF8800.toInt())
            assertTrue("$size -> ${bmp.width}x${bmp.height}", maxOf(bmp.width, bmp.height) <= 360)
        }
    }

    @Test fun the_outline_keeps_the_proportions_of_the_cell() {
        val bmp = WidgetShapes.outlineProgress(context, WidgetShape.CIRCLE, DpSize(200.dp, 100.dp), 0.5f, 0, -1)
        assertEquals(2.0, bmp.width.toDouble() / bmp.height, 0.05)
    }

    @Test fun progress_changes_the_pixels_and_zero_progress_draws_only_the_track() {
        val track = 0xFF222222.toInt(); val prog = 0xFFFFFFFF.toInt()
        val none = WidgetShapes.outlineProgress(context, WidgetShape.CIRCLE, DpSize(110.dp, 110.dp), 0f, track, prog)
        val half = WidgetShapes.outlineProgress(context, WidgetShape.CIRCLE, DpSize(110.dp, 110.dp), 0.5f, track, prog)
        fun count(b: Bitmap, c: Int): Int { var n = 0; for (x in 0 until b.width) for (y in 0 until b.height) if (b.getPixel(x, y) == c) n++; return n }
        assertEquals(0, count(none, prog))
        assertTrue(count(half, prog) > 200)
        assertNotEquals(count(none, track), 0)
    }

    @Test fun a_nan_or_out_of_range_fraction_does_not_crash() {
        WidgetShapes.outlineProgress(context, WidgetShape.LEAF, DpSize(110.dp, 110.dp), Float.NaN, 0, -1)
        WidgetShapes.outlineProgress(context, WidgetShape.PILL, DpSize(110.dp, 110.dp), 7f, 0, -1)
    }

    @Test fun the_scalloped_mask_is_one_byte_a_pixel_and_drawn_at_most_1_5x_density() {
        val size = DpSize(260.dp, 260.dp)
        val mask = WidgetShapes.scallopedMask(context, size)
        assertEquals(Bitmap.Config.ALPHA_8, mask.config)
        assertEquals(390, mask.width)   // 260dp * 1.5, not * 3
        assertEquals(390, mask.height)
        assertEquals(390 * 390, mask.allocationByteCount)
    }

    @Test fun the_scalloped_mask_is_opaque_inside_and_clear_in_the_corner() {
        val mask = WidgetShapes.scallopedMask(context, DpSize(200.dp, 100.dp))
        assertTrue(android.graphics.Color.alpha(mask.getPixel(mask.width / 2, mask.height / 2)) > 200)
        assertEquals(0, android.graphics.Color.alpha(mask.getPixel(0, 0)))
    }

    @Test fun the_centred_vector_drawables_match_the_polygons_they_are_generated_from() {
        val names = mapOf(
            WidgetShape.COOKIE to "cookie", WidgetShape.SUNNY to "sunny", WidgetShape.SOFT_BURST to "softburst",
            WidgetShape.CLOVER to "clover", WidgetShape.CIRCLE to "circle",
        )
        for ((shape, name) in names) {
            val xml = File("src/main/res/drawable/widget_shape_$name.xml").readText()
            assertTrue("$name drifted from polygonFor($shape)", xml.contains(svgPath(polygonFor(shape)!!)))
        }
    }

    @Test fun every_shape_has_a_drawable_and_an_outline_path() {
        for (shape in WidgetShape.values()) {
            assertNotEquals(0, shapeDrawable(shape))
            assertTrue(!WidgetShapes.outlinePath(shape, 100f, 100f).isEmpty)
        }
    }
}
