package io.github.khaledbahaaeldin.emberbyte.widget

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.data.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetConfigScreenTest {
    @get:Rule val rule = createComposeRule()

    private fun show(model: WidgetConfigModel, onSave: () -> Unit = {}, onCancel: () -> Unit = {}) = rule.setContent {
        WidgetConfigScreen(model, "This week", ThemeMode.SYSTEM, onSave, onCancel)
    }

    @Test fun the_shape_row_lists_only_what_the_widget_allows() {
        show(WidgetConfigModel(WidgetKind.WEEK, DpSize(250.dp, 110.dp), WidgetConfig()))
        rule.onNodeWithContentDescription("Scalloped").assertExists()
        rule.onNodeWithContentDescription("Leaf").assertExists()
        rule.onAllNodesWithContentDescription("Cookie").assertCountEquals(0)
        rule.onAllNodesWithContentDescription("Pill").assertCountEquals(0)
    }

    @Test fun picking_a_shape_theme_and_mode_updates_the_model() {
        val model = WidgetConfigModel(WidgetKind.WEEK, DpSize(250.dp, 110.dp), WidgetConfig())
        show(model)
        rule.onNodeWithContentDescription("Scalloped").performClick()
        rule.onNodeWithContentDescription("Nord").performScrollTo().performClick()
        rule.onNodeWithText("Dark").performScrollTo().performClick()
        assertEquals(WidgetConfig(WidgetShape.SCALLOPED, "nord", WidgetMode.DARK), model.config)
    }

    @Test fun the_theme_grid_has_same_as_app_and_twelve_presets() {
        show(WidgetConfigModel(WidgetKind.TODAY, DpSize(110.dp, 110.dp), WidgetConfig()))
        rule.onNodeWithContentDescription("Same as app").performScrollTo().assertExists()
        val names = io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.ThemePresets.map { it.name }
        for (n in names) rule.onNode(hasContentDescription(n)).assertExists()
    }

    @Test fun save_and_cancel_call_back() {
        var saved = 0; var cancelled = 0
        show(WidgetConfigModel(WidgetKind.TODAY, DpSize(110.dp, 110.dp), WidgetConfig()), { saved++ }, { cancelled++ })
        rule.onNodeWithText("Save").performScrollTo().performClick()
        rule.onNodeWithText("Cancel").performScrollTo().performClick()
        assertTrue(saved == 1 && cancelled == 1)
    }
}
