package io.github.khaledbahaaeldin.emberbyte.i18n

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.AppRowUi
import io.github.khaledbahaaeldin.emberbyte.apps.AppsContent
import io.github.khaledbahaaeldin.emberbyte.apps.AppsEntranceGate
import io.github.khaledbahaaeldin.emberbyte.apps.AppsUiState
import io.github.khaledbahaaeldin.emberbyte.apps.detail.AppDetailContent
import io.github.khaledbahaaeldin.emberbyte.apps.sampleDetail
import io.github.khaledbahaaeldin.emberbyte.engine.model.Granularity
import io.github.khaledbahaaeldin.emberbyte.engine.model.UsagePoint
import io.github.khaledbahaaeldin.emberbyte.history.HistoryContent
import io.github.khaledbahaaeldin.emberbyte.history.buildHistoryUiState
import io.github.khaledbahaaeldin.emberbyte.plans.flow.PlanFlowContent
import io.github.khaledbahaaeldin.emberbyte.plans.flow.PlanFlowState
import io.github.khaledbahaaeldin.emberbyte.home.HomeContent
import io.github.khaledbahaaeldin.emberbyte.home.HomeUiState
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.tiles.RevealGate
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** On an Arabic phone no screen shows 0-9: everything it writes, and reads aloud, uses ٠-٩. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rAE-w411dp-h6000dp")
class ArabicDigitsTest {
    @get:Rule val rule = createComposeRule()

    @Before fun settle() {
        RevealGate.enabled = false
        AppsEntranceGate.played = true
    }

    private fun words(node: SemanticsNode): List<String> =
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            listOfNotNull(node.config.getOrNull(SemanticsProperties.StateDescription)) +
            node.children.flatMap(::words)

    private fun assertArabicDigits(content: @Composable () -> Unit) {
        rule.setContent { EmberbyteTheme(EmberbyteThemeSpec.Default) { content() } }
        rule.waitForIdle()
        val western = words(rule.onRoot(useUnmergedTree = true).fetchSemanticsNode())
            .filter { text -> text.any { it in '0'..'9' } }.distinct()
        assertTrue("${western.size} texts with 0-9:\n" + western.joinToString("\n"), western.isEmpty())
    }

    @Test fun apps() = assertArabicDigits {
        val state = AppsUiState(
            apps = listOf(AppRowUi("com.video", "Video", 600_000_000, 400_000_000), AppRowUi("com.chat", "Chat", 100_000_000, 0)),
            totalBytes = 1_100_000_000,
            loaded = true,
        )
        AppsContent(state, {}, {}, {})
    }

    @Test fun app_detail() = assertArabicDigits {
        AppDetailContent(state = sampleDetail(), onEvent = {}, onBack = {}, onOpenSettings = {})
    }

    @Test fun history() {
        val points = (0 until 14).map {
            UsagePoint(LocalDate.of(2026, 9, 24).plusDays(it.toLong()).atStartOfDay(ZoneOffset.UTC).toInstant(), 100_000_000L, 50_000_000L)
        }
        val state = buildHistoryUiState(Granularity.DAY, points, ByteUnits.DECIMAL, ZoneOffset.UTC, Locale.getDefault())
        assertArabicDigits { HistoryContent(state = state, onEvent = {}, onBack = {}) }
    }

    private fun planStep(step: Int) = assertArabicDigits {
        PlanFlowContent(
            state = PlanFlowState(
                step = step, totalSteps = 5, isMidCycleApplicable = true, isReviewStep = step == 5,
                name = "SIM", capText = "٢٠", currentCycleStartText = "١ مارس", nextCycleStartText = "١ أبريل", daysUntilNextRenewal = 12,
                anchor = LocalDate.of(2026, 3, 1), alertThresholds = setOf(80, 100),
            ),
            onEvent = {},
            onBack = {},
        )
    }

    @Test fun new_plan_name() = planStep(1)

    @Test fun new_plan_amount() = planStep(2)

    @Test fun new_plan_reset_day() = planStep(3)

    @Test fun new_plan_this_cycle() = planStep(4)

    @Test fun new_plan_review() = planStep(5)

    @Test fun home_with_no_data() = assertArabicDigits {
        HomeContent(state = HomeUiState(), onEvent = {}, onOpenSettings = {}, onOpenHistory = {}, onPromptAction = {}, onOpenApp = {}, onSetUpPlan = {})
    }

}
