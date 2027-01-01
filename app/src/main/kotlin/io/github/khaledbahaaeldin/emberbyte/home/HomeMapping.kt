package io.github.khaledbahaaeldin.emberbyte.home

import io.github.khaledbahaaeldin.emberbyte.ui.design.format.localDigits
import io.github.khaledbahaaeldin.emberbyte.common.remainingLabel
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.common.forecastSentence
import io.github.khaledbahaaeldin.emberbyte.common.plainBytes
import io.github.khaledbahaaeldin.emberbyte.common.remainingText
import io.github.khaledbahaaeldin.emberbyte.common.spokenBytes
import io.github.khaledbahaaeldin.emberbyte.common.weekdayBars
import io.github.khaledbahaaeldin.emberbyte.data.PermissionState
import io.github.khaledbahaaeldin.emberbyte.data.UnitSystem
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppUsage
import io.github.khaledbahaaeldin.emberbyte.engine.model.Confidence
import io.github.khaledbahaaeldin.emberbyte.engine.model.CoverageGap
import io.github.khaledbahaaeldin.emberbyte.engine.model.CoverageStatus
import io.github.khaledbahaaeldin.emberbyte.engine.model.DayUsage
import io.github.khaledbahaaeldin.emberbyte.engine.model.Forecast
import io.github.khaledbahaaeldin.emberbyte.engine.model.GapReason
import io.github.khaledbahaaeldin.emberbyte.engine.model.LiveSpeed
import io.github.khaledbahaaeldin.emberbyte.engine.model.NetworkKind
import io.github.khaledbahaaeldin.emberbyte.engine.model.PlanState
import io.github.khaledbahaaeldin.emberbyte.engine.model.SpikeEvent
import io.github.khaledbahaaeldin.emberbyte.engine.model.UsagePoint
import io.github.khaledbahaaeldin.emberbyte.sampler.spikeText
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.formatBytes
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.AppRowUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.ForecastKind
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.ForecastUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.GapUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.NetworkKindUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PermissionPromptUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanChipUi
import java.time.Duration
import io.github.khaledbahaaeldin.emberbyte.ui.design.usage.AppUsageRow
import io.github.khaledbahaaeldin.emberbyte.ui.design.usage.UsageCardState
import io.github.khaledbahaaeldin.emberbyte.ui.design.usage.UsageFilters
import io.github.khaledbahaaeldin.emberbyte.ui.design.usage.dayTotal
import io.github.khaledbahaaeldin.emberbyte.ui.design.usage.rankApps
import io.github.khaledbahaaeldin.emberbyte.ui.design.usage.DayUsage as StripDay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

internal fun UnitSystem.toByteUnits(): ByteUnits = when (this) {
    UnitSystem.DECIMAL -> ByteUnits.DECIMAL
    UnitSystem.BINARY -> ByteUnits.BINARY
}

internal fun spikeTile(event: SpikeEvent, label: String, units: ByteUnits): SpikeTileUi {
    val text = spikeText(event, label, units)
    return SpikeTileUi(
        id = event.id,
        packageName = event.packageName,
        title = text.title,
        detail = text.text,
    )
}

internal fun buildHomeUiState(
    today: DayUsage,
    live: LiveSpeed?,
    planState: PlanState?,
    forecast: Forecast?,
    apps: List<AppUsage>,
    week: List<UsagePoint>,
    units: UnitSystem,
    selectedDay: Int?,
    now: Instant,
    zone: ZoneId,
    locale: Locale = Locale.getDefault(),
    coverage: CoverageStatus = CoverageStatus(emptyList(), null),
    permissions: PermissionState? = null,
    planChips: List<PlanChipUi> = emptyList(),
    is24Hour: Boolean = true,
    liveRxHistory: List<Long> = emptyList(),
    liveTxHistory: List<Long> = emptyList(),
    dayApps: List<List<AppUsage>> = emptyList(),
    usageFilters: UsageFilters = UsageFilters(),
): HomeUiState {
    val byteUnits = units.toByteUnits()
    // Selecting the last button (today) is the same as "Today".
    val validSelection = selectedDay?.takeIf { it in week.indices && it != week.lastIndex }

    val bars = weekdayBars(week, byteUnits, zone, locale)

    val forecastUi = forecastToText(forecast, now, zone, locale, planState?.remainingBytes)
    val isToday = validSelection == null

    val heroBytes: Long
    val heroLabel: UiText
    val description: UiText
    val subtitle: UiText?
    if (validSelection == null) {
        heroBytes = today.totalBytes
        heroLabel = UiText.res(R.string.home_hero_today)
        val usedToday = spokenBytes(heroBytes, byteUnits)
        description = when {
            planState == null -> UiText.res(R.string.home_hero_used_today, usedToday)
            planState.remainingBytes <= 0L -> UiText.res(R.string.home_hero_used_today_none_left, usedToday)
            else -> UiText.res(R.string.home_hero_used_today_left, usedToday, spokenBytes(planState.remainingBytes, byteUnits))
        }
        subtitle = planState?.let {
            val left = remainingLabel(it.remainingBytes, byteUnits)
            if (it.remainingBytes <= 0L || forecastUi == null) left
            else UiText.res(R.string.home_subtitle_with_forecast, left, forecastUi.subtitleSentence)
        }
    } else {
        val point = week[validSelection]
        heroBytes = point.totalBytes
        val dayName = point.start.atZone(zone).dayOfWeek.getDisplayName(TextStyle.FULL, locale)
        heroLabel = UiText.raw(dayName)
        description = UiText.res(R.string.home_hero_used_on, spokenBytes(heroBytes, byteUnits), dayName)
        subtitle = null
    }

    val planLine = planState?.let {
        val rem = formatBytes(it.remainingBytes.coerceAtLeast(0L), byteUnits)
        val cap = formatBytes(it.effectiveCapBytes, byteUnits)
        UiText.res(R.string.home_plan_line, "${rem.value} ${rem.unit}", "${cap.value} ${cap.unit}")
    }
    val planFraction = planState?.let {
        if (it.effectiveCapBytes > 0L) {
            (it.remainingBytes.toFloat() / it.effectiveCapBytes.toFloat()).coerceIn(0f, 1f)
        } else 0f
    } ?: 0f

    return HomeUiState(
        heroLabel = heroLabel,
        heroBytes = heroBytes,
        heroDescription = description,
        isToday = isToday,
        subtitle = subtitle,
        isEstimated = planState?.isApproximate ?: false,
        throughputBps = (live?.rxBps ?: 0L) + (live?.txBps ?: 0L),
        liveRxBps = live?.rxBps ?: 0L,
        liveTxBps = live?.txBps ?: 0L,
        liveRxHistory = liveRxHistory,
        liveTxHistory = liveTxHistory,
        usage = buildUsageCard(week, dayApps, validSelection, usageFilters, byteUnits, zone),
        network = when (live?.network) {
            NetworkKind.MOBILE -> NetworkKindUi.Mobile
            NetworkKind.WIFI -> NetworkKindUi.Wifi
            null -> null
        },
        mobileBytes = today.mobileBytes,
        wifiBytes = today.wifiBytes,
        forecast = forecastUi,
        topApps = apps.sortedByDescending { it.totalBytes }.take(3)
            .map { AppRowUi(it.packageName, it.label, it.mobileBytes, it.wifiBytes) },
        topAppsLocked = permissions?.usageAccess == false,
        week = bars,
        selectedDay = validSelection,
        prompts = permissionPrompts(permissions),
        gap = latestGap(coverage, now, zone, is24Hour, locale),
        hasPlan = planState != null,
        units = byteUnits,
        planChips = if (planChips.size >= 2) planChips else emptyList(),
        planLine = planLine,
        planFraction = planFraction,
    )
}

internal fun permissionPrompts(permissions: PermissionState?): List<PermissionPromptUi> {
    if (permissions == null) return emptyList()
    return buildList {
        if (!permissions.usageAccess) {
            add(
                PermissionPromptUi(
                    id = "usage_access",
                    title = UiText.res(R.string.home_prompt_usage_title),
                    body = UiText.res(R.string.home_prompt_usage_body),
                    actionLabel = UiText.res(R.string.home_prompt_usage_action),
                ),
            )
        }
        if (!permissions.notifications) {
            add(
                PermissionPromptUi(
                    id = "notifications",
                    title = UiText.res(R.string.home_prompt_live_title),
                    body = UiText.res(R.string.home_prompt_live_body),
                    actionLabel = UiText.res(R.string.home_prompt_live_action),
                ),
            )
        }
    }
}

private val MIN_GAP_FOR_BANNER: Duration = Duration.ofMinutes(5)
private val GAP_BANNER_WINDOW: Duration = Duration.ofHours(24)

private fun gapReasonText(reason: GapReason): UiText = UiText.res(
    when (reason) {
        GapReason.SERVICE_KILLED -> R.string.home_gap_reason_stopped
        GapReason.REBOOT -> R.string.home_gap_reason_restarted
        GapReason.COUNTER_RESET -> R.string.home_gap_reason_reset
        GapReason.PERMISSION_MISSING -> R.string.home_gap_reason_access_off
        GapReason.DEVICE_ASLEEP -> R.string.home_gap_reason_asleep
    },
)

/** The newest gap of at least 5 minutes that ended within the last 24 hours, as a banner message. */
internal fun latestGap(coverage: CoverageStatus, now: Instant, zone: ZoneId, is24Hour: Boolean = true, locale: Locale = Locale.getDefault()): GapUi? {
    val gap: CoverageGap = coverage.gaps
        .filter {
            Duration.between(it.from, it.to) >= MIN_GAP_FOR_BANNER &&
                it.to >= now.minus(GAP_BANNER_WINDOW) &&
                it.reason != GapReason.DEVICE_ASLEEP
        }
        .maxByOrNull { it.to } ?: return null
    val pattern = if (is24Hour) "HH:mm" else "h:mm a"
    val formatter = DateTimeFormatter.ofPattern(pattern, locale)
    val from = localDigits(formatter.format(gap.from.atZone(zone)))
    val to = localDigits(formatter.format(gap.to.atZone(zone)))
    return GapUi(UiText.res(R.string.home_gap_message, from, to, gapReasonText(gap.reason)))
}

private fun AppUsage.toUsageRow() = AppUsageRow(
    packageName = packageName,
    label = label,
    mobileBytes = mobileBytes,
    wifiBytes = wifiBytes,
    isSystem = packageName.startsWith("uid:"),
)

/**
 * The Top apps card: the last seven days with the filters applied to their totals, the selected day (today when none),
 * and its ranking. Days without app rows (a first day of data) show as empty bars.
 */
internal fun buildUsageCard(
    week: List<UsagePoint>,
    dayApps: List<List<AppUsage>>,
    selectedDay: Int?,
    filters: UsageFilters,
    units: ByteUnits,
    zone: ZoneId,
): UsageCardState? {
    if (week.isEmpty()) return null
    val rowsByDay = week.indices.map { index -> dayApps.getOrNull(index).orEmpty().map { it.toUsageRow() } }
    val days = week.mapIndexed { index, point ->
        StripDay(
            date = point.start.atZone(zone).toLocalDate(),
            totalBytes = dayTotal(rowsByDay[index], filters),
            mobileBytes = point.mobileBytes,
            wifiBytes = point.wifiBytes,
        )
    }
    val selectedIndex = selectedDay?.takeIf { it in week.indices } ?: week.lastIndex
    return UsageCardState(
        days = days,
        selectedIndex = selectedIndex,
        rows = rankApps(rowsByDay[selectedIndex], filters),
        filters = filters,
        units = units,
    )
}
