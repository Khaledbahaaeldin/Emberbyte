package io.github.khaledbahaaeldin.emberbyte.plans

/**
 * Position of the delete section in the editor list. Always present before it: plan, data, cycle, extras, apps and
 * hours, alerts, on-home; the preview, this-cycle and what-if cards come and go.
 */
internal fun dangerZoneIndex(hasPreview: Boolean, hasThisCycle: Boolean, hasWhatIf: Boolean): Int =
    8 + (if (hasPreview) 1 else 0) + (if (hasThisCycle) 1 else 0) + (if (hasWhatIf) 1 else 0)
