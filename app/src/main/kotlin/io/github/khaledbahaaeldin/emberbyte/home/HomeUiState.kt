package io.github.khaledbahaaeldin.emberbyte.home

import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.usage.UsageCardState
import io.github.khaledbahaaeldin.emberbyte.ui.design.usage.UsageFilter
import io.github.khaledbahaaeldin.emberbyte.ui.design.usage.UsageFilters
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.AppRowUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BarUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.GapUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.NetworkKindUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PermissionPromptUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanChipUi

/** A spike tile whose words are already final text (tests and previews). */
fun SpikeTileUi(id: Long, packageName: String, title: String, detail: String): SpikeTileUi =
    SpikeTileUi(id, packageName, UiText.raw(title), UiText.raw(detail))

data class SpikeTileUi(
    val id: Long,
    val packageName: String,
    val title: UiText,
    val detail: UiText,
)

data class HomeUiState(
    val heroLabel: UiText = UiText.res(R.string.home_hero_today),
    val heroBytes: Long = 0L,
    val heroDescription: UiText = UiText.raw(""),
    val isToday: Boolean = true,
    val subtitle: UiText? = null,
    val isEstimated: Boolean = false,
    val throughputBps: Long = 0L,
    val liveRxBps: Long = 0L,
    val liveTxBps: Long = 0L,
    /** The last 60 one-second download rates, oldest first. In memory only; never persisted. */
    val liveRxHistory: List<Long> = emptyList(),
    /** The last 60 one-second upload rates, oldest first. In memory only; never persisted. */
    val liveTxHistory: List<Long> = emptyList(),
    val network: NetworkKindUi? = null,
    val mobileBytes: Long = 0L,
    val wifiBytes: Long = 0L,
    val forecast: ForecastText? = null,
    val topApps: List<AppRowUi> = emptyList(),
    val topAppsLocked: Boolean = false,
    val week: List<BarUi> = emptyList(),
    val selectedDay: Int? = null,
    val prompts: List<PermissionPromptUi> = emptyList(),
    val gap: GapUi? = null,
    val hasPlan: Boolean = false,
    val units: ByteUnits = ByteUnits.DECIMAL,
    val planChips: List<PlanChipUi> = emptyList(),
    val planLine: UiText? = null,
    val planFraction: Float = 0f,
    val isLoading: Boolean = false,
    /** The merged Top apps card: week strip, ranking and filters. Null until the week has loaded. */
    val usage: UsageCardState? = null,
)

sealed interface HomeEvent {
    /** Tapping the selected bar again returns to "Today". */
    data class SelectDay(val index: Int) : HomeEvent
    data class SelectPlan(val planId: Long) : HomeEvent
    /** The usage card's own filters: session only, independent of the Apps screen. */
    data class SetUsageFilters(val filters: UsageFilters) : HomeEvent
    data class RemoveUsageFilter(val filter: UsageFilter) : HomeEvent
    /** Shows this day of the strip (0 = oldest, 6 = today) without toggling; used when History hands a day back. */
    data class ShowDay(val index: Int) : HomeEvent
}
