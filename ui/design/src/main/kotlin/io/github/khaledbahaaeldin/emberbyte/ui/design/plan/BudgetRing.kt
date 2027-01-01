package io.github.khaledbahaaeldin.emberbyte.ui.design.plan

import io.github.khaledbahaaeldin.emberbyte.ui.design.format.localDigits
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BudgetStateUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.progress.WavyRing
import io.github.khaledbahaaeldin.emberbyte.ui.design.R
import androidx.compose.ui.res.stringResource

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BudgetRing(
    fraction: Float,
    state: BudgetStateUi,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    percentText: String? = null,
    delayMillis: Int = 0,
    onAnimatedSweepChanged: ((Float) -> Unit)? = null,
) {
    val safe = if (fraction.isNaN() || fraction < 0f) 0f else fraction
    val percent = (safe * 100f).toInt()
    val displayText = percentText ?: localDigits("$percent%")
    val descNumber = percentText?.removeSuffix("%")?.removeSuffix("٪") ?: localDigits(percent.toString())
    val description = when (state) {
        BudgetStateUi.Ok -> stringResource(R.string.design_plan_used_percent, descNumber)
        BudgetStateUi.Warning -> stringResource(R.string.design_plan_used_percent_nearly, descNumber)
        BudgetStateUi.Exceeded -> stringResource(R.string.design_plan_used_percent_over, descNumber)
    }
    WavyRing(
        fraction = safe,
        state = state,
        size = size,
        label = displayText,
        labelSize = MaterialTheme.typography.labelLarge.fontSize,
        delayMillis = delayMillis,
        onAnimatedSweepChanged = onAnimatedSweepChanged,
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = description
        },
    )
}
