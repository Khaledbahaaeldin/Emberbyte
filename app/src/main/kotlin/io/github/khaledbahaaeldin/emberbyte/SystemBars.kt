package io.github.khaledbahaaeldin.emberbyte

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge

/**
 * Draws the system bars edge to edge with icons that match the APP theme (light, dark or system),
 * not the phone's setting.
 */
internal fun ComponentActivity.applySystemBars(darkTheme: Boolean) {
    val transparent = android.graphics.Color.TRANSPARENT
    val style = if (darkTheme) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
}
