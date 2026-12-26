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
import androidx.glance.action.clickable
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
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import io.github.khaledbahaaeldin.emberbyte.EmberbyteApplication
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.engine.model.PlanState
import io.github.khaledbahaaeldin.emberbyte.engine.plan.percentUsed
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BudgetStateUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.WidgetType
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.EmberbytePalette
import java.time.Instant

/**
 * All plans (spec 8.1): 4x2. Every plan, most urgent first, each with its own bar. A row opens that plan.
 */
class PlansWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetKind.ALL_PLANS.sizes)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = (context.applicationContext as EmberbyteApplication).graph
        val data = loadWidgetData(graph, Instant.now(graph.clock), context)
        val config = WidgetConfigStore.read(context, id)
        val palettes = WidgetTheme.resolvePalettes(context, config)
        val budget = ImageBudget()
        provideContent {
            WithAppearance(config, palettes) { appearanceConfig, appearancePalettes ->
                PlansLayout(data, appearancePalettes, appearanceConfig, budget, LocalSize.current)
            }
        }
    }

    @Composable
    @VisibleForTesting
    internal fun PlansContent(
        data: WidgetData,
        palette: EmberbytePalette,
        budget: ImageBudget,
        size: DpSize,
        action: Action? = null,
        config: WidgetConfig = WidgetConfig(),
        palettes: WidgetPalettes = WidgetPalettes(palette, palette),
    ) {
        PlansLayout(data, palettes, config, budget, size, action)
    }
}

class PlansWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PlansWidget()
}

/** Width of a plan bar in dp for a used fraction: never negative, never past the track, a stub when empty. */
internal fun planBarWidth(fraction: Float, trackWidth: androidx.compose.ui.unit.Dp): androidx.compose.ui.unit.Dp {
    val f = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)
    return (trackWidth.value * f).coerceAtLeast(if (f > 0f) 3f else 0f).dp
}

@Composable
internal fun PlansLayout(
    data: WidgetData,
    palettes: WidgetPalettes,
    config: WidgetConfig,
    budget: ImageBudget,
    size: DpSize,
    action: Action? = null,
) {
    val context = LocalContext.current
    val state = stateOf(data)
    val plans: List<PlanState> = data.allPlans.ifEmpty { listOfNotNull(data.plan) }
    val rows = if (size.height >= 150.dp) 4 else 2
    val shown = plans.take(rows)
    val text = palettes.colour { it.text }
    val muted = palettes.colour { it.muted }
    val trackWidth = (size.width - 24.dp - 40.dp).coerceAtLeast(40.dp)
    val click = action ?: plansAction(context)
    val description = if (state == WidgetState.NO_ACCESS) {
        context.ws(R.string.w_cd_usage_blocked)
    } else {
        context.ws(R.string.w_all_plans) + ": " + shown.joinToString { it.plan.name } +
            if (plans.size > shown.size) ", " + context.ws(R.string.w_more_plans, plans.size - shown.size) else ""
    }

    WidgetCard(
        kind = WidgetKind.ALL_PLANS, config = config, palettes = palettes, budget = budget, size = size,
        tone = Tone.NORMAL, action = click, description = description, contentAlignment = Alignment.TopStart,
    ) {
        if (state == WidgetState.NO_ACCESS) {
            PermissionContent(palettes)
        } else if (plans.isEmpty()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WText(context.ws(R.string.w_no_plans_yet), text, WidgetType.Title, bold = true)
                Spacer(GlanceModifier.height(6.dp))
                Pill(context.ws(R.string.w_set_up), palettes)
            }
        } else Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                WText(context.ws(R.string.w_all_plans), text, WidgetType.Body, bold = true, modifier = GlanceModifier.defaultWeight())
                context.updatedText(data)?.let { WText(it, muted, WidgetType.Caption) }
            }
            Spacer(GlanceModifier.height(4.dp))
            for (p in shown) PlanRow(p, data, palettes, trackWidth)
            val hidden = plans.size - shown.size
            if (hidden > 0) {
                val more = context.ws(R.string.w_more_plans, hidden)
                WText(
                    more, muted, WidgetType.Caption,
                    modifier = GlanceModifier.fillMaxWidth().padding(top = 2.dp)
                        .clickable(plansAction(context))
                        .semantics { contentDescription = more },
                )
            }
        }
    }
}

@Composable
private fun PlanRow(p: PlanState, data: WidgetData, palettes: WidgetPalettes, trackWidth: androidx.compose.ui.unit.Dp) {
    val context = LocalContext.current
    val text = palettes.colour { it.text }
    val muted = palettes.colour { it.muted }
    val over = !p.isDormant && budgetStateOf(p) == BudgetStateUi.Exceeded
    val warn = !p.isDormant && budgetStateOf(p) == BudgetStateUi.Warning
    val barColor = when {
        over -> palettes.colour { it.danger }
        warn -> palettes.colour { it.warn }
        else -> palettes.colour { it.primary }
    }
    val detail = when {
        p.isDormant -> p.startsAt?.let { context.ws(R.string.w_starts_on, dateText(it, data.zone, data.locale)) }
            ?: context.ws(R.string.w_starts_next_cycle)
        over -> context.ws(R.string.w_over_cap)
        else -> context.leftText(data, p.remainingBytes)
    }
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clickable(planAction(context, p.plan.id))
            .semantics { contentDescription = context.ws(R.string.w_cd_plan_row, p.plan.name, detail) },
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            WText(p.plan.name, text, WidgetType.Label, bold = true, modifier = GlanceModifier.defaultWeight())
            WText(detail, if (over) barColor else muted, WidgetType.Caption)
        }
        if (!p.isDormant) {
            Spacer(GlanceModifier.height(2.dp))
            Box(modifier = GlanceModifier.width(trackWidth).height(4.dp).cornerRadius(2.dp).background(palettes.colour { it.track })) {
                Box(modifier = GlanceModifier.width(planBarWidth(p.fractionUsed, trackWidth)).height(4.dp).cornerRadius(2.dp).background(barColor)) {}
            }
        }
    }
}
