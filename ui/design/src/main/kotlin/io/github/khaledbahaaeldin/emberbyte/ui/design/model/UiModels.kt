package io.github.khaledbahaaeldin.emberbyte.ui.design.model

import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText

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
    val label: UiText,
    val bytes: Long,
    val description: UiText,
    val valueText: String = "",
    val title: UiText? = null,
    val shortLabel: UiText? = null,
    val isBoundary: Boolean = false,
    /** The mobile part of [bytes]; when above zero the bar is stacked (Wi-Fi below, mobile above). */
    val mobileBytes: Long = 0L,
)

/** A bar whose words are already final text (a weekday initial, a number); built by tests and mappers with no sentence. */
fun BarUi(
    label: String,
    bytes: Long,
    description: String,
    valueText: String = "",
    title: String? = null,
    shortLabel: String? = null,
    isBoundary: Boolean = false,
    mobileBytes: Long = 0L,
): BarUi = BarUi(
    label = UiText.raw(label),
    bytes = bytes,
    description = UiText.raw(description),
    valueText = valueText,
    title = title?.let { UiText.raw(it) },
    shortLabel = shortLabel?.let { UiText.raw(it) },
    isBoundary = isBoundary,
    mobileBytes = mobileBytes,
)

data class PermissionPromptUi(val id: String, val title: UiText, val body: UiText, val actionLabel: UiText)

/** A prompt whose words are already final text (tests and previews). */
fun PermissionPromptUi(id: String, title: String, body: String, actionLabel: String): PermissionPromptUi =
    PermissionPromptUi(id, UiText.raw(title), UiText.raw(body), UiText.raw(actionLabel))

data class GapUi(val message: UiText)

/** A gap banner whose message is already final text (tests and previews). */
fun GapUi(message: String): GapUi = GapUi(UiText.raw(message))

enum class BudgetStateUi { Ok, Warning, Exceeded }

data class PlanChipUi(val id: Long, val name: String, val selected: Boolean)

enum class PlanStatusKind { OnTrack, RunsOutEarly, OverCap, Upcoming }

data class PlanCardUi(
    val id: Long,
    val name: String,
    val simLabel: UiText?,
    val fraction: Float,
    val ringState: BudgetStateUi,
    val percentText: String,
    val usedText: UiText,
    val remainingText: UiText,
    val daysLeftText: UiText,
    val forecastText: UiText?,
    val isEstimated: Boolean,
    val chips: List<String>,
    val isDormant: Boolean = false,
    val startsAtText: UiText? = null,
    /** Just the date part of [startsAtText], for the small badge on an upcoming plan. */
    val startsAtDateText: String? = null,
    val enteredNote: UiText? = null,
    val pinned: Boolean = false,
    val allowancePerDayText: UiText? = null,
    val timeFraction: Float = 0f,
    val dayOfCycle: Int = 0,
    val cycleLength: Int = 1,
    val weekBars: List<Float> = emptyList(),
    val statusKind: PlanStatusKind = PlanStatusKind.OnTrack,
    val runOutDateText: String? = null,
    val earlyDaysText: UiText? = null,
    val renewsText: UiText = UiText.raw(""),
    val capText: String = "",
    /** The used amount alone ("6.20 GB"), for screens that show it without the cap. */
    val usedAmountText: String = "",
    val rolloverText: UiText? = null,
    /** What a scoped plan counts, e.g. "YouTube only" and "05:00 to 00:00". Empty for a plan that counts everything. */
    val scopeChips: List<io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText> = emptyList(),
    /** True for a scoped plan whose figure is a guess; the card says "approximately". */
    val scopeApproximate: Boolean = false,
    /** True for a scoped plan with no per-app data yet; the card says so instead of showing a confident zero. */
    val scopeNoData: Boolean = false,
)

/** A plan card whose words are already final text (tests and previews). */
fun PlanCardUi(
    id: Long,
    name: String,
    simLabel: String?,
    fraction: Float,
    ringState: BudgetStateUi,
    percentText: String,
    usedText: String,
    remainingText: String,
    daysLeftText: String,
    forecastText: String?,
    isEstimated: Boolean,
    chips: List<String>,
    isDormant: Boolean = false,
    startsAtText: String? = null,
    startsAtDateText: String? = null,
    enteredNote: String? = null,
    pinned: Boolean = false,
    allowancePerDayText: String? = null,
    timeFraction: Float = 0f,
    dayOfCycle: Int = 0,
    cycleLength: Int = 1,
    weekBars: List<Float> = emptyList(),
    statusKind: PlanStatusKind = PlanStatusKind.OnTrack,
    runOutDateText: String? = null,
    earlyDaysText: String? = null,
    renewsText: String = "",
    capText: String = "",
    usedAmountText: String = "",
    rolloverText: String? = null,
    scopeChips: List<io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText> = emptyList(),
    scopeApproximate: Boolean = false,
    scopeNoData: Boolean = false,
): PlanCardUi = PlanCardUi(
    id = id,
    name = name,
    simLabel = simLabel?.let { UiText.raw(it) },
    fraction = fraction,
    ringState = ringState,
    percentText = percentText,
    usedText = UiText.raw(usedText),
    remainingText = UiText.raw(remainingText),
    daysLeftText = UiText.raw(daysLeftText),
    forecastText = forecastText?.let { UiText.raw(it) },
    isEstimated = isEstimated,
    chips = chips,
    isDormant = isDormant,
    startsAtText = startsAtText?.let { UiText.raw(it) },
    startsAtDateText = startsAtDateText,
    enteredNote = enteredNote?.let { UiText.raw(it) },
    pinned = pinned,
    allowancePerDayText = allowancePerDayText?.let { UiText.raw(it) },
    timeFraction = timeFraction,
    dayOfCycle = dayOfCycle,
    cycleLength = cycleLength,
    weekBars = weekBars,
    statusKind = statusKind,
    runOutDateText = runOutDateText,
    earlyDaysText = earlyDaysText?.let { UiText.raw(it) },
    renewsText = UiText.raw(renewsText),
    capText = capText,
    usedAmountText = usedAmountText,
    rolloverText = rolloverText?.let { UiText.raw(it) },
    scopeChips = scopeChips,
    scopeApproximate = scopeApproximate,
    scopeNoData = scopeNoData,
)
