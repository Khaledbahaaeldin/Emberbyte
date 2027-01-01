package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.Emittable
import kotlinx.coroutines.launch

/** Most frames [renderGlanceTree] advances while it waits for the tree to stop changing. */
private const val MAX_SETTLE_FRAMES = 40

/** Consecutive frames with an identical tree that count as "settled". */
private const val STABLE_FRAMES = 3

/**
 * Test harness function: renders a Glance @Composable hierarchy into an [Emittable] root tree
 * so unit tests can inspect semantic properties, content descriptions, and modifiers.
 *
 * The tree is advanced frame by frame, without real-time waits, until it has not changed for
 * [STABLE_FRAMES] frames in a row (or [MAX_SETTLE_FRAMES] is reached), so effects such as `produceState`
 * have landed. [afterFirstSettle] runs once the first composition has settled, then the tree settles
 * again: use it to change state a composition reads, such as a `mutableStateOf` behind `LocalState`.
 */
@androidx.annotation.VisibleForTesting
@android.annotation.SuppressLint("RestrictedApi")
fun renderGlanceTree(
    context: Context,
    size: DpSize = DpSize(200.dp, 200.dp),
    afterFirstSettle: (() -> Unit)? = null,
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
        var frame = 0L
        suspend fun settle() {
            var previous: String? = null
            var stable = 0
            repeat(MAX_SETTLE_FRAMES) {
                kotlinx.coroutines.yield()
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                clock.sendFrame(frame++)
                kotlinx.coroutines.yield()
                val now = root.toString()
                stable = if (now == previous) stable + 1 else 0
                previous = now
                if (stable >= STABLE_FRAMES && !recomposer.hasPendingWork) return
            }
        }
        settle()
        if (afterFirstSettle != null) {
            afterFirstSettle()
            settle()
        }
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
): Emittable = renderGlanceTree(context, DpSize(200.dp, 200.dp), null, content)
