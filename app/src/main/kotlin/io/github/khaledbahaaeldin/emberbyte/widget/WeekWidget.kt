package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import io.github.khaledbahaaeldin.emberbyte.EmberbyteApplication
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.WidgetType
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.EmberbytePalette
import java.time.format.TextStyle
import java.time.Instant

/**
 * This week (spec 8.1): 4x2. The last seven days as bars, today last, and their total. Tap opens History.
 * Still shows usage when there is no plan. Bars are views, not a bitmap, so they follow day/night and
 * flip with right-to-left layouts.
 */
class WeekWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetKind.WEEK.sizes)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = (context.applicationContext as EmberbyteApplication).graph
        val data = loadWidgetData(graph, Instant.now(graph.clock), context)
        val config = WidgetConfigStore.read(context, id)
        val palettes = WidgetTheme.resolvePalettes(context, config)
        val budget = ImageBudget()
        provideContent {
            WithAppearance(config, palettes) { appearanceConfig, appearancePalettes ->
                WeekLayout(data, appearancePalettes, appearanceConfig, budget, LocalSize.current)
            }
        }
    }

    @Composable
    @VisibleForTesting
    internal fun WeekContent(
        data: WidgetData,
        palette: EmberbytePalette,
        budget: ImageBudget,
        size: DpSize,
        action: Action? = null,
        config: WidgetConfig = WidgetConfig(),
        palettes: WidgetPalettes = WidgetPalettes(palette, palette),
    ) {
        WeekLayout(data, palettes, config, budget, size, action)
    }
}

class WeekWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeekWidget()
}

/** Bar heights in dp: the biggest day is [maxHeight], an empty day is a [minHeight] stub, never invisible. */
internal fun barHeights(values: List<Long>, maxHeight: Dp, minHeight: Dp = 3.dp): List<Dp> {
    val top = values.maxOrNull()?.takeIf { it > 0L } ?: return values.map { minHeight }
    return values.map { v ->
        if (v <= 0L) minHeight else (minHeight.value + (maxHeight.value - minHeight.value) * (v.toFloat() / top)).dp
    }
}

@Composable
internal fun WeekLayout(
    data: WidgetData,
    palettes: WidgetPalettes,
    config: WidgetConfig,
    budget: ImageBudget,
    size: DpSize,
    action: Action? = null,
) {
    val context = LocalContext.current
    val state = stateOf(data)
    val click = action ?: historyAction(context)
    val week = data.week
    val total = week.sumOf { it.bytes }
    val maxBar = if (size.height >= 150.dp) 80.dp else 34.dp
    val heights = barHeights(week.map { it.bytes }, maxBar)
    val text = palettes.colour { it.text }
    val muted = palettes.colour { it.muted }

    val description = if (state == WidgetState.NO_ACCESS) {
        context.ws(R.string.w_cd_usage_blocked)
    } else {
        context.ws(R.string.w_cd_week_chart) + ", " + bytesText(total, data.units)
    }

    WidgetCard(
        kind = WidgetKind.WEEK, config = config, palettes = palettes, budget = budget, size = size,
        tone = Tone.NORMAL, action = click, description = description, contentAlignment = Alignment.TopStart,
    ) {
        if (state == WidgetState.NO_ACCESS) {
            PermissionContent(palettes)
        } else Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                WText(context.ws(R.string.w_week), text, WidgetType.Body, bold = true, modifier = GlanceModifier.defaultWeight())
                WText(bytesText(total, data.units), palettes.colour { it.primary }, WidgetType.Body, bold = true)
            }
            context.updatedText(data)?.let { WText(it, muted, WidgetType.Caption) }
            Spacer(GlanceModifier.height(4.dp))
            Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.Bottom) {
                week.forEachIndexed { i, day ->
                    val isToday = i == week.lastIndex
                    val dayName = day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, data.locale)
                    Column(
                        modifier = GlanceModifier.defaultWeight().semantics {
                            contentDescription = context.ws(R.string.w_cd_week_day, dayName, bytesText(day.bytes, data.units))
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .width(14.dp)
                                .height(heights[i])
                                .cornerRadius(4.dp)
                                .background(if (isToday) palettes.colour { it.primary } else palettes.colour { it.track }),
                        ) {}
                        WText(dayName, if (isToday) text else muted, WidgetType.Caption, bold = isToday)
                    }
                }
            }
        }
    }
}
