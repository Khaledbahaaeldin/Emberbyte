package io.github.khaledbahaaeldin.emberbyte.settings

import io.github.khaledbahaaeldin.emberbyte.ui.design.format.localDigits
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.data.Settings
import io.github.khaledbahaaeldin.emberbyte.engine.model.CoverageStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

enum class HealthCheckKind {
    BatteryUnrestricted,
    UsageAccess,
    LiveNotification,
    SamplingRecently,
}

enum class HealthAction {
    FixBattery,
    TurnOnLive,
    AllowUsageAccess,
}

data class HealthCheck(
    val kind: HealthCheckKind,
    val passed: Boolean,
)

data class MeasuringHealth(
    val score: Int,
    val checks: List<HealthCheck>,
    val primary: HealthAction?,
    val pausedWithGap: Boolean = false,
)

data class SampleHour(
    val hourStart: Instant,
    val height: Float,
    val isGap: Boolean,
)

enum class SettingsArea {
    LookAndFeel,
    Notifications,
    Alerts,
    Units,
    DataAndBackup,
    KeepMeasuring,
    About,
}

data class SettingEntry(
    val id: String,
    val name: UiText,
    val area: SettingsArea,
    val areaTitle: UiText,
    val highlightKey: String = id,
)

enum class HubSwitchId {
    Live,
    Speed,
    Spikes,
    Amoled,
}

data class SwitchUi(
    val id: HubSwitchId,
    val label: UiText,
    val checked: Boolean,
    val enabled: Boolean,
    val caption: UiText,
)

data class StorageRowCounts(
    val hourly: Long,
    val daily: Long,
    val plans: Long,
    val other: Long,
)

data class StorageBreakdown(
    val totalBytes: Long,
    val hourlyBytes: Long,
    val dailyBytes: Long,
    val plansBytes: Long,
    val otherBytes: Long,
)

private const val RECENT_SAMPLE_WINDOW_SECONDS = 45L * 60L
private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

internal fun measuringHealth(
    batteryUnrestricted: Boolean,
    usageAccess: Boolean,
    liveOn: Boolean,
    lastSampleAt: Instant?,
    gapsLast24h: List<io.github.khaledbahaaeldin.emberbyte.engine.model.CoverageGap>,
    now: Instant,
): MeasuringHealth {
    val samplingRecently = lastSampleAt != null && !lastSampleAt.isBefore(now.minusSeconds(RECENT_SAMPLE_WINDOW_SECONDS))
    val checks = listOf(
        HealthCheck(HealthCheckKind.BatteryUnrestricted, batteryUnrestricted),
        HealthCheck(HealthCheckKind.UsageAccess, usageAccess),
        HealthCheck(HealthCheckKind.LiveNotification, liveOn),
        HealthCheck(HealthCheckKind.SamplingRecently, samplingRecently),
    )
    val score = checks.count { it.passed }
    val pausedWithGap = !batteryUnrestricted && gapsLast24h.isNotEmpty()
    val primary = when {
        pausedWithGap -> HealthAction.FixBattery
        !liveOn -> HealthAction.TurnOnLive
        !usageAccess -> HealthAction.AllowUsageAccess
        !batteryUnrestricted -> HealthAction.FixBattery
        else -> null
    }
    return MeasuringHealth(
        score = score,
        checks = checks,
        primary = primary,
        pausedWithGap = pausedWithGap,
    )
}

internal fun sampleStrip(
    coverage: CoverageStatus,
    now: Instant,
    zone: ZoneId,
): List<SampleHour> {
    if (coverage.lastSampleAt == null && coverage.gaps.isEmpty()) return emptyList()
    val currentHour = now.truncatedTo(ChronoUnit.HOURS)
    return (23 downTo 0).map { offset ->
        val hourStart = currentHour.minus(offset.toLong(), ChronoUnit.HOURS)
        val hourEnd = hourStart.plus(1L, ChronoUnit.HOURS)
        val isGap = coverage.gaps.any { gap ->
            gap.from.isBefore(hourEnd) && gap.to.isAfter(hourStart)
        }
        val height = if (isGap) {
            0.22f
        } else {
            val phase = ((24 - offset) * 37) % 10
            0.45f + (phase / 18f)
        }
        SampleHour(hourStart = hourStart, height = height.coerceIn(0.2f, 1f), isGap = isGap)
    }
}

internal fun missedHours(strip: List<SampleHour>): Int = strip.count { it.isGap }

internal fun missedRange(strip: List<SampleHour>, zone: ZoneId): UiText? {
    val first = strip.firstOrNull { it.isGap } ?: return null
    val last = strip.lastOrNull { it.isGap } ?: return null
    val startText = localDigits(TIME_FORMAT.format(first.hourStart.atZone(zone)))
    val endText = localDigits(TIME_FORMAT.format(last.hourStart.plus(1L, ChronoUnit.HOURS).atZone(zone)))
    return UiText.res(R.string.settings_missed_range, startText, endText)
}

internal fun defaultSettingsSearchIndex(): List<SettingEntry> {
    val notifications = UiText.res(R.string.hub_notifications_title)
    val lookAndFeel = UiText.res(R.string.hub_look_title)
    val dataAndBackup = UiText.res(R.string.data_title)
    val keepMeasuring = UiText.res(R.string.settings_area_keep_measuring)
    val about = UiText.res(R.string.about_title)
    return listOf(
        SettingEntry("live_notification", UiText.res(R.string.settings_live_notification), SettingsArea.Notifications, notifications),
        SettingEntry("show_speed", UiText.res(R.string.settings_show_speed), SettingsArea.Notifications, notifications),
        SettingEntry("status_bar_speed", UiText.res(R.string.notif_status_speed_title), SettingsArea.Notifications, notifications),
        SettingEntry("live_updates", UiText.res(R.string.settings_live_updates), SettingsArea.Notifications, notifications),
        SettingEntry("spike_alerts", UiText.res(R.string.alerts_spike_title), SettingsArea.Alerts, UiText.res(R.string.alerts_title)),
        SettingEntry("theme", UiText.res(R.string.settings_theme_colours), SettingsArea.LookAndFeel, lookAndFeel),
        SettingEntry("theme_mode", UiText.res(R.string.settings_theme_mode), SettingsArea.LookAndFeel, lookAndFeel),
        SettingEntry("amoled", UiText.res(R.string.settings_amoled_black), SettingsArea.LookAndFeel, lookAndFeel),
        SettingEntry("units", UiText.res(R.string.hub_units_title), SettingsArea.Units, UiText.res(R.string.hub_units_title)),
        SettingEntry("export_csv", UiText.res(R.string.data_export_csv), SettingsArea.DataAndBackup, dataAndBackup),
        SettingEntry("export_json", UiText.res(R.string.data_export_json), SettingsArea.DataAndBackup, dataAndBackup),
        SettingEntry("encrypted_backup", UiText.res(R.string.data_backup_row), SettingsArea.DataAndBackup, dataAndBackup),
        SettingEntry("restore_backup", UiText.res(R.string.data_restore_row), SettingsArea.DataAndBackup, dataAndBackup),
        SettingEntry("battery", UiText.res(R.string.settings_battery_unrestricted), SettingsArea.KeepMeasuring, keepMeasuring),
        SettingEntry("usage_access", UiText.res(R.string.settings_usage_access), SettingsArea.KeepMeasuring, keepMeasuring),
        SettingEntry("check_updates", UiText.res(R.string.about_check_updates), SettingsArea.About, about),
        SettingEntry("licences", UiText.res(R.string.settings_licences_short), SettingsArea.About, about),
        SettingEntry("source_code", UiText.res(R.string.about_source_code), SettingsArea.About, about),
        SettingEntry("copy_debug_log", UiText.res(R.string.about_copy_debug), SettingsArea.About, about),
    )
}

/** Filters the index by what the user typed; [resolve] turns each name into the text the user sees in their language. */
internal fun searchSettings(index: List<SettingEntry>, query: String, resolve: (UiText) -> String): List<SettingEntry> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return index
    return index.filter { entry ->
        resolve(entry.name).lowercase().contains(q) || resolve(entry.areaTitle).lowercase().contains(q)
    }
}

internal fun switchState(settings: Settings, isDark: Boolean): List<SwitchUi> {
    val on = UiText.res(R.string.switch_caption_on)
    val off = UiText.res(R.string.switch_caption_off)
    return listOf(
        SwitchUi(
            id = HubSwitchId.Live,
            label = UiText.res(R.string.switch_live),
            checked = settings.liveNotificationEnabled,
            enabled = true,
            caption = if (settings.liveNotificationEnabled) on else off,
        ),
        SwitchUi(
            id = HubSwitchId.Speed,
            label = UiText.res(R.string.switch_speed),
            checked = settings.notificationShowsSpeed,
            enabled = settings.liveNotificationEnabled,
            caption = when {
                !settings.liveNotificationEnabled -> UiText.res(R.string.switch_caption_needs_live)
                settings.notificationShowsSpeed -> on
                else -> off
            },
        ),
        SwitchUi(
            id = HubSwitchId.Spikes,
            label = UiText.res(R.string.switch_spikes),
            checked = settings.spikeAlertsEnabled,
            enabled = true,
            caption = if (settings.spikeAlertsEnabled) on else off,
        ),
        SwitchUi(
            id = HubSwitchId.Amoled,
            label = UiText.res(R.string.switch_amoled),
            checked = settings.amoledBlack,
            enabled = isDark,
            caption = when {
                !isDark -> UiText.res(R.string.switch_caption_dark_only)
                settings.amoledBlack -> on
                else -> off
            },
        ),
    )
}

internal fun passphraseStrength(passphrase: CharArray): Int {
    if (passphrase.size < 8) return 0
    var score = 1
    if (passphrase.size >= 12) score++
    val hasUpper = passphrase.any { it.isUpperCase() }
    val hasLower = passphrase.any { it.isLowerCase() }
    if (hasUpper && hasLower) score++
    val hasDigit = passphrase.any { it.isDigit() }
    val hasSymbol = passphrase.any { !it.isLetterOrDigit() }
    if (hasDigit && hasSymbol) score++
    return score.coerceIn(0, 4)
}

internal fun backupAllowed(passphrase: CharArray): Boolean = passphrase.size >= 8

internal fun storageBreakdown(fileBytes: Long, rowCounts: StorageRowCounts): StorageBreakdown {
    val safeTotal = fileBytes.coerceAtLeast(0L)
    val h = rowCounts.hourly.coerceAtLeast(0L)
    val d = rowCounts.daily.coerceAtLeast(0L)
    val p = rowCounts.plans.coerceAtLeast(0L)
    val o = rowCounts.other.coerceAtLeast(0L)
    val sum = h + d + p + o
    if (safeTotal == 0L || sum == 0L) {
        return StorageBreakdown(safeTotal, 0L, 0L, 0L, safeTotal)
    }
    val hourlyBytes = (safeTotal * h) / sum
    val dailyBytes = (safeTotal * d) / sum
    val plansBytes = (safeTotal * p) / sum
    val otherBytes = (safeTotal - hourlyBytes - dailyBytes - plansBytes).coerceAtLeast(0L)
    return StorageBreakdown(
        totalBytes = safeTotal,
        hourlyBytes = hourlyBytes,
        dailyBytes = dailyBytes,
        plansBytes = plansBytes,
        otherBytes = otherBytes,
    )
}
