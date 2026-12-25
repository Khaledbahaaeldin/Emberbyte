package io.github.khaledbahaaeldin.emberbyte.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.asString
import io.github.khaledbahaaeldin.emberbyte.common.spokenBytes
import io.github.khaledbahaaeldin.emberbyte.engine.model.Granularity
import io.github.khaledbahaaeldin.emberbyte.ui.design.controls.ConnectedButtonGroup
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ForceLtr
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.formatBytes
import io.github.khaledbahaaeldin.emberbyte.ui.design.number.HeroNumber
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalEmberbytePalette

/**
 * Header section for History screen (Mockup 06-history option B).
 *
 * Contains:
 * - Period selector as ConnectedButtonGroup (Day / Week / Month)
 * - Period total as HeroNumber with accessible one-node description
 * - Comparison against previous period ("12% more than last week") with an icon, never colour alone
 */
@Composable
fun HistoryHeader(
    state: HistoryUiState,
    onEvent: (HistoryEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEmberbytePalette.current
    val granularityOptions = listOf(
        stringResource(R.string.history_period_day),
        stringResource(R.string.history_period_week),
        stringResource(R.string.history_period_month),
    )
    val selectedGranularityIndex = when (state.granularity) {
        Granularity.DAY -> 0
        Granularity.WEEK -> 1
        Granularity.MONTH -> 2
        else -> 0
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ConnectedButtonGroup(
            options = granularityOptions,
            selectedIndex = selectedGranularityIndex,
            onSelect = { idx ->
                val newGranularity = when (idx) {
                    0 -> Granularity.DAY
                    1 -> Granularity.WEEK
                    2 -> Granularity.MONTH
                    else -> Granularity.DAY
                }
                onEvent(HistoryEvent.SetGranularity(newGranularity))
            },
            modifier = Modifier.fillMaxWidth(),
        )

        // Period total and labels grouped compactly
        val selectedPoint = state.selectedIndex?.let { state.points.getOrNull(it) }
        val displayBytes = selectedPoint?.totalBytes ?: state.totalBytes
        val formatted = formatBytes(displayBytes, state.units)
        val heroDesc = state.heroDescription?.asString() ?: run {
            val spokenTotal = spokenBytes(displayBytes, state.units).asString()
            when (state.granularity) {
                Granularity.WEEK -> stringResource(R.string.history_hero_this_week, spokenTotal)
                Granularity.MONTH -> stringResource(R.string.history_hero_this_month, spokenTotal)
                else -> stringResource(R.string.history_hero_total, spokenTotal)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Visible range label if present
            state.rangeLabel?.let { range ->
                Text(
                    text = range.asString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                )
            }

            // Hero caption (e.g. "Last 14 days" or selected bar date)
            val defaultHero = when (state.granularity) {
                Granularity.WEEK -> stringResource(R.string.history_last_12_weeks)
                Granularity.MONTH -> stringResource(R.string.history_last_12_months)
                else -> stringResource(R.string.history_last_14_days)
            }
            Text(
                text = state.heroLabel?.asString() ?: defaultHero,
                style = MaterialTheme.typography.titleSmall,
                color = palette.muted,
            )

            HeroNumber(
                value = formatted.value,
                unit = formatted.unit,
                contentDescription = heroDesc,
                modifier = Modifier.fillMaxWidth(),
            )

            // Comparison against previous period: fixed height to prevent layout shift
            val compText = state.comparisonText?.asString() ?: when (state.granularity) {
                Granularity.MONTH -> stringResource(R.string.history_no_previous_month)
                Granularity.WEEK -> stringResource(R.string.history_no_previous_week)
                else -> stringResource(R.string.history_no_previous_period)
            }
            val trend = state.trendDirection
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .height(24.dp)
                    .semantics(mergeDescendants = true) {},
            ) {
                val icon = when (trend) {
                    TrendDirection.UP -> Icons.AutoMirrored.Rounded.TrendingUp
                    TrendDirection.DOWN -> Icons.AutoMirrored.Rounded.TrendingDown
                    TrendDirection.FLAT -> Icons.AutoMirrored.Rounded.TrendingFlat
                    TrendDirection.NONE -> Icons.AutoMirrored.Rounded.TrendingFlat
                }
                val iconDesc = when (trend) {
                    TrendDirection.UP -> stringResource(R.string.history_trend_up)
                    TrendDirection.DOWN -> stringResource(R.string.history_trend_down)
                    TrendDirection.FLAT -> stringResource(R.string.history_trend_flat)
                    TrendDirection.NONE -> stringResource(R.string.history_trend_none)
                }
                Icon(
                    imageVector = icon,
                    contentDescription = iconDesc,
                    tint = if (trend != TrendDirection.NONE) palette.primary else palette.muted,
                    modifier = Modifier.size(18.dp),
                )
                ForceLtr {
                    Text(
                        text = compText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                    )
                }
            }
        }
    }
}
