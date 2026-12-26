package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import android.graphics.Bitmap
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
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import io.github.khaledbahaaeldin.emberbyte.EmberbyteApplication
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.nav.DeepLinks
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.WidgetType
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.EmberbytePalette
import java.time.Instant

/**
 * Top apps (spec 8.1): 4x2. Today's biggest data users. A row opens that app, the card opens Apps.
 */
class TopAppsWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetKind.TOP_APPS.sizes)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = (context.applicationContext as EmberbyteApplication).graph
        val data = loadWidgetData(graph, Instant.now(graph.clock), context)
        val config = WidgetConfigStore.read(context, id)
        val palettes = WidgetTheme.resolvePalettes(context, config)
        val budget = ImageBudget()
        val icons = loadAppIcons(graph, data.topApps.take(4))
        provideContent {
            WithAppearance(config, palettes) { appearanceConfig, appearancePalettes ->
                TopAppsLayout(data, appearancePalettes, appearanceConfig, budget, LocalSize.current, icons)
            }
        }
    }

    @Composable
    @VisibleForTesting
    internal fun TopAppsContent(
        data: WidgetData,
        palette: EmberbytePalette,
        budget: ImageBudget,
        size: DpSize,
        iconBitmaps: Map<String, Bitmap?> = emptyMap(),
        action: Action? = null,
        config: WidgetConfig = WidgetConfig(),
        palettes: WidgetPalettes = WidgetPalettes(palette, palette),
    ) {
        TopAppsLayout(data, palettes, config, budget, size, iconBitmaps, action)
    }
}

class TopAppsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TopAppsWidget()
}

@Composable
internal fun TopAppsLayout(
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
    val click = action ?: actionStartActivity(DeepLinks.intent(context, DeepLinks.APPS))
    val rows = if (size.height >= 150.dp) 4 else 3
    val apps = data.topApps.take(rows)
    val text = palettes.colour { it.text }
    val muted = palettes.colour { it.muted }
    val description = if (state == WidgetState.NO_ACCESS) {
        context.ws(R.string.w_cd_usage_blocked)
    } else {
        context.ws(R.string.w_top_apps) + ": " + apps.joinToString { it.label }
    }

    WidgetCard(
        kind = WidgetKind.TOP_APPS, config = config, palettes = palettes, budget = budget, size = size,
        tone = Tone.NORMAL, action = click, description = description, contentAlignment = Alignment.TopStart,
    ) {
        if (state == WidgetState.NO_ACCESS) {
            PermissionContent(palettes)
        } else Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                WText(context.ws(R.string.w_top_apps), text, WidgetType.Body, bold = true, modifier = GlanceModifier.defaultWeight())
                context.updatedText(data)?.let { WText(it, muted, WidgetType.Caption) }
            }
            Spacer(GlanceModifier.height(4.dp))
            if (apps.isEmpty()) {
                WText(context.ws(R.string.w_no_apps_yet), muted, WidgetType.Label)
            } else {
                for (app in apps) AppRow(app, iconBitmaps[app.packageName], palettes, budget, data.units)
            }
        }
    }
}
