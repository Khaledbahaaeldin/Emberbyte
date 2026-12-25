package io.github.khaledbahaaeldin.emberbyte.ui.design.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ForceLtr
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BudgetStateUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanCardUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalEmberbytePalette
import io.github.khaledbahaaeldin.emberbyte.ui.design.R
import androidx.compose.ui.res.stringResource

@Composable
fun PlanTile(
    model: PlanCardUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    delayMillis: Int = 0,
    onAnimatedSweepChanged: ((Float) -> Unit)? = null,
) {
    val palette = LocalEmberbytePalette.current
    val separator = stringResource(R.string.design_list_separator)
    val startsNextCycle = stringResource(R.string.design_starts_next_cycle)
    val percentUsed = stringResource(R.string.design_percent_used, model.percentText.removeSuffix("%"))
    val stateNote = when (model.ringState) {
        BudgetStateUi.Warning -> stringResource(R.string.design_nearly_used_up)
        BudgetStateUi.Exceeded -> stringResource(R.string.design_over_the_cap)
        BudgetStateUi.Ok -> null
    }
    val pinnedNote = stringResource(R.string.design_pinned_note)
    val estimatedNote = stringResource(R.string.design_estimated_note)
    val summary = buildList {
        add(model.name)
        if (model.isDormant) {
            add(model.startsAtText ?: startsNextCycle)
        } else {
            add(percentUsed)
            add(model.remainingText)
            add(model.daysLeftText)
            stateNote?.let { add(it) }
        }
        model.enteredNote?.let { add(it) }
        if (model.pinned) add(pinnedNote)
        if (model.isEstimated) add(estimatedNote)
    }.joinToString(separator)

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 96.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = summary
            },
        shape = MaterialTheme.shapes.large,
        color = if (model.isDormant) palette.surface else palette.surface2,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = model.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (model.isDormant) palette.muted else palette.text,
                )
                if (model.pinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = stringResource(R.string.design_pinned),
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            if (model.isDormant) {
                Text(
                    text = model.startsAtText ?: stringResource(R.string.design_starts_next_cycle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BudgetRing(
                        fraction = model.fraction,
                        state = model.ringState,
                        percentText = model.percentText,
                        delayMillis = delayMillis,
                        onAnimatedSweepChanged = onAnimatedSweepChanged,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ForceLtr {
                            Text(
                                text = model.remainingText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.text,
                            )
                        }
                        ForceLtr {
                            Text(
                                text = model.daysLeftText,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted,
                            )
                        }
                    }
                }
            }
            ScopeLine(model)
            model.enteredNote?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                )
            }
        }
    }
}
