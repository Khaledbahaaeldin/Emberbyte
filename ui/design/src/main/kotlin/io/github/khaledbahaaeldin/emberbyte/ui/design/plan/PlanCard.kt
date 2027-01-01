package io.github.khaledbahaaeldin.emberbyte.ui.design.plan

import io.github.khaledbahaaeldin.emberbyte.ui.design.text.asString
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ForceLtr
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BudgetStateUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanCardUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalEmberbytePalette
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.EmberbytePalette
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.accentText
import io.github.khaledbahaaeldin.emberbyte.ui.design.tiles.EstimatedBadge
import io.github.khaledbahaaeldin.emberbyte.ui.design.R
import androidx.compose.ui.res.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanCard(
    model: PlanCardUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    delayMillis: Int = 0,
) {
    val palette = LocalEmberbytePalette.current
    val separator = stringResource(R.string.design_list_separator)
    val startsNextCycle = stringResource(R.string.design_starts_next_cycle)
    val percentUsed = stringResource(R.string.design_percent_used, model.percentText.removeSuffix("%").removeSuffix("٪"))
    val stateNote = when (model.ringState) {
        BudgetStateUi.Warning -> stringResource(R.string.design_nearly_used_up)
        BudgetStateUi.Exceeded -> stringResource(R.string.design_over_the_cap)
        BudgetStateUi.Ok -> null
    }
    val pinnedNote = stringResource(R.string.design_pinned_note)
    val estimatedNote = stringResource(R.string.design_estimated_note)
    val startsAtSummary = model.startsAtText?.asString() ?: startsNextCycle
    val remainingSummary = model.remainingText.asString()
    val daysLeftSummary = model.daysLeftText.asString()
    val enteredSummary = model.enteredNote?.asString()
    val summary = buildList {
        add(model.name)
        if (model.isDormant) {
            add(startsAtSummary)
        } else {
            add(percentUsed)
            add(remainingSummary)
            add(daysLeftSummary)
            stateNote?.let { add(it) }
        }
        enteredSummary?.let { add(it) }
        if (model.pinned) add(pinnedNote)
        if (model.isEstimated) add(estimatedNote)
    }.joinToString(separator)
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = summary },
        shape = MaterialTheme.shapes.extraLarge,
        color = if (model.isDormant) palette.surface else palette.surface2,
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (model.isDormant) {
                DormantBadge()
            } else {
                BudgetRing(model.fraction, model.ringState, percentText = model.percentText, delayMillis = delayMillis)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.padding(end = 40.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(model.name, style = MaterialTheme.typography.titleMedium, color = if (model.isDormant) palette.muted else palette.text)
                    if (model.pinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = stringResource(R.string.design_pinned),
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                model.simLabel?.let { Text(it.asString(), style = MaterialTheme.typography.labelMedium, color = palette.muted) }
                if (!model.isDormant) {
                    // A scoped plan with no per-app data yet has no honest figure, so it shows the scope line instead.
                    if (!model.scopeNoData) ForceLtr { Text(model.usedText.asString(), style = MaterialTheme.typography.bodyMedium, color = palette.text) }
                    ForceLtr {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(model.remainingText.asString(), style = MaterialTheme.typography.bodyMedium, color = palette.text)
                            Text("·", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                            Text(model.daysLeftText.asString(), style = MaterialTheme.typography.bodyMedium, color = palette.text)
                        }
                    }
                    model.forecastText?.let {
                        val isExceeded = model.ringState == BudgetStateUi.Exceeded
                        val textColor = planStatusTextColor(palette, isExceeded)
                        ForceLtr {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isExceeded) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = stringResource(R.string.design_data_used_up),
                                        tint = palette.danger,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(it.asString(), style = MaterialTheme.typography.bodyMedium, color = textColor)
                            }
                        }
                    }

                } else {
                    Text(
                        text = model.startsAtText?.asString() ?: startsNextCycle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                    )
                }
                model.enteredNote?.let { note ->
                    Text(note.asString(), style = MaterialTheme.typography.labelSmall, color = palette.muted)
                }
                if (model.isEstimated) EstimatedBadge()
                ScopeLine(model)
                if (model.chips.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        model.chips.forEach { AssistChip(onClick = {}, label = { Text(it, maxLines = 1) }) }
                    }
                }
            }
        }
    }
}

/**
 * Colour of the forecast line on a plan card: the danger colour when exceeded, otherwise the accent hue nudged to be
 * readable (the accent itself is a pale container colour in light themes, 1.02:1 on the card).
 */
internal fun planStatusTextColor(palette: EmberbytePalette, isExceeded: Boolean): Color =
    if (isExceeded) palette.danger else palette.accentText
