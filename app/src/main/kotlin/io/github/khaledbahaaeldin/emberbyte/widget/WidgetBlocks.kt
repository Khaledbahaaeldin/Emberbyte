package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.Emittable
import kotlinx.coroutines.launch

/**
 * Test harness function: renders a Glance @Composable hierarchy into an [Emittable] root tree
 * so unit tests can inspect semantic properties, content descriptions, and modifiers.
 */
@androidx.annotation.VisibleForTesting
@android.annotation.SuppressLint("RestrictedApi")
fun renderGlanceTree(
    context: Context,
    size: DpSize = DpSize(200.dp, 200.dp),
    content: @Composable () -> Unit
): Emittable = kotlinx.coroutines.runBlocking {
    kotlinx.coroutines.withTimeout(10_000) {
        val root = androidx.glance.appwidget.RemoteViewsRoot(maxDepth = 20)
        val applier = androidx.glance.Applier(root)
        val clock = androidx.compose.runtime.BroadcastFrameClock()
        val recomposer = androidx.compose.runtime.Recomposer(coroutineContext + clock)
        val job = launch(clock, start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            recomposer.runRecomposeAndApplyChanges()
        }
        val composition = androidx.compose.runtime.Composition(applier, recomposer)
        composition.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.glance.LocalContext provides context,
                androidx.glance.LocalSize provides size
            ) {
                content()
            }
        }
        // Let effects (produceState and the like) finish and their recompositions land.
        repeat(5) { n -> kotlinx.coroutines.delay(20)
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            clock.sendFrame(n.toLong()) }
        recomposer.cancel()
        recomposer.close()
        job.cancel()
        root
    }
}

@androidx.annotation.VisibleForTesting
@android.annotation.SuppressLint("RestrictedApi")
fun renderGlanceTree(
    context: Context,
    content: @Composable () -> Unit
): Emittable = renderGlanceTree(context, DpSize(200.dp, 200.dp), content)
