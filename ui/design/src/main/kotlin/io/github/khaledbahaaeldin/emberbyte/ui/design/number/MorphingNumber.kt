package io.github.khaledbahaaeldin.emberbyte.ui.design.number

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ForceLtr
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.ComponentType
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteType
import io.github.khaledbahaaeldin.emberbyte.ui.design.tiles.UnitBadge
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import io.github.khaledbahaaeldin.emberbyte.ui.design.R
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.formatBytes
import io.github.khaledbahaaeldin.emberbyte.ui.design.motion.rememberEmberbyteMotion
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalEmberbytePalette
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalReduceMotion
import kotlin.math.ln
import kotlin.math.roundToInt

internal fun isDecimalPoint(char: Char): Boolean = char == '.' || char == '٫'

internal fun digitSlotKey(text: String, index: Int): Int {
    val dotIndex = text.indexOfFirst(::isDecimalPoint)
    val char = text[index]
    return when {
        isDecimalPoint(char) -> 0
        dotIndex >= 0 -> if (index < dotIndex) -(dotIndex - index) else (index - dotIndex)
        else -> -(text.length - index)
    }
}

internal object MorphingNumberPhysics {
    const val REST_BPS = 10_000L
    const val MAX_BPS = 20_000_000L
    const val WEIGHT_REST = 520f
    const val WEIGHT_MAX = 900f
    const val WIDTH_REST = 100f
    const val WIDTH_MAX = 125f
    const val AXIS_STEPS = 32
}

internal data class NumberAxes(val weight: Float, val width: Float)

/** 0 at or below 10 KB/s, 1 at or above 20 MB/s, log-scaled in between. */
internal fun throughputIntensity(bps: Long): Float {
    if (bps <= MorphingNumberPhysics.REST_BPS) return 0f
    val t = (ln(bps.toDouble()) - ln(MorphingNumberPhysics.REST_BPS.toDouble())) /
        (ln(MorphingNumberPhysics.MAX_BPS.toDouble()) - ln(MorphingNumberPhysics.REST_BPS.toDouble()))
    return t.coerceIn(0.0, 1.0).toFloat()
}

internal fun axesFor(intensity: Float): NumberAxes = NumberAxes(
    weight = MorphingNumberPhysics.WEIGHT_REST +
        (MorphingNumberPhysics.WEIGHT_MAX - MorphingNumberPhysics.WEIGHT_REST) * intensity,
    width = MorphingNumberPhysics.WIDTH_REST +
        (MorphingNumberPhysics.WIDTH_MAX - MorphingNumberPhysics.WIDTH_REST) * intensity,
)

private fun robotoFlexFamily(axes: NumberAxes): FontFamily {
    val weight = axes.weight.roundToInt()
    return FontFamily(
        Font(
            resId = R.font.roboto_flex,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight),
                FontVariation.width(axes.width),
            ),
        ),
    )
}

@Composable
fun MorphingNumber(
    bytes: Long,
    throughputBps: Long,
    units: ByteUnits,
    contentDescription: String,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    onMotionResolved: ((Boolean, androidx.compose.animation.core.AnimationSpec<Float>) -> Unit)? = null,
) {
    val palette = LocalEmberbytePalette.current
    val live = animate && !LocalReduceMotion.current
    val formatted = remember(bytes, units) { formatBytes(bytes, units) }
    val motion = rememberEmberbyteMotion()

    val intensitySpec: androidx.compose.animation.core.AnimationSpec<Float> = motion.fastEffects()
    if (onMotionResolved != null) {
        SideEffect {
            onMotionResolved(live, intensitySpec)
        }
    }

    val intensity by animateFloatAsState(
        targetValue = if (live) throughputIntensity(throughputBps) else 0f,
        animationSpec = intensitySpec,
        label = "numberIntensity",
    )
    val step = (intensity * MorphingNumberPhysics.AXIS_STEPS).roundToInt()
    val family = remember(step) { robotoFlexFamily(axesFor(step / MorphingNumberPhysics.AXIS_STEPS.toFloat())) }
    val rollSpatial = motion.spatial<IntOffset>()
    val rollEffects = motion.effects<Float>()
    val heroStyle = remember(family) {
        EmberbyteType.hero(ComponentType.MorphingSize).copy(
            fontFamily = family,
            lineHeight = ComponentType.MorphingSize,
        )
    }

    ForceLtr {
        Column(modifier.clearAndSetSemantics { this.contentDescription = contentDescription }) {
            Row {
                val text = formatted.value
                text.forEachIndexed { index, char ->
                    key(digitSlotKey(text, index)) {
                        if (live) {
                            AnimatedContent(
                                targetState = char,
                                transitionSpec = {
                                    (slideInVertically(rollSpatial) { it } + fadeIn(rollEffects)) togetherWith
                                        (slideOutVertically(rollSpatial) { -it } + fadeOut(rollEffects))
                                },
                                label = "digit",
                            ) { digit ->
                                Text(
                                    text = digit.toString(),
                                    modifier = Modifier.clearAndSetSemantics { },
                                    color = palette.primary,
                                    style = heroStyle,
                                )
                            }
                        } else {
                            Text(
                                text = char.toString(),
                                modifier = Modifier.clearAndSetSemantics { },
                                color = palette.primary,
                                style = heroStyle,
                            )
                        }
                    }
                }
            }
            UnitBadge(
                unit = formatted.unit,
            )
        }
    }
}

@Composable
fun MorphingNumber(
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    contentDescription: String? = null,
    prefix: String = "",
    animate: Boolean = true,
    unitStyle: TextStyle? = null,
) {
    val live = animate && !LocalReduceMotion.current
    val motion = rememberEmberbyteMotion()
    val rollSpatial = motion.spatial<IntOffset>()
    val rollEffects = motion.effects<Float>()

    val fullUnit = if (unit.isEmpty()) "" else if (unit.startsWith(" ") || unit.startsWith("/")) unit else " $unit"
    val fullText = "$prefix$value$fullUnit"

    ForceLtr {
        Row(
            modifier = modifier.clearAndSetSemantics {
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                } else {
                    this.text = AnnotatedString(fullText)
                }
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (prefix.isNotEmpty()) {
                Text(
                    text = prefix,
                    modifier = Modifier.clearAndSetSemantics { },
                    style = style,
                    color = color,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                value.forEachIndexed { index, char ->
                    key(digitSlotKey(value, index)) {
                        if (live) {
                            AnimatedContent(
                                targetState = char,
                                transitionSpec = {
                                    (slideInVertically(rollSpatial) { it } + fadeIn(rollEffects)) togetherWith
                                        (slideOutVertically(rollSpatial) { -it } + fadeOut(rollEffects))
                                },
                                label = "morphingDigit",
                            ) { digit ->
                                Text(
                                    text = digit.toString(),
                                    modifier = Modifier
                                        .testTag("morphing_digit_$digit")
                                        .clearAndSetSemantics { },
                                    color = color,
                                    style = style,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        } else {
                            Text(
                                text = char.toString(),
                                modifier = Modifier
                                    .testTag("morphing_digit_$char")
                                    .clearAndSetSemantics { },
                                color = color,
                                style = style,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
            if (unit.isNotEmpty()) {
                Text(
                    text = if (unit.startsWith(" ") || unit.startsWith("/")) unit else " $unit",
                    modifier = Modifier.testTag("morphing_unit").clearAndSetSemantics { },
                    style = unitStyle ?: style,
                    color = color,
                    maxLines = 1,
                    softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
    }
}
