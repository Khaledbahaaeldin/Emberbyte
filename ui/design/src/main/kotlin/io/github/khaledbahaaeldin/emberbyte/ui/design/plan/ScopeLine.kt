package io.github.khaledbahaaeldin.emberbyte.ui.design.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.ui.design.R
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanCardUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.asString
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalEmberbytePalette

/**
 * What a scoped plan counts ("YouTube only", "05:00 to 00:00") plus a plain note when its figure is a guess or has no
 * per-app data yet. Draws nothing for a plan that counts everything. Shared by every plan card the app draws.
 *
 * The chips are labels, not controls: they look like assist chips but have no click, no button role and no enlarged
 * touch target. The whole line is one merged node that reads as a sentence ("Counts: All except YouTube, 05:00 to
 * 00:00, approximately"). Each chip follows the direction of its own text, so an app name in another script stays
 * readable inside an RTL screen, and a label too long for the line ends in an ellipsis.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScopeLine(model: PlanCardUi, modifier: Modifier = Modifier) {
    if (model.scopeChips.isEmpty()) return
    val palette = LocalEmberbytePalette.current
    val chips = model.scopeChips.map { it.asString() }
    val note = when {
        model.scopeNoData -> stringResource(R.string.design_scope_no_data)
        model.scopeApproximate -> stringResource(R.string.design_scope_approximately)
        else -> null
    }
    val separator = stringResource(R.string.design_list_separator)
    val sentence = stringResource(R.string.design_scope_sentence, (chips + listOfNotNull(note)).joinToString(separator))
    FlowRow(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = sentence },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        chips.forEach { chip ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = androidx.compose.ui.graphics.Color.Transparent,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    text = chip,
                    style = MaterialTheme.typography.labelLarge.copy(textDirection = TextDirection.Content),
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        note?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = palette.muted) }
    }
}
