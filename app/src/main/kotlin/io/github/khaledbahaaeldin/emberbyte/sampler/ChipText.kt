package io.github.khaledbahaaeldin.emberbyte.sampler

import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BudgetStateUi

object ChipText {
    fun forState(state: BudgetStateUi, usedToday: String, remaining: String?): UiText {
        return when (state) {
            BudgetStateUi.Exceeded -> UiText.res(R.string.live_chip_over)
            BudgetStateUi.Warning -> {
                val rem = remaining.orEmpty().trim()
                val candidate = "!$rem"
                UiText.raw(
                    if (candidate.length <= 7) {
                        candidate
                    } else {
                        val numOnly = "!" + rem.substringBefore(" ").trim()
                        if (numOnly.length <= 7) numOnly else numOnly.take(7)
                    },
                )
            }
            BudgetStateUi.Ok -> {
                val today = usedToday.trim()
                UiText.raw(
                    if (today.length <= 7) {
                        today
                    } else {
                        val numOnly = today.substringBefore(" ").trim()
                        if (numOnly.length <= 7) numOnly else numOnly.take(7)
                    },
                )
            }
        }
    }
}
