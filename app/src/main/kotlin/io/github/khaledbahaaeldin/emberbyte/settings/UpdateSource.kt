package io.github.khaledbahaaeldin.emberbyte.settings

import androidx.compose.runtime.Composable
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import io.github.khaledbahaaeldin.emberbyte.R
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** Opened when the user wants to look for a newer version without an updater app. */
internal const val RELEASES_URL = "https://github.com/Khaledbahaaeldin/Emberbyte/releases/latest"

private val OBTAINIUM_PACKAGES = setOf(
    "dev.imranr.obtainium",
    "dev.imranr.obtainium.fdroid",
)

private val ORION_STORE_PACKAGES = setOf(
    "com.orion.store",
)

private val FDROID_PACKAGES = setOf(
    "org.fdroid.fdroid",
    "org.fdroid.basic",
    "org.fdroid.fdroid.privileged",
)

enum class UpdateSource(@StringRes val nameRes: Int) {
    Obtainium(R.string.update_source_obtainium),
    OrionStore(R.string.update_source_orion),
    FDroid(R.string.update_source_fdroid),
    Other(R.string.update_source_other),
    Unknown(R.string.update_source_unknown);

    val isKnownUpdater: Boolean
        get() = this == Obtainium || this == OrionStore || this == FDroid
}

/** The name shown to the user, in their language. */
val UpdateSource.displayName: String
    @Composable get() = stringResource(nameRes)

fun classifyInstaller(installerPackageName: String?): UpdateSource {
    val trimmed = installerPackageName?.trim()
    if (trimmed.isNullOrEmpty()) {
        return UpdateSource.Unknown
    }
    return when (trimmed) {
        in OBTAINIUM_PACKAGES -> UpdateSource.Obtainium
        in ORION_STORE_PACKAGES -> UpdateSource.OrionStore
        in FDROID_PACKAGES -> UpdateSource.FDroid
        else -> UpdateSource.Other
    }
}

object InstallSourceReader {

    internal fun readInstallerPackageName(
        pm: PackageManager,
        packageName: String,
        sdkInt: Int = Build.VERSION.SDK_INT,
    ): String? {
        return try {
            // Lint only understands a direct Build.VERSION.SDK_INT check, so it stays next to the injectable one.
            if (sdkInt >= Build.VERSION_CODES.R && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val info = pm.getInstallSourceInfo(packageName)
                val initiating = info.initiatingPackageName
                val installing = info.installingPackageName
                if (classifyInstaller(initiating).isKnownUpdater) {
                    initiating
                } else {
                    installing ?: initiating
                }
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(packageName)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun getInstallerPackageName(context: Context): String? {
        return try {
            readInstallerPackageName(context.packageManager, context.packageName)
        } catch (_: Exception) {
            null
        }
    }

    fun getUpdateSource(context: Context): UpdateSource {
        return classifyInstaller(getInstallerPackageName(context))
    }
}
