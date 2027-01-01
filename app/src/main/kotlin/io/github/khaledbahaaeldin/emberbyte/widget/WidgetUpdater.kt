package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.updateAll

object WidgetUpdater {
    @VisibleForTesting
    var minIntervalMs: Long = 5_000L

    @VisibleForTesting
    var lastUpdateMs: Long = 0L

    suspend fun request(
        context: Context,
        force: Boolean = false,
        clock: () -> Long = { System.currentTimeMillis() }
    ): Boolean {
        val now = clock()
        if (!force && now - lastUpdateMs < minIntervalMs) {
            return false
        }
        lastUpdateMs = now
        updateAll(context)
        return true
    }

    /** Every widget this app can have placed, the legacy Hero included. A provider missing here never refreshes. */
    internal fun widgets(): List<GlanceAppWidget> = listOf(
        TodayWidget(), PlanWidget(), HeroWidget(), BentoWidget(), DashboardWidget(),
        AllowanceWidget(), DataBarWidget(), WeekWidget(), TopAppsWidget(), PlansWidget(),
    )

    suspend fun updateAll(context: Context) {
        for (widget in widgets()) widget.updateAll(context)
    }
}
