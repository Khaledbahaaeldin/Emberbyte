package io.github.khaledbahaaeldin.emberbyte.plans

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToKey
import io.github.khaledbahaaeldin.emberbyte.engine.model.FirstCycle
import io.github.khaledbahaaeldin.emberbyte.plans.flow.FirstCycleChoice
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BudgetStateUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanCardUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanStatusKind
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The jump-to-delete button scrolls to [dangerZoneIndex]. This renders the real editor list for every
 * combination of the optional cards and checks the index equals where the delete item actually sits.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EditorItemIndexTest {
    @get:Rule val rule = createComposeRule()

    private val preview = PlanCardUi(
        id = 1L, name = "Home SIM", simLabel = null, fraction = 0.5f, ringState = BudgetStateUi.Ok,
        percentText = "50%", usedText = "10 GB of 20 GB", remainingText = "10 GB left", daysLeftText = "15 days left",
        forecastText = null, isEstimated = false, chips = emptyList(), isDormant = false, startsAtText = null,
        statusKind = PlanStatusKind.OnTrack, timeFraction = 0.5f,
    )
    private val whatIf = WhatIfUi("5", CapUnit.GB, UiText.raw("now"), UiText.raw("then"), null)

    private fun stateFor(hasPreview: Boolean, hasThisCycle: Boolean, hasWhatIf: Boolean): PlanEditorUiState {
        val form = if (hasThisCycle) {
            PlanEditorForm(
                name = "Home SIM", capText = "20",
                firstCycle = FirstCycle.Entered(1L, Instant.parse("2026-10-15T12:00:00Z"), Instant.parse("2026-10-01T00:00:00Z")),
                firstCycleChoice = FirstCycleChoice.Entered, enteredAmount = "2",
            )
        } else {
            PlanEditorForm(name = "Home SIM", capText = "20")
        }
        return PlanEditorUiState(
            planId = 1L, isNew = false, loading = false, form = form,
            preview = if (hasPreview) preview else null, whatIf = if (hasWhatIf) whatIf else null,
        )
    }

    private fun check(p: Boolean, c: Boolean, w: Boolean) {
        val state = stateFor(p, c, w)
        assertEquals("fixture must show the this-cycle card exactly when asked", c, showsThisCycle(state))
        lateinit var listState: LazyListState
        rule.setContent {
            listState = rememberLazyListState()
            EmberbyteTheme(EmberbyteThemeSpec.Default) {
                PlanEditorContent(state = state, onEvent = {}, onBack = {}, onPrompt = {}, listState = listState)
            }
        }
        rule.onNodeWithTag("editor_lazy_list").performScrollToKey("danger")
        rule.waitForIdle()
        val actual = rule.runOnIdle { listState.layoutInfo.visibleItemsInfo.first { it.key == "danger" }.index }
        assertEquals("preview=$p thisCycle=$c whatIf=$w", actual, dangerZoneIndex(p, c, w))
    }

    @Test fun delete_index_with_no_optional_cards() = check(p = false, c = false, w = false)
    @Test fun delete_index_with_a_preview() = check(p = true, c = false, w = false)
    @Test fun delete_index_with_this_cycle() = check(p = false, c = true, w = false)
    @Test fun delete_index_with_what_if() = check(p = false, c = false, w = true)
    @Test fun delete_index_with_preview_and_this_cycle() = check(p = true, c = true, w = false)
    @Test fun delete_index_with_preview_and_what_if() = check(p = true, c = false, w = true)
    @Test fun delete_index_with_this_cycle_and_what_if() = check(p = false, c = true, w = true)
    @Test fun delete_index_with_every_optional_card() = check(p = true, c = true, w = true)
}
