package io.github.khaledbahaaeldin.emberbyte.apps

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import io.github.khaledbahaaeldin.emberbyte.ui.design.motion.rememberEmberbyteMotion
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalEmberbytePalette

/** How one button of a connected group looks now, part-way through a change of choice. */
internal class SegmentStyle(val weight: Float, val container: Color, val content: Color)

/** Shared by the period buttons and the app-detail range buttons, so the two move alike. */
@Composable
internal fun rememberSegmentStyle(selected: Boolean): SegmentStyle {
    val palette = LocalEmberbytePalette.current
    val motion = rememberEmberbyteMotion()
    val weight by animateFloatAsState(if (selected) 1.25f else 1f, motion.fastSpatial(), label = "segmentWeight")
    val container by animateColorAsState(if (selected) palette.primary else palette.text.copy(alpha = 0.09f), motion.effects(), label = "segmentContainer")
    val content by animateColorAsState(if (selected) palette.onPrimary else palette.text, motion.effects(), label = "segmentContent")
    // A spring may overshoot below zero, which a layout weight does not accept.
    return SegmentStyle(weight.coerceAtLeast(0.1f), container, content)
}
