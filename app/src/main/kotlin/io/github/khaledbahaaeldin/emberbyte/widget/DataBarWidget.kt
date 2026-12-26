package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.width
import io.github.khaledbahaaeldin.emberbyte.EmberbyteApplication
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.home.toByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.formatBytes
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.WidgetType
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.EmberbytePalette
import java.time.Instant

/**
 * Data bar (spec 8.1): 4x1. Today and the plan on one line, and a button to Android's data settings.
 * Tap elsewhere opens Home.
 */
class DataBarWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetKind.DATA_BAR.sizes)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = (context.applicationContext as EmberbyteApplication).graph
        val data = loadWidgetData(graph, Instant.now(graph.clock), context)
        val config = WidgetConfigStore.read(context, id)
        val palettes = WidgetTheme.resolvePalettes(context, config)
        val budget = ImageBudget()
        provideContent {
            WithAppearance(config, palettes) { appearanceConfig, appearancePalettes ->
                DataBarLayout(data, appearancePalettes, appearanceConfig, budget, LocalSize.current)
            }
        }
    }

    @Composable
    @VisibleForTesting
    internal fun DataBarContent(
        data: WidgetData,
        palette: EmberbytePalette,
        budget: ImageBudget,
        size: DpSize,
        action: Action? = null,
        config: WidgetConfig = WidgetConfig(),
        palettes: WidgetPalettes = WidgetPalettes(palette, palette),
        settingsAction: Action? = null,
    ) {
        DataBarLayout(data, palettes, config, budget, size, action, settingsAction)
    }
}

class DataBarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DataBarWidget()
}

/**
 * Android's data usage screen, or the wireless settings when this phone has no such screen. Needs no
 * permission; the two actions are declared under `<queries>` so resolving them works on Android 11+.
 */
internal fun dataSettingsIntent(context: Context): Intent {
    val primary = Intent(Settings.ACTION_DATA_USAGE_SETTINGS)
    return if (primary.resolveActivity(context.packageManager) != null) primary else Intent(Settings.ACTION_WIRELESS_SETTINGS)
}

@Composable
internal fun DataBarLayout(
    data: WidgetData,
    palettes: WidgetPalettes,
    config: WidgetConfig,
    budget: ImageBudget,
    size: DpSize,
    action: Action? = null,
    settingsAction: Action? = null,
) {
    val context = LocalContext.current
    val state = stateOf(data)
    val tone = toneOf(state)
    val click = action ?: homeAction(context)
    val settings = settingsAction ?: actionStartActivity(dataSettingsIntent(context))
    val today = formatBytes(data.todayBytes, data.units.toByteUnits())
    val caption = context.captionFor(data, state)
    val text = palettes.colour { tone.text(it) }
    val muted = palettes.colour { tone.muted(it) }
    val figure = if (isStale(data)) muted else palettes.colour { tone.accent(it) }

    val description = if (state == WidgetState.NO_ACCESS) {
        context.ws(R.string.w_cd_usage_blocked)
    } else {
        context.ws(R.string.w_used_today, "${today.value} ${today.unit}") + ". " + caption
    }

    WidgetCard(
        kind = WidgetKind.DATA_BAR, config = config, palettes = palettes, budget = budget, size = size,
        tone = tone, action = click, description = description, padding = 6.dp,
    ) {
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            if (state == WidgetState.NO_ACCESS) {
                WText(context.ws(R.string.w_cant_read), text, WidgetType.Title, bold = true, modifier = GlanceModifier.defaultWeight())
                Pill(context.ws(R.string.w_allow), palettes)
            } else {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        WText(today.value, figure, WidgetType.Unit, bold = true)
                        Spacer(GlanceModifier.width(3.dp))
                        WText(today.unit, figure, WidgetType.UnitSmall, bold = true)
                        Spacer(GlanceModifier.width(8.dp))
                        WText(caption, muted, WidgetType.Label)
                    }
                    context.updatedText(data)?.let { WText(it, muted, WidgetType.Caption) }
                }
                Spacer(GlanceModifier.width(6.dp))
                Row(modifier = GlanceModifier.clickable(settings)) { Pill(context.ws(R.string.w_data_settings), palettes) }
            }
        }
    }
}
