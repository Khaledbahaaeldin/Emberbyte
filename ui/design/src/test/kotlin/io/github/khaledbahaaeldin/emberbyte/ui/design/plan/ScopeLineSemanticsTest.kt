package io.github.khaledbahaaeldin.emberbyte.ui.design.plan

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BudgetStateUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanCardUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The scope line is a label, not a control: TalkBack reads it as one sentence and offers nothing to tap. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ScopeLineSemanticsTest {
    @get:Rule val rule = createComposeRule()

    private val plain = PlanCardUi(
        id = 1L, name = "Video", simLabel = null, fraction = 0f, ringState = BudgetStateUi.Ok, percentText = "0%",
        usedText = "0 B of 10 GB", remainingText = "10 GB left", daysLeftText = "7 days left", forecastText = null,
        isEstimated = false, chips = emptyList(),
    )

    private fun scoped(vararg chips: String, approximate: Boolean = false, noData: Boolean = false) = plain.copy(
        scopeChips = chips.map { UiText.Raw(it) }, scopeApproximate = approximate, scopeNoData = noData,
    )

    private fun show(model: PlanCardUi, width: Int = 360) = rule.setContent {
        EmberbyteTheme(EmberbyteThemeSpec.Default) { ScopeLine(model, Modifier.width(width.dp)) }
    }

    @Test fun the_line_reads_as_one_sentence() {
        show(scoped("All except YouTube", "05:00 to 00:00", approximate = true))
        rule.onNodeWithContentDescription("Counts: All except YouTube, 05:00 to 00:00, approximately").assertIsDisplayed()
    }

    @Test fun the_no_data_note_is_part_of_the_sentence() {
        show(scoped("YouTube only", noData = true))
        rule.onNodeWithContentDescription("Counts: YouTube only, No data for these apps yet").assertIsDisplayed()
    }

    @Test fun the_line_is_not_clickable_and_has_no_button_role() {
        show(scoped("YouTube only", "05:00 to 00:00"))
        val node = rule.onNodeWithContentDescription("Counts: YouTube only, 05:00 to 00:00")
        node.assertHasNoClickAction()
        node.assert(SemanticsMatcher("no role") { !it.config.contains(SemanticsProperties.Role) })
        rule.onAllNodesWithAnyClick().let { assertTrue("a chip still has an onClick", it == 0) }
    }

    @Test fun a_very_long_app_label_ends_in_an_ellipsis_instead_of_being_cut() {
        val long = "A very long application label that cannot possibly fit in one narrow line of a plan tile"
        show(scoped(long), width = 140)
        val results = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText(long, useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult]
            .action?.invoke(results)
        val layout = results.single()
        assertTrue("label should overflow into an ellipsis", layout.hasVisualOverflow)
        assertTrue("one line only", layout.lineCount == 1)
        assertTrue("overflow is Ellipsis", layout.layoutInput.overflow == TextOverflow.Ellipsis)
        assertTrue("the label is laid out within the line, not at its full width", layout.size.width <= with(rule.density) { 140.dp.roundToPx() })
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithAnyClick(): Int =
        onAllNodes(SemanticsMatcher("has click") { it.config.contains(SemanticsActions.OnClick) }, useUnmergedTree = true)
            .fetchSemanticsNodes().size
}
