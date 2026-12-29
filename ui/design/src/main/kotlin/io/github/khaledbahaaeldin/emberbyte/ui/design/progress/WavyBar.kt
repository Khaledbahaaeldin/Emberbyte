package io.github.khaledbahaaeldin.emberbyte.ui.design.progress

import io.github.khaledbahaaeldin.emberbyte.ui.design.format.mirrorInRtl
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.ui.design.motion.rememberEmberbyteMotion
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalEmberbytePalette
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalReduceMotion

internal fun clampBarFraction(fraction: Float): Float {
    return if (fraction.isNaN() || fraction < 0f) 0f else minOf(fraction, 1f)
}

/**
 * Expressive wavy bar progress indicator (Contract 13.1, Task A11).
 *
 * Renders a wavy filled segment in [color], a flat dim remainder in [LocalEmberbytePalette] track color,
 * with round caps on both ends.
 *
 * Clamps fraction between 0f and 1f and exposes progress semantics via [ProgressBarRangeInfo].
 * Animates with [rememberEmberbyteMotion], snapping when reduced motion is active.
 */
@Composable
fun WavyBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 12.dp,
    delayMillis: Int = 0,
    onAnimationSpecResolved: ((AnimationSpec<Float>) -> Unit)? = null,
    onAnimatedFractionChanged: ((Float) -> Unit)? = null,
) {
    val clamped = clampBarFraction(fraction)
    val motion = rememberEmberbyteMotion()
    val animSpec = motion.spatial<Float>()
    if (onAnimationSpecResolved != null) {
        SideEffect { onAnimationSpecResolved(animSpec) }
    }

    val reduceMotion = LocalReduceMotion.current
    val anim = remember(reduceMotion) { Animatable(if (reduceMotion) clamped else 0f) }
    if (onAnimatedFractionChanged != null) {
        LaunchedEffect(anim) {
            snapshotFlow { anim.value }.collect { onAnimatedFractionChanged(it) }
        }
    }
    var hasEntered by remember(reduceMotion) { mutableStateOf(reduceMotion) }
    LaunchedEffect(clamped, reduceMotion) {
        if (reduceMotion) {
            anim.snapTo(clamped)
        } else {
            if (!hasEntered && delayMillis > 0) {
                delay(delayMillis.toLong())
            }
            hasEntered = true
            anim.animateTo(clamped, animSpec)
        }
    }

    val palette = LocalEmberbytePalette.current
    val trackColor = palette.track

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = clamped,
                    range = 0f..1f,
                    steps = 0,
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .mirrorInRtl()
                .drawWithCache {
                    val strokeWidth = 4.dp.toPx()
                    val cy = size.height / 2f
                    val startX = strokeWidth / 2f
                    val endX = size.width - strokeWidth / 2f
                    val availableWidth = endX - startX
                    val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    val fillPath = Path()
                    val wavelengthPx = 16.dp.toPx()
                    val amplitude = (size.height / 2f - strokeWidth / 2f).coerceAtLeast(1f)

                    onDrawBehind {
                        val animatedFraction = if (reduceMotion) clamped else anim.value

                        // 1. Flat dim remainder with round caps
                        drawLine(
                            color = trackColor,
                            start = Offset(startX, cy),
                            end = Offset(endX, cy),
                            strokeWidth = strokeWidth,
                            cap = StrokeCap.Round,
                        )

                        // 2. Wavy filled part with round caps
                        if (animatedFraction > 0f && availableWidth > 0f) {
                            val fillEndX = startX + availableWidth * animatedFraction
                            val fillWidth = fillEndX - startX
                            val steps = maxOf(4, (fillWidth / 2.dp.toPx()).toInt())
                            val dx = fillWidth / steps

                            fillPath.reset()
                            for (i in 0..steps) {
                                val x = startX + i * dx
                                val wavePhase = (x - startX) / wavelengthPx * 2f * Math.PI.toFloat()
                                val y = cy + amplitude * kotlin.math.sin(wavePhase)
                                if (i == 0) {
                                    fillPath.moveTo(x, y)
                                } else {
                                    fillPath.lineTo(x, y)
                                }
                            }
                            drawPath(
                                path = fillPath,
                                color = color,
                                style = stroke,
                            )
                        }
                    }
                }
        ) { }
    }
}
