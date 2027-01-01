package io.github.khaledbahaaeldin.emberbyte.plans

import io.github.khaledbahaaeldin.emberbyte.engine.model.FirstCycle
import io.github.khaledbahaaeldin.emberbyte.plans.flow.FirstCycleChoice

/** Items that are always in the editor list ahead of the delete section: plan, data, cycle, extras, scope, alerts, on-home. */
private const val FIXED_ITEMS_BEFORE_DANGER = 7

/**
 * Whether the editor shows the "this cycle" card: for a new plan, when the first cycle is anything but the phone's own
 * record, or when the preview is only an estimate. The list and the jump-to-delete position share this one condition.
 */
internal fun showsThisCycle(state: PlanEditorUiState): Boolean =
    state.isNew ||
        state.form.firstCycle != FirstCycle.PhoneRecord ||
        state.form.firstCycleChoice != FirstCycleChoice.PhoneRecord ||
        (state.preview?.isEstimated == true)

/**
 * Position of the delete section in the editor list. Seven items are always before it (see [FIXED_ITEMS_BEFORE_DANGER]);
 * the preview, this-cycle and what-if cards come and go.
 */
internal fun dangerZoneIndex(hasPreview: Boolean, hasThisCycle: Boolean, hasWhatIf: Boolean): Int =
    FIXED_ITEMS_BEFORE_DANGER + (if (hasPreview) 1 else 0) + (if (hasThisCycle) 1 else 0) + (if (hasWhatIf) 1 else 0)
