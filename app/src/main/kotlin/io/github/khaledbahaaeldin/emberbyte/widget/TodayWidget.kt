package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.text.TextAlign
import io.github.khaledbahaaeldin.emberbyte.EmberbyteApplication
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.home.toByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.formatBytes
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.WidgetType
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.EmberbytePalette
import java.time.Instant

/**
 * Today widget (spec 8.1): 2x2, resizes to 2x1 and 4x2. Tap opens Home.
 *
 * 2x1 shows the number and unit. 2x2 adds the plan line. 4x2 puts the figure left and the plan on the right.
 */
class TodayWidget : GlanceAppWidget() {
    companion object {
        val SIZE_COMPACT = DpSize(110.dp, 60.dp)
        val SIZE_STANDARD = DpSize(110.dp, 110.dp)
        val SIZE_WIDE = DpSize(250.dp, 110.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetKind.TODAY.sizes)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = (context.applicationContext as EmberbyteApplication).graph
        val data = loadWidgetData(graph, Instant.now(graph.clock), context)
        val config = WidgetConfigStore.read(context, id)
        val palettes = WidgetTheme.resolvePalettes(context, config)
        val budget = ImageBudget()

        provideContent {
            WithAppearance(config, palettes) { appearanceConfig, appearancePalettes ->
                TodayLayout(data, appearancePalettes, appearanceConfig, budget, LocalSize.current)
            }
        }
    }

    @Composable
    @VisibleForTesting
    internal fun TodayContent(
        data: WidgetData,
        palette: EmberbytePalette,
        budget: ImageBudget,
        size: DpSize,
        action: Action? = null,
        config: WidgetConfig = WidgetConfig(),
        palettes: WidgetPalettes = WidgetPalettes(palette, palette),
    ) {
        TodayLayout(data, palettes, config, budget, size, action)
    }
}

/** Shared by [TodayWidget] and the legacy [HeroWidget]. */
@Composable
internal fun TodayLayout(
    data: WidgetData,
    palettes: WidgetPalettes,
    config: WidgetConfig,
    budget: ImageBudget,
    size: DpSize,
    action: Action? = null,
) {
    val context = LocalContext.current
    val state = stateOf(data)
    val tone = toneOf(state)
    val click = action ?: homeAction(context)
    val compact = size.height < 100.dp
    val wide = !compact && size.width >= 200.dp
    val today = formatBytes(data.todayBytes, data.units.toByteUnits())
    val caption = context.captionFor(data, state)
    val stale = isStale(data)
    val updated = context.updatedText(data)

    val description = when (state) {
        WidgetState.NO_ACCESS -> context.ws(R.string.w_cd_usage_blocked)
        else -> context.ws(R.string.w_used_today, "${today.value} ${today.unit}") + ". " + caption
    }

    val text = palettes.colour { tone.text(it) }
    val muted = palettes.colour { tone.muted(it) }
    val figure = if (stale) muted else palettes.colour { tone.accent(it) }

    WidgetCard(
        kind = WidgetKind.TODAY, config = config, palettes = palettes, budget = budget, size = size,
        tone = tone, action = click, description = description,
    ) {
        if (state == WidgetState.NO_ACCESS) {
            PermissionContent(palettes, tone)
        } else if (compact) {
            Row(verticalAlignment = Alignment.Bottom) {
                WText(today.value, figure, WidgetType.HeroCompact, bold = true)
                Spacer(GlanceModifier.width(3.dp))
                WText(today.unit, figure, WidgetType.UnitSmall, bold = true)
            }
        } else if (wide) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column {
                    WText(context.ws(R.string.w_today), muted, WidgetType.Label)
                    Row(verticalAlignment = Alignment.Bottom) {
                        WText(today.value, figure, WidgetType.HeroLarge, bold = true)
                        Spacer(GlanceModifier.width(4.dp))
                        WText(today.unit, figure, WidgetType.Unit, bold = true)
                    }
                }
                Spacer(GlanceModifier.width(24.dp))
                Column {
                    WText(caption, text, WidgetType.Title, bold = true)
                    data.dailyAllowanceBytes?.let {
                        WText(context.ws(R.string.w_per_day, bytesText(it, data.units)), muted, WidgetType.Label)
                    }
                    if (updated != null) WText(updated, muted, WidgetType.Caption)
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                WText(context.ws(R.string.w_today), muted, WidgetType.Label)
                Row(verticalAlignment = Alignment.Bottom) {
                    WText(today.value, figure, WidgetType.HeroToday, bold = true)
                    Spacer(GlanceModifier.width(3.dp))
                    WText(today.unit, figure, WidgetType.UnitSmall, bold = true)
                }
                Spacer(GlanceModifier.height(2.dp))
                WText(caption, text, WidgetType.Label, align = TextAlign.Center)
                if (updated != null) WText(updated, muted, WidgetType.Caption)
            }
        }
    }
}
