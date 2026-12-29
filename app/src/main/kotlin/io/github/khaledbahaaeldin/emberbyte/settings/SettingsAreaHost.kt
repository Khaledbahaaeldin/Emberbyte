package io.github.khaledbahaaeldin.emberbyte.settings

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import io.github.khaledbahaaeldin.emberbyte.ui.design.motion.rememberEmberbyteMotion
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalReduceMotion
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/**
 * Moves between the settings hub (`null`) and one of its pages: a page slides in over the hub and back out the same
 * way, and the system back gesture drags that movement with the finger.
 */
@Composable
internal fun SettingsAreaHost(
    area: SettingsArea?,
    onBack: () -> Unit,
    backEnabled: Boolean,
    content: @Composable (SettingsArea?) -> Unit,
) {
    val reduce = LocalReduceMotion.current
    val motion = rememberEmberbyteMotion()
    val sign = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val state = remember { SeekableTransitionState(area) }
    val transition = rememberTransition(state, label = "settingsArea")
    val scope = rememberCoroutineScope()

    LaunchedEffect(area) { state.animateTo(area) }

    PredictiveBackHandler(enabled = backEnabled && area != null) { progress ->
        try {
            progress.collect { if (!reduce) state.seekTo(it.progress, targetState = null) }
            onBack()
        } catch (e: CancellationException) {
            scope.launch { state.animateTo(area) }
            throw e
        }
    }

    // With reduced motion there is no transition at all, so the old page is gone in the same frame.
    if (reduce) {
        content(area)
        return
    }
    transition.AnimatedContent(
        transitionSpec = {
            val into = if (targetState != null) 1 else -1
            (slideInHorizontally(motion.spatial()) { it / 4 * into * sign } + fadeIn(motion.effects())) togetherWith
                (slideOutHorizontally(motion.spatial()) { -it / 4 * into * sign } + fadeOut(motion.effects()))
        },
    ) { content(it) }
}

/** The search overlay drops in from the top of the settings screen and leaves the same way. */
@Composable
internal fun SettingsSearchHost(open: Boolean, content: @Composable () -> Unit) {
    val reduce = LocalReduceMotion.current
    val motion = rememberEmberbyteMotion()
    AnimatedVisibility(
        visible = open,
        enter = if (reduce) EnterTransition.None else fadeIn(motion.effects()) + slideInVertically(motion.spatial()) { -it / 12 },
        exit = if (reduce) ExitTransition.None else fadeOut(motion.effects()) + slideOutVertically(motion.spatial()) { -it / 12 },
    ) { content() }
}
