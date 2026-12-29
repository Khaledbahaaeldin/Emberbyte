package io.github.khaledbahaaeldin.emberbyte.widget

import io.github.khaledbahaaeldin.emberbyte.ui.design.format.localDigits
import android.content.Context
import android.graphics.Bitmap
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import io.github.khaledbahaaeldin.emberbyte.EmberbyteApplication
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.data.UnitSystem
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppUsage
import io.github.khaledbahaaeldin.emberbyte.home.toByteUnits
import io.github.khaledbahaaeldin.emberbyte.nav.DeepLinks
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.formatBytes
import io.github.khaledbahaaeldin.emberbyte.ui.design.shapes.shapeFor
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.WidgetType
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.EmberbytePalette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Dashboard widget (spec 8.1): 4x4. Header, today and the front plan, the last 7 days and the top apps.
 * Every block opens its own screen. Responsive: it drops the chart and then the apps as it gets smaller.
 */
class DashboardWidget : GlanceAppWidget() {
    companion object {
        val SIZE_COMPACT = DpSize(200.dp, 110.dp)
        val SIZE_MEDIUM = DpSize(240.dp, 180.dp)
        val SIZE_4X4 = DpSize(260.dp, 260.dp)

        fun resolveIcons(
            apps: List<AppUsage>,
            iconLoader: (String) -> Bitmap?,
        ): Map<String, Bitmap?> {
            val result = mutableMapOf<String, Bitmap?>()
            for (app in apps) {
                if (app.packageName.startsWith("uid:") || app.packageName.isBlank()) {
                    result[app.packageName] = null
                } else {
                    result[app.packageName] = iconLoader(app.packageName)
                }
            }
            return result
        }
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetKind.DASHBOARD.sizes)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = (context.applicationContext as EmberbyteApplication).graph
        val data = loadWidgetData(graph, Instant.now(graph.clock), context)
        val config = WidgetConfigStore.read(context, id)
        val palettes = WidgetTheme.resolvePalettes(context, config)
        val budget = ImageBudget()
        val icons = loadAppIcons(graph, data.topApps.take(3))

        provideContent {
            WithAppearance(config, palettes) { appearanceConfig, appearancePalettes ->
                DashboardLayout(data, appearancePalettes, appearanceConfig, budget, LocalSize.current, icons)
            }
        }
    }

    @Composable
    @VisibleForTesting
    internal fun DashboardContent(
        data: WidgetData,
        palette: EmberbytePalette,
        budget: ImageBudget,
        size: DpSize,
        iconBitmaps: Map<String, Bitmap?> = emptyMap(),
        action: Action? = null,
        config: WidgetConfig = WidgetConfig(),
        palettes: WidgetPalettes = WidgetPalettes(palette, palette),
    ) {
        DashboardLayout(data, palettes, config, budget, size, iconBitmaps, action)
    }
}

/** Icons for the first few apps; a pseudo app (uid:...) never asks for one. */
internal suspend fun loadAppIcons(graph: io.github.khaledbahaaeldin.emberbyte.AppGraph, apps: List<AppUsage>): Map<String, Bitmap?> {
    val icons = mutableMapOf<String, Bitmap?>()
    for (app in apps) {
        icons[app.packageName] = if (!app.packageName.startsWith("uid:") && app.packageName.isNotBlank()) {
            graph.appIcons.icon(app.packageName)?.asAndroidBitmap()
        } else null
    }
    return icons
}

/** One app: icon, name and bytes. Tapping opens that app. */
@Composable
internal fun AppRow(
    app: AppUsage,
    icon: Bitmap?,
    palettes: WidgetPalettes,
    budget: ImageBudget,
    units: UnitSystem,
    action: Action? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val context = LocalContext.current
    val click = action ?: actionStartActivity(DeepLinks.intent(context, DeepLinks.app(app.packageName)))
    val bytes = bytesText(app.totalBytes, units)
    val bmp = try {
        WidgetImages.appIcon(icon, shapeFor(app.packageName), app.label, 48, palettes.forContext(context)).takeIf { budget.add(it) }
    } catch (_: Throwable) {
        null
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clickable(click)
            .semantics { contentDescription = context.ws(R.string.w_cd_app_row, app.label, bytes) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (bmp != null) {
            Image(provider = ImageProvider(bmp), contentDescription = null, modifier = GlanceModifier.size(22.dp))
            Spacer(GlanceModifier.width(8.dp))
        }
        WText(app.label, palettes.colour { it.text }, WidgetType.Label, bold = true, modifier = GlanceModifier.defaultWeight())
        WText(bytes, palettes.colour { it.muted }, WidgetType.Caption)
    }
}

@android.annotation.SuppressLint("NonObservableLocale")
@Composable
internal fun DashboardLayout(
    data: WidgetData,
    palettes: WidgetPalettes,
    config: WidgetConfig,
    budget: ImageBudget,
    size: DpSize,
    iconBitmaps: Map<String, Bitmap?> = emptyMap(),
    action: Action? = null,
) {
    val context = LocalContext.current
    val state = stateOf(data)
    val plan = data.plan
    val homeClick = action ?: homeAction(context)
    val planClick = action ?: if (plan != null) planAction(context, plan.plan.id) else plansAction(context)
    val historyClick = action ?: historyAction(context)
    val today = formatBytes(data.todayBytes, data.units.toByteUnits())
    val showChart = size.height >= 240.dp
    val showApps = size.height >= 160.dp
    val text = palettes.colour { it.text }
    val muted = palettes.colour { it.muted }
    val figure = if (isStale(data)) muted else palettes.colour { it.primary }
    val planTone = toneOf(state)
    val caption = context.captionFor(data, state)
    val dateLabel = localDigits(DateTimeFormatter.ofPattern("d MMM", data.locale).format(data.now.atZone(data.zone)))

    val description = if (state == WidgetState.NO_ACCESS) {
        context.ws(R.string.w_cd_usage_blocked)
    } else {
        context.ws(R.string.w_used_today, "${today.value} ${today.unit}") + ". " + caption
    }

    WidgetCard(
        kind = WidgetKind.DASHBOARD, config = config, palettes = palettes, budget = budget, size = size,
        tone = Tone.NORMAL, action = homeClick, description = description,
        contentAlignment = Alignment.TopStart,
    ) {
        if (state == WidgetState.NO_ACCESS) {
            PermissionContent(palettes)
        } else Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                WText(context.getString(R.string.app_name), palettes.colour { it.primary }, WidgetType.Body, bold = true, modifier = GlanceModifier.defaultWeight())
                WText(dateLabel, muted, WidgetType.Caption)
            }
            Spacer(GlanceModifier.height(4.dp))
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = GlanceModifier.defaultWeight().clickable(homeClick)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        WText(today.value, figure, WidgetType.HeroCompact, bold = true)
                        Spacer(GlanceModifier.width(3.dp))
                        WText(today.unit, figure, WidgetType.UnitSmall, bold = true)
                    }
                    context.updatedText(data)?.let { WText(it, muted, WidgetType.Caption) }
                }
                Column(modifier = GlanceModifier.clickable(planClick), horizontalAlignment = Alignment.End) {
                    when (state) {
                        WidgetState.NO_PLAN -> WText(context.ws(R.string.w_no_plan), text, WidgetType.Label, bold = true)
                        WidgetState.STARTS_LATER -> {
                            plan?.let { WText(it.plan.name, text, WidgetType.Label, bold = true) }
                            WText(caption, muted, WidgetType.Caption)
                        }
                        else -> {
                            val tint = if (planTone == Tone.NORMAL) palettes.colour { it.primary } else palettes.colour { if (planTone == Tone.WARN) it.warn else it.danger }
                            WText(context.ws(R.string.w_percent, plan?.let(::percentOf) ?: 0), tint, WidgetType.Title, bold = true)
                            WText(caption, muted, WidgetType.Caption)
                        }
                    }
                }
            }

            if (showChart) {
                Spacer(GlanceModifier.height(8.dp))
                WText(context.ws(R.string.w_last_7_days), muted, WidgetType.Caption)
                val chart = try {
                    WidgetImages.chart(data.week.map { it.bytes }, palettes.forContext(context), 360, 90).takeIf { budget.add(it) }
                } catch (_: Throwable) {
                    null
                }
                if (chart != null) {
                    Image(
                        provider = ImageProvider(chart),
                        contentDescription = context.ws(R.string.w_cd_week_chart),
                        modifier = GlanceModifier.fillMaxWidth().height(48.dp).clickable(historyClick),
                    )
                }
            }

            if (showApps) {
                Spacer(GlanceModifier.height(8.dp))
                for (app in data.topApps.take(3)) {
                    AppRow(app, iconBitmaps[app.packageName], palettes, budget, data.units, action)
                }
            }
        }
    }
}
