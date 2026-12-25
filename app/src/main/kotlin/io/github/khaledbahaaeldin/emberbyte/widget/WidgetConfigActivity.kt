package io.github.khaledbahaaeldin.emberbyte.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.github.khaledbahaaeldin.emberbyte.EmberbyteApplication
import io.github.khaledbahaaeldin.emberbyte.data.Settings
import io.github.khaledbahaaeldin.emberbyte.themeSpecOf
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteSurface
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Shape, theme and mode for one widget (spec 8.2). Android 12+ adds the widget with the defaults and opens
 * this on long-press; Android 10 and 11 open it when the widget is added.
 *
 * The result is CANCELED from the first line on, so backing out adds nothing. Save writes the Glance state
 * of this widget only and redraws only this widget.
 */
class WidgetConfigActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var receiverClass: String? = null
    private var model by mutableStateOf<WidgetConfigModel?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(Activity.RESULT_CANCELED, resultIntent())
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val manager = AppWidgetManager.getInstance(this)
        val className = manager.getAppWidgetInfo(appWidgetId)?.provider?.className
        val kind = className?.let(::kindOfReceiver)
        if (className == null || kind == null) {
            finish()
            return
        }
        receiverClass = className
        val options = manager.getAppWidgetOptions(appWidgetId)
        val size = configSize(
            kind,
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0),
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0),
        )
        lifecycleScope.launch {
            val saved = try {
                WidgetConfigStore.read(this@WidgetConfigActivity, GlanceAppWidgetManager(this@WidgetConfigActivity).getGlanceIdBy(appWidgetId))
            } catch (t: Throwable) {
                Log.w(TAG, "Could not read the saved widget settings, starting from the defaults", t)
                WidgetConfig()
            }
            model = WidgetConfigModel(kind, size, saved)
        }

        enableEdgeToEdge()
        val graph = (application as EmberbyteApplication).graph
        val label = getString(labelOf(kind))
        setContent {
            val settings by graph.settingsState.collectAsStateWithLifecycle()
            val current = settings ?: Settings()
            val spec = themeSpecOf(current, isSystemInDarkTheme())
            EmberbyteTheme(spec = spec) {
                EmberbyteSurface {
                    model?.let { m ->
                        WidgetConfigScreen(
                            model = m,
                            title = label,
                            appThemeMode = current.themeMode,
                            onSave = { lifecycleScope.launch { save(m.config) } },
                            onCancel = { finish() },
                        )
                    }
                }
            }
        }
    }

    private fun resultIntent() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)

    /** Writes this widget's settings, redraws only this widget, answers OK and closes. */
    internal suspend fun save(config: WidgetConfig) {
        val glanceId = GlanceAppWidgetManager(this).getGlanceIdBy(appWidgetId)
        WidgetConfigStore.write(this, glanceId, config)
        val widget = receiverClass?.let(::glanceWidgetOf)
        if (widget != null) {
            // A redraw that hangs must not keep the screen open: the state is saved either way.
            val done = withTimeoutOrNull(REDRAW_TIMEOUT_MS) {
                try {
                    widget.update(this@WidgetConfigActivity, glanceId)
                } catch (t: Throwable) {
                    Log.w(TAG, "Saved, but redrawing the widget failed", t)
                }
            }
            if (done == null) Log.w(TAG, "Saved, but the redraw took too long; it will catch up on the next refresh")
        }
        setResult(Activity.RESULT_OK, resultIntent())
        finish()
    }

    private companion object {
        const val TAG = "WidgetConfig"
        const val REDRAW_TIMEOUT_MS = 5_000L
    }
}
