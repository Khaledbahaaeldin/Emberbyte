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
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import io.github.khaledbahaaeldin.emberbyte.EmberbyteApplication
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.home.toByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.formatBytes
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.WidgetType
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.EmberbytePalette
import java.time.Instant

/**
 * Overview widget (spec 8.1, the "Bento" widget): 4x2, Today, the front plan and the network split as tiles.
 * The Today tile opens Home, the plan tile opens that plan.
 */
class BentoWidget : GlanceAppWidget() {
    companion object {
        val SIZE_COMPACT = DpSize(180.dp, 110.dp)
        val SIZE_STANDARD = DpSize(260.dp, 140.dp)
        val SIZE_4X2 = DpSize(280.dp, 180.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetKind.OVERVIEW.sizes)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = (context.applicationContext as EmberbyteApplication).graph
        val data = loadWidgetData(graph, Instant.now(graph.clock), context)
        val config = WidgetConfigStore.read(context, id)
        val palettes = WidgetTheme.resolvePalettes(context, config)
        val budget = ImageBudget()

        provideContent {
            WithAppearance(config, palettes) { appearanceConfig, appearancePalettes ->
                BentoLayout(data, appearancePalettes, appearanceConfig, budget, LocalSize.current)
            }
        }
    }

    @Composable
    @VisibleForTesting
    internal fun BentoContent(
        data: WidgetData,
        palette: EmberbytePalette,
        budget: ImageBudget,
        size: DpSize,
        action: Action? = null,
        config: WidgetConfig = WidgetConfig(),
        palettes: WidgetPalettes = WidgetPalettes(palette, palette),
    ) {
        BentoLayout(data, palettes, config, budget, size, action)
    }
}

class BentoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BentoWidget()
}

@Composable
internal fun BentoLayout(
    data: WidgetData,
    palettes: WidgetPalettes,
    config: WidgetConfig,
    budget: ImageBudget,
    size: DpSize,
    action: Action? = null,
) {
    val context = LocalContext.current
    val state = stateOf(data)
    val plan = data.plan
    val wide = size.width >= 220.dp
    val homeClick = action ?: homeAction(context)
    val planClick = action ?: if (plan != null) planAction(context, plan.plan.id) else plansAction(context)

    val today = formatBytes(data.todayBytes, data.units.toByteUnits())
    val planTone = toneOf(state)
    val stale = isStale(data)
    val textOnSurface = palettes.colour { it.text }
    val mutedOnSurface = palettes.colour { it.muted }
    val figure = if (stale) mutedOnSurface else palettes.colour { it.primary }
    val caption = context.captionFor(data, state)
    val percent = plan?.let(::percentOf) ?: 0

    val description = if (state == WidgetState.NO_ACCESS) {
        context.ws(R.string.w_cd_usage_blocked)
    } else {
        context.ws(R.string.w_used_today, "${today.value} ${today.unit}") + ". " + caption
    }

    WidgetCard(
        kind = WidgetKind.OVERVIEW, config = config, palettes = palettes, budget = budget, size = size,
        tone = Tone.NORMAL, action = homeClick, description = description,
        fillOf = { it.surface2 }, padding = 8.dp, contentAlignment = Alignment.TopStart,
    ) {
        if (state == WidgetState.NO_ACCESS) {
            PermissionContent(palettes)
        } else Row(modifier = GlanceModifier.fillMaxSize()) {
            // Today tile
            Tile(palettes.colour { it.surface }, GlanceModifier.defaultWeight().fillMaxHeight().clickable(homeClick)) {
                Column(modifier = GlanceModifier.fillMaxSize().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    WText(context.ws(R.string.w_today), mutedOnSurface, WidgetType.Label)
                    Row(verticalAlignment = Alignment.Bottom) {
                        WText(today.value, figure, WidgetType.HeroToday, bold = true)
                        Spacer(GlanceModifier.width(3.dp))
                        WText(today.unit, figure, WidgetType.UnitSmall, bold = true)
                    }
                    context.updatedText(data)?.let { WText(it, mutedOnSurface, WidgetType.Caption) }
                }
            }
            Spacer(GlanceModifier.width(6.dp))
            // Plan tile, filled by its state
            Tile(palettes.colour { planTone.fill(it) }, GlanceModifier.defaultWeight().fillMaxHeight().clickable(planClick)) {
                Column(modifier = GlanceModifier.fillMaxSize().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val ink = palettes.colour { planTone.text(it) }
                    val soft = palettes.colour { planTone.muted(it) }
                    when (state) {
                        WidgetState.NO_PLAN -> {
                            WText(context.ws(R.string.w_no_plan), ink, WidgetType.Title, bold = true, maxLines = 2)
                            Spacer(GlanceModifier.height(4.dp))
                            Pill(context.ws(R.string.w_set_up), palettes)
                        }
                        WidgetState.STARTS_LATER -> {
                            plan?.let { WText(it.plan.name, ink, WidgetType.UnitSmall, bold = true) }
                            WText(caption, soft, WidgetType.Label, maxLines = 2)
                        }
                        else -> {
                            WText(context.ws(R.string.w_percent, percent), palettes.colour { planTone.accent(it) }, WidgetType.Metric, bold = true)
                            plan?.let { WText(it.plan.name, ink, WidgetType.Label, bold = true) }
                            WText(caption, soft, WidgetType.Caption, maxLines = 2)
                        }
                    }
                }
            }
            if (wide) {
                Spacer(GlanceModifier.width(6.dp))
                Tile(palettes.colour { it.surface }, GlanceModifier.defaultWeight().fillMaxHeight().clickable(homeClick)) {
                    Column(
                        modifier = GlanceModifier.fillMaxSize().padding(10.dp)
                            .semantics { contentDescription = context.ws(R.string.w_mobile_value, bytesText(data.mobileBytes, data.units)) + ", " + context.ws(R.string.w_wifi_value, bytesText(data.wifiBytes, data.units)) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WText(context.ws(R.string.w_mobile), mutedOnSurface, WidgetType.Caption)
                        WText(bytesText(data.mobileBytes, data.units), textOnSurface, WidgetType.Title, bold = true)
                        Spacer(GlanceModifier.height(4.dp))
                        WText(context.ws(R.string.w_wifi), mutedOnSurface, WidgetType.Caption)
                        WText(bytesText(data.wifiBytes, data.units), textOnSurface, WidgetType.Title, bold = true)
                    }
                }
            }
        }
    }
}
