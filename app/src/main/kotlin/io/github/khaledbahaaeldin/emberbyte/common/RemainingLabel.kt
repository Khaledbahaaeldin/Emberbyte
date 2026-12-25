package io.github.khaledbahaaeldin.emberbyte.common

import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText

/** "3.80 GB left", or "No data left" once nothing remains; the UiText twin of [remainingText]. */
internal fun remainingLabel(bytes: Long, units: ByteUnits): UiText =
    if (bytes <= 0L) UiText.res(R.string.common_no_data_left) else UiText.res(R.string.common_amount_left, plainBytes(bytes, units))
