package io.github.khaledbahaaeldin.emberbyte.ui.design.model

enum class NetworkKindUi { Mobile, Wifi }

enum class ForecastKind { RunsOut, Safe, Out, ProbablySafe }

data class ForecastUi(
    val headline: String,
    val detail: String,
    val confidence: String,
    val kind: ForecastKind = ForecastKind.RunsOut,
)

data class AppRowUi(
    val packageName: String,
    val label: String,
    val mobileBytes: Long,
    val wifiBytes: Long,
) {
    val totalBytes: Long get() = mobileBytes + wifiBytes
}

/** [description] is the spoken form, e.g. "Wednesday, 2.10 gigabytes". */
data class BarUi(
    val label: String,
    val bytes: Long,
    val description: String,
    val valueText: String = "",
    val title: String? = null,
    val shortLabel: String? = null,
    val isBoundary: Boolean = false,
    /** The mobile part of [bytes]; when above zero the bar is stacked (Wi-Fi below, mobile above). */
    val mobileBytes: Long = 0L,
)

data class PermissionPromptUi(val id: String, val title: String, val body: String, val actionLabel: String)

data class GapUi(val message: String)

enum class BudgetStateUi { Ok, Warning, Exceeded }

data class PlanChipUi(val id: Long, val name: String, val selected: Boolean)

enum class PlanStatusKind { OnTrack, RunsOutEarly, OverCap, Upcoming }

data class PlanCardUi(
    val id: Long,
    val name: String,
    val simLabel: String?,
    val fraction: Float,
    val ringState: BudgetStateUi,
    val percentText: String,
    val usedText: String,
    val remainingText: String,
    val daysLeftText: String,
    val forecastText: String?,
    val isEstimated: Boolean,
    val chips: List<String>,
    val isDormant: Boolean = false,
    val startsAtText: String? = null,
    val enteredNote: String? = null,
    val pinned: Boolean = false,
    val allowancePerDayText: String? = null,
    val timeFraction: Float = 0f,
    val dayOfCycle: Int = 0,
    val cycleLength: Int = 1,
    val weekBars: List<Float> = emptyList(),
    val statusKind: PlanStatusKind = PlanStatusKind.OnTrack,
    val runOutDateText: String? = null,
    val earlyDaysText: String? = null,
    val renewsText: String = "",
    val capText: String = "",
    val rolloverText: String? = null,
    /** What a scoped plan counts, e.g. "YouTube only" and "05:00 to 00:00". Empty for a plan that counts everything. */
    val scopeChips: List<io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText> = emptyList(),
    /** True for a scoped plan whose figure is a guess; the card says "approximately". */
    val scopeApproximate: Boolean = false,
    /** True for a scoped plan with no per-app data yet; the card says so instead of showing a confident zero. */
    val scopeNoData: Boolean = false,
)
