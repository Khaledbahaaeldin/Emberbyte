package io.github.khaledbahaaeldin.emberbyte.widget

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidget
import io.github.khaledbahaaeldin.emberbyte.data.ThemeMode
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.ThemePresets

/** What the configuration screen is editing. Plain state, so the rules are testable without a screen. */
internal class WidgetConfigModel(val kind: WidgetKind, val size: DpSize, initial: WidgetConfig) {
    var config by mutableStateOf(initial)
        private set

    /** Only the shapes this widget can draw at its current size (spec 8.3). */
    val shapes: List<WidgetShape> = allowedShapes(kind, size)

    /** The shape drawn right now: a saved shape that no longer fits shows its fallback, and stays saved. */
    val shownShape: WidgetShape get() = effectiveShape(kind, size, config.shape)

    /** "Same as app" first, then the twelve presets. */
    val themeIds: List<String> = listOf(WidgetConfig.APP_THEME) + ThemePresets.map { it.id }

    fun selectShape(shape: WidgetShape) {
        if (shape in shapes) config = config.copy(shape = shape)
    }

    fun selectTheme(id: String) {
        if (id in themeIds) config = config.copy(themeId = id)
    }

    fun selectMode(mode: WidgetMode) {
        config = config.copy(mode = mode)
    }

    /** The mode to highlight: the one chosen, else the app's own with the app theme, else Auto (spec 8.2). */
    fun shownMode(appThemeMode: ThemeMode): WidgetMode = config.mode ?: when {
        config.themeId != WidgetConfig.APP_THEME -> WidgetMode.AUTO
        appThemeMode == ThemeMode.LIGHT -> WidgetMode.LIGHT
        appThemeMode == ThemeMode.DARK -> WidgetMode.DARK
        else -> WidgetMode.AUTO
    }
}

private const val PACKAGE = "io.github.khaledbahaaeldin.emberbyte.widget."

/** The widget a provider (receiver) class belongs to. The legacy Hero draws Today. */
internal fun kindOfReceiver(className: String): WidgetKind? = when (className.removePrefix(PACKAGE)) {
    "TodayWidgetReceiver", "HeroWidgetReceiver" -> WidgetKind.TODAY
    "PlanWidgetReceiver" -> WidgetKind.PLAN
    "BentoWidgetReceiver" -> WidgetKind.OVERVIEW
    "DashboardWidgetReceiver" -> WidgetKind.DASHBOARD
    "AllowanceWidgetReceiver" -> WidgetKind.ALLOWANCE
    "DataBarWidgetReceiver" -> WidgetKind.DATA_BAR
    "WeekWidgetReceiver" -> WidgetKind.WEEK
    "TopAppsWidgetReceiver" -> WidgetKind.TOP_APPS
    "PlansWidgetReceiver" -> WidgetKind.ALL_PLANS
    else -> null
}

/** The Glance widget to update for a provider class, so only that widget is redrawn. */
internal fun glanceWidgetOf(className: String): GlanceAppWidget? = when (className.removePrefix(PACKAGE)) {
    "HeroWidgetReceiver" -> HeroWidget()
    "TodayWidgetReceiver" -> TodayWidget()
    "PlanWidgetReceiver" -> PlanWidget()
    "BentoWidgetReceiver" -> BentoWidget()
    "DashboardWidgetReceiver" -> DashboardWidget()
    "AllowanceWidgetReceiver" -> AllowanceWidget()
    "DataBarWidgetReceiver" -> DataBarWidget()
    "WeekWidgetReceiver" -> WeekWidget()
    "TopAppsWidgetReceiver" -> TopAppsWidget()
    "PlansWidgetReceiver" -> PlansWidget()
    else -> null
}

/**
 * The size the widget has now, from the options the launcher gives, or its default size when the launcher
 * has not said (Today is a 2x2 by default, the others their smallest size).
 */
internal fun configSize(kind: WidgetKind, minWidthDp: Int, minHeightDp: Int): DpSize {
    if (minWidthDp > 0 && minHeightDp > 0) return DpSize(minWidthDp.dp, minHeightDp.dp)
    return if (kind == WidgetKind.TODAY) DpSize(110.dp, 110.dp) else kind.sizes.minBy { it.width.value * it.height.value }
}

/** The name the picker shows for a widget, which is also the title of its settings screen. */
@androidx.annotation.StringRes
internal fun labelOf(kind: WidgetKind): Int = when (kind) {
    WidgetKind.TODAY -> io.github.khaledbahaaeldin.emberbyte.R.string.widget_hero_label
    WidgetKind.PLAN -> io.github.khaledbahaaeldin.emberbyte.R.string.widget_plan_label
    WidgetKind.OVERVIEW -> io.github.khaledbahaaeldin.emberbyte.R.string.w_label_overview
    WidgetKind.DASHBOARD -> io.github.khaledbahaaeldin.emberbyte.R.string.widget_dashboard_label
    WidgetKind.ALLOWANCE -> io.github.khaledbahaaeldin.emberbyte.R.string.w_label_allowance
    WidgetKind.DATA_BAR -> io.github.khaledbahaaeldin.emberbyte.R.string.w_label_data_bar
    WidgetKind.WEEK -> io.github.khaledbahaaeldin.emberbyte.R.string.w_label_week
    WidgetKind.TOP_APPS -> io.github.khaledbahaaeldin.emberbyte.R.string.w_label_top_apps
    WidgetKind.ALL_PLANS -> io.github.khaledbahaaeldin.emberbyte.R.string.w_label_all_plans
}
