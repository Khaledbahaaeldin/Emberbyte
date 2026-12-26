package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import io.github.khaledbahaaeldin.emberbyte.EmberbyteApplication
import java.time.Instant

/**
 * Kept for backwards compatibility so that an already placed Hero widget
 * continues to function after upgrading to the expressive redesign (Contract 13.7, Task E3).
 *
 * Renders the modern Today layout while keeping the original receiver class name.
 */
class HeroWidget : GlanceAppWidget() {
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

    @androidx.annotation.VisibleForTesting
    @androidx.compose.runtime.Composable
    internal fun HeroContent(
        data: WidgetData,
        palette: io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.EmberbytePalette,
        budget: ImageBudget,
        size: DpSize,
        action: androidx.glance.action.Action? = null,
        config: WidgetConfig = WidgetConfig(),
        palettes: WidgetPalettes = WidgetPalettes(palette, palette),
    ) {
        TodayLayout(data, palettes, config, budget, size, action)
    }
}

/**
 * Original receiver component name kept in AndroidManifest.xml.
 */
class HeroWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HeroWidget()
}
