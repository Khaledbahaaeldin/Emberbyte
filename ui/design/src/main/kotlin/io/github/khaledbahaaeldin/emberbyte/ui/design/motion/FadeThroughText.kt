package io.github.khaledbahaaeldin.emberbyte.ui.design.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalReduceMotion

/** Text that fades through to its new value: the old words leave, then the new ones arrive. */
@Composable
fun FadeThrough(value: String, modifier: Modifier = Modifier, content: @Composable (String) -> Unit) {
    if (LocalReduceMotion.current) {
        content(value)
        return
    }
    val motion = rememberEmberbyteMotion()
    AnimatedContent(
        targetState = value,
        modifier = modifier,
        transitionSpec = {
            fadeIn(motion.effects()) togetherWith fadeOut(motion.fastEffects()) using SizeTransform(clip = false) { _, _ -> motion.fastSpatial() }
        },
        label = "fadeThrough",
    ) { content(it) }
}
