package io.github.khaledbahaaeldin.emberbyte.widget

import android.app.Application
import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Widgets read light/dark when they are drawn. From Android 12 the system redraws them when the phone flips;
 * on Android 10 and 11 they could keep the old colours until the next scheduled refresh. This notices the flip
 * (while the process lives, and at start-up for a flip that happened while it was not running) and asks for one
 * redraw. It is cheap: one stored boolean and a redraw only when the flag differs.
 *
 * Manifest receivers cannot get `ACTION_CONFIGURATION_CHANGED`, hence the process-level callback.
 */
internal object NightModeWatch {
    const val PREFS = "widget_night_mode"
    private const val KEY = "night"
    private const val TAG = "NightModeWatch"

    fun isNight(config: Configuration): Boolean =
        config.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    /** A redraw is wanted when the last flag we saw is known and differs from the current one. */
    fun shouldRefresh(stored: Boolean?, current: Boolean): Boolean = stored != null && stored != current

    /** Stores the current flag and says whether it flipped since the last one we saw. */
    fun check(context: Context, config: Configuration): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val stored = if (prefs.contains(KEY)) prefs.getBoolean(KEY, false) else null
        val current = isNight(config)
        if (stored != current) prefs.edit().putBoolean(KEY, current).apply()
        return shouldRefresh(stored, current)
    }

    /** Hooks the process for configuration changes and checks once now. [refresh] is the redraw. */
    fun install(
        app: Application,
        startConfig: Configuration = app.resources.configuration,
        refresh: () -> Unit = { defaultRefresh(app) },
    ) {
        if (check(app, startConfig)) refresh()
        app.registerComponentCallbacks(object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) {
                if (check(app, newConfig)) refresh()
            }

            @Deprecated("Required by the interface")
            override fun onLowMemory() = Unit
        })
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private fun defaultRefresh(app: Application) {
        scope.launch {
            try {
                WidgetUpdater.request(app, force = true)
            } catch (t: Throwable) {
                Log.w(TAG, "Could not redraw the widgets after the light/dark change", t)
            }
        }
    }
}
