package io.github.khaledbahaaeldin.emberbyte.ui.design.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.ui.design.R
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanCardUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.asString
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalEmberbytePalette

/**
 * What a scoped plan counts ("YouTube only", "05:00 to 00:00") plus a plain note when its figure is a guess or has no
 * per-app data yet. Draws nothing for a plan that counts everything. Shared by every plan card the app draws.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScopeLine(model: PlanCardUi, modifier: Modifier = Modifier) {
    if (model.scopeChips.isEmpty()) return
    val palette = LocalEmberbytePalette.current
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        model.scopeChips.forEach { chip -> AssistChip(onClick = {}, label = { Text(chip.asString(), maxLines = 1) }) }
        when {
            model.scopeNoData -> Text(stringResource(R.string.design_scope_no_data), style = MaterialTheme.typography.labelMedium, color = palette.muted)
            model.scopeApproximate -> Text(stringResource(R.string.design_scope_approximately), style = MaterialTheme.typography.labelMedium, color = palette.muted)
        }
    }
}
