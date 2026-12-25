package io.github.khaledbahaaeldin.emberbyte.sampler

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.net.toUri

object DataSettingsIntent {
    /** Where the shortcut leads. [appInfoOnly] is true when this phone has no data-restriction page and the plain app info page is used. */
    data class Target(val intent: Intent, val appInfoOnly: Boolean)

    /** The plain app-info page: the fallback when the data-restriction page is missing or fails to open. */
    fun appInfo(packageName: String): Intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        "package:$packageName".toUri(),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Opens [intent]; if the phone cannot open it after all, the app-info page is the fallback, and with no settings screen at all nothing happens. */
    fun launch(context: Context, intent: Intent, packageName: String) {
        try {
            context.startActivity(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            try {
                context.startActivity(appInfo(packageName))
            } catch (_: android.content.ActivityNotFoundException) {
                // No settings screen at all; nothing to do.
            }
        }
    }

    fun forPackage(context: Context, packageName: String): Intent = resolve(context, packageName).intent

    fun resolve(context: Context, packageName: String): Target {
        val target = Intent(
            Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS,
            "package:$packageName".toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return if (target.resolveActivity(context.packageManager) != null) {
            Target(target, appInfoOnly = false)
        } else {
            Target(appInfo(packageName), appInfoOnly = true)
        }
    }
}
