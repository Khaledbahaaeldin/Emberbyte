package io.github.khaledbahaaeldin.emberbyte.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.widget.WidgetShape.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetShapesTest {
    private val twoByTwo = DpSize(110.dp, 110.dp)
    private val twoByOne = DpSize(110.dp, 60.dp)
    private val fourByTwo = DpSize(250.dp, 110.dp)
    private val expressive = setOf(ROUNDED, COOKIE, SUNNY, SOFT_BURST, CLOVER, CIRCLE, LEAF)

    @Test fun today_2x2_gets_the_seven_expressive_shapes() {
        assertEquals(expressive, allowedShapes(WidgetKind.TODAY, twoByTwo).toSet())
    }

    @Test fun plan_and_allowance_get_the_seven_expressive_shapes() {
        assertEquals(expressive, allowedShapes(WidgetKind.PLAN, twoByTwo).toSet())
        assertEquals(expressive, allowedShapes(WidgetKind.ALLOWANCE, twoByTwo).toSet())
    }

    @Test fun today_2x1_and_the_data_bar_get_rounded_and_pill_only() {
        assertEquals(setOf(ROUNDED, PILL), allowedShapes(WidgetKind.TODAY, twoByOne).toSet())
        assertEquals(setOf(ROUNDED, PILL), allowedShapes(WidgetKind.DATA_BAR, DpSize(250.dp, 60.dp)).toSet())
    }

    @Test fun today_4x2_gets_pill_only_up_to_130dp_high() {
        val shortWide = allowedShapes(WidgetKind.TODAY, DpSize(250.dp, 130.dp)).toSet()
        assertEquals(setOf(ROUNDED, SCALLOPED, LEAF, PILL, ARCH), shortWide)
        val tallWide = allowedShapes(WidgetKind.TODAY, DpSize(250.dp, 131.dp)).toSet()
        assertEquals(setOf(ROUNDED, SCALLOPED, LEAF, ARCH), tallWide)
    }

    @Test fun tiled_widgets_get_rounded_scalloped_and_leaf() {
        for (kind in listOf(WidgetKind.OVERVIEW, WidgetKind.WEEK, WidgetKind.TOP_APPS, WidgetKind.ALL_PLANS, WidgetKind.DASHBOARD)) {
            assertEquals("$kind", setOf(ROUNDED, SCALLOPED, LEAF), allowedShapes(kind, DpSize(260.dp, 180.dp)).toSet())
        }
    }

    @Test fun rounded_is_always_first_and_offered_everywhere() {
        for (kind in WidgetKind.values()) for (size in listOf(twoByOne, twoByTwo, fourByTwo)) {
            assertEquals("$kind $size", ROUNDED, allowedShapes(kind, size).first())
        }
    }

    @Test fun an_allowed_saved_shape_is_drawn_as_saved() {
        assertEquals(CLOVER, effectiveShape(WidgetKind.TODAY, twoByTwo, CLOVER))
    }

    @Test fun a_disallowed_leaf_stays_leaf() {
        assertFalse(LEAF in allowedShapes(WidgetKind.TODAY, twoByOne))
        assertEquals(LEAF, effectiveShape(WidgetKind.TODAY, twoByOne, LEAF))
    }

    @Test fun every_other_disallowed_shape_falls_back_to_rounded() {
        for (saved in listOf(COOKIE, SUNNY, SOFT_BURST, CLOVER, CIRCLE)) {
            assertEquals("$saved", ROUNDED, effectiveShape(WidgetKind.TODAY, fourByTwo, saved))
        }
        assertEquals(ROUNDED, effectiveShape(WidgetKind.TODAY, twoByOne, ARCH))
        assertEquals(ROUNDED, effectiveShape(WidgetKind.DASHBOARD, DpSize(260.dp, 260.dp), CIRCLE))
    }

    @Test fun the_fallback_never_overwrites_anything_it_is_a_pure_function() {
        val saved = COOKIE
        effectiveShape(WidgetKind.TODAY, fourByTwo, saved)
        assertTrue(saved == COOKIE)
    }
}
