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
import androidx.glance.appwidget.GlanceAppWidgetReceiver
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
 * Daily allowance (spec 8.1): 2x2. What the front plan leaves for each remaining day, worked out by the
 * same function the Plans screen uses. Tap opens that plan.
 */
class AllowanceWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetKind.ALLOWANCE.sizes)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = (context.applicationContext as EmberbyteApplication).graph
        val data = loadWidgetData(graph, Instant.now(graph.clock), context)
        val config = WidgetConfigStore.read(context, id)
        val palettes = WidgetTheme.resolvePalettes(context, config)
        val budget = ImageBudget()
        provideContent {
            WithAppearance(config, palettes) { appearanceConfig, appearancePalettes ->
                AllowanceLayout(data, appearancePalettes, appearanceConfig, budget, LocalSize.current)
            }
        }
    }

    @Composable
    @VisibleForTesting
    internal fun AllowanceContent(
        data: WidgetData,
        palette: EmberbytePalette,
        budget: ImageBudget,
        size: DpSize,
        action: Action? = null,
        config: WidgetConfig = WidgetConfig(),
        palettes: WidgetPalettes = WidgetPalettes(palette, palette),
    ) {
        AllowanceLayout(data, palettes, config, budget, size, action)
    }
}

class AllowanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AllowanceWidget()
}

@Composable
internal fun AllowanceLayout(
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
    val plan = data.plan
    val shape = effectiveShape(WidgetKind.ALLOWANCE, size, config.shape)
    val click = action ?: when {
        state == WidgetState.NO_ACCESS -> homeAction(context)
        plan != null -> planAction(context, plan.plan.id)
        else -> plansAction(context)
    }
    val text = palettes.colour { tone.text(it) }
    val muted = palettes.colour { tone.muted(it) }
    val accent = palettes.colour { tone.accent(it) }
    val allowance = data.dailyAllowanceBytes
    val perDay = allowance?.let { formatBytes(it, data.units.toByteUnits()) }
    val caption = context.captionFor(data, state)

    val description = when {
        state == WidgetState.NO_ACCESS -> context.ws(R.string.w_cd_usage_blocked)
        state == WidgetState.NO_PLAN -> context.ws(R.string.w_cd_no_plan)
        perDay != null -> context.ws(R.string.w_cd_plan, plan?.plan?.name ?: "", context.ws(R.string.w_per_day, "${perDay.value} ${perDay.unit}"))
        else -> context.ws(R.string.w_cd_plan, plan?.plan?.name ?: "", caption)
    }

    WidgetCard(
        kind = WidgetKind.ALLOWANCE, config = config, palettes = palettes, budget = budget, size = size,
        tone = tone, action = click, description = description,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
            when {
                state == WidgetState.NO_ACCESS -> PermissionContent(palettes, tone)
                state == WidgetState.NO_PLAN -> {
                    WText(context.ws(R.string.w_no_plan), text, WidgetType.Title, bold = true, maxLines = 2, align = TextAlign.Center)
                    Spacer(GlanceModifier.height(6.dp))
                    Pill(context.ws(R.string.w_set_up), palettes)
                }
                state == WidgetState.STARTS_LATER -> {
                    if (plan != null) WText(plan.plan.name, text, WidgetType.UnitSmall, bold = true)
                    WText(caption, muted, WidgetType.Label, maxLines = 2, align = TextAlign.Center)
                }
                perDay == null -> {
                    // Nothing left, or no day left: the Plans screen shows no allowance either.
                    WText(caption, accent, WidgetType.Title, bold = true, maxLines = 2, align = TextAlign.Center)
                }
                else -> {
                    WText(context.ws(R.string.w_per_day_label), muted, WidgetType.Label)
                    Row(verticalAlignment = Alignment.Bottom) {
                        WText(perDay.value, accent, WidgetType.HeroToday, bold = true)
                        Spacer(GlanceModifier.width(3.dp))
                        WText(perDay.unit, accent, WidgetType.UnitSmall, bold = true)
                    }
                    if (shape == WidgetShape.ROUNDED && plan != null) WText(plan.plan.name, text, WidgetType.Label, bold = true)
                }
            }
            // Old data is said in every state that shows data (spec 8.4), the permission card aside.
            if (state != WidgetState.NO_ACCESS) context.updatedText(data)?.let { WText(it, muted, WidgetType.Caption) }
        }
    }
}
