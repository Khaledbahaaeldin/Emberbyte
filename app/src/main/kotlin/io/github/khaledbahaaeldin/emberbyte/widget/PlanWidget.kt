package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.text.TextAlign
import io.github.khaledbahaaeldin.emberbyte.EmberbyteApplication
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.WidgetType
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.EmberbytePalette
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.toArgb
import java.time.Instant

/**
 * Plan widget (spec 8.1): 2x2, shows how much of the front plan is used as progress along the outline of
 * the chosen shape. Tap opens that plan.
 */
class PlanWidget : GlanceAppWidget() {
    companion object {
        val SIZE_STANDARD = DpSize(110.dp, 110.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetKind.PLAN.sizes)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = (context.applicationContext as EmberbyteApplication).graph
        val data = loadWidgetData(graph, Instant.now(graph.clock), context)
        val config = WidgetConfigStore.read(context, id)
        val palettes = WidgetTheme.resolvePalettes(context, config)
        val budget = ImageBudget()

        provideContent {
            WithAppearance(config, palettes) { appearanceConfig, appearancePalettes ->
                PlanLayout(data, appearancePalettes, appearanceConfig, budget, LocalSize.current)
            }
        }
    }

    @Composable
    @VisibleForTesting
    internal fun PlanContent(
        data: WidgetData,
        palette: EmberbytePalette,
        budget: ImageBudget,
        size: DpSize,
        action: Action? = null,
        config: WidgetConfig = WidgetConfig(),
        palettes: WidgetPalettes = WidgetPalettes(palette, palette),
    ) {
        PlanLayout(data, palettes, config, budget, size, action)
    }
}

@Composable
internal fun PlanLayout(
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
    val shape = effectiveShape(WidgetKind.PLAN, size, config.shape)
    val click = action ?: when {
        state == WidgetState.NO_ACCESS -> homeAction(context)
        plan != null -> planAction(context, plan.plan.id)
        else -> plansAction(context)
    }
    val text = palettes.colour { tone.text(it) }
    val muted = palettes.colour { tone.muted(it) }
    val accent = palettes.colour { tone.accent(it) }
    val showName = shape == WidgetShape.ROUNDED
    val percent = plan?.let(::percentOf) ?: 0
    val caption = context.captionFor(data, state)

    val description = when (state) {
        WidgetState.NO_ACCESS -> context.ws(R.string.w_cd_usage_blocked)
        WidgetState.NO_PLAN -> context.ws(R.string.w_cd_no_plan)
        WidgetState.STARTS_LATER -> context.ws(R.string.w_cd_dashed_starts, plan?.plan?.name ?: "", caption)
        WidgetState.OVER_CAP -> context.ws(R.string.w_cd_plan, plan?.plan?.name ?: "", caption)
        else -> context.ws(R.string.w_cd_plan, plan?.plan?.name ?: "", context.ws(R.string.w_percent_used, percent) + ", " + caption)
    }

    val overlay: (@Composable () -> Unit)? = if (plan != null && (state == WidgetState.OK || state == WidgetState.NEARLY_OUT || state == WidgetState.OVER_CAP)) {
        {
            val p = palettes.forContext(context)
            val bmp = try {
                WidgetShapes.outlineProgress(context, shape, size, plan.fractionUsed, p.track.toArgb(), tone.accent(p).toArgb())
                    .takeIf { budget.add(it) }
            } catch (_: Throwable) {
                null
            }
            if (bmp != null) {
                Image(
                    provider = ImageProvider(bmp),
                    contentDescription = null,
                    modifier = GlanceModifier.fillMaxSize(),
                    contentScale = if (shape in CENTRED_SHAPES) ContentScale.Fit else ContentScale.FillBounds,
                )
            }
        }
    } else null

    WidgetCard(
        kind = WidgetKind.PLAN, config = config, palettes = palettes, budget = budget, size = size,
        tone = tone, action = click, description = description, overlay = overlay,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
            when (state) {
                WidgetState.NO_ACCESS -> PermissionContent(palettes, tone)
                WidgetState.NO_PLAN -> {
                    WText(context.ws(R.string.w_no_plan), text, WidgetType.Title, bold = true, maxLines = 2, align = TextAlign.Center)
                    Spacer(GlanceModifier.height(6.dp))
                    Pill(context.ws(R.string.w_set_up), palettes)
                }
                WidgetState.STARTS_LATER -> {
                    if (plan != null) WText(plan.plan.name, text, WidgetType.UnitSmall, bold = true)
                    WText(caption, muted, WidgetType.Label, maxLines = 2, align = TextAlign.Center)
                }
                else -> {
                    WText(context.ws(R.string.w_percent, percent), accent, WidgetType.Metric, bold = true)
                    if (showName && plan != null) WText(plan.plan.name, text, WidgetType.Label, bold = true)
                    WText(caption, muted, WidgetType.Caption, maxLines = 2, align = TextAlign.Center)
                    context.updatedText(data)?.let { WText(it, muted, WidgetType.Caption) }
                }
            }
        }
    }
}
