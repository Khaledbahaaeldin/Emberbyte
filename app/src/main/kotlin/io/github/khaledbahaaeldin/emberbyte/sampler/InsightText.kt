package io.github.khaledbahaaeldin.emberbyte.sampler

import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.common.plainBytes
import io.github.khaledbahaaeldin.emberbyte.common.spokenBytes
import io.github.khaledbahaaeldin.emberbyte.data.budget.BudgetNotice
import io.github.khaledbahaaeldin.emberbyte.engine.model.BudgetState
import io.github.khaledbahaaeldin.emberbyte.engine.model.SpikeEvent
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import java.util.Locale

data class InsightText(val title: UiText, val text: UiText, val contentDescription: UiText = UiText.raw(""))

/** A notice whose words are already final text (tests and previews). */
fun InsightText(title: String, text: String, contentDescription: String = ""): InsightText =
    InsightText(UiText.raw(title), UiText.raw(text), UiText.raw(contentDescription))

fun budgetText(notice: BudgetNotice, units: ByteUnits): InsightText {
    val amounts = UiText.res(R.string.budget_amounts, plainBytes(notice.usedBytes, units), plainBytes(notice.budget.limitBytes, units), notice.periodLabel)
    val spokenAmounts = UiText.res(R.string.budget_amounts, spokenBytes(notice.usedBytes, units), spokenBytes(notice.budget.limitBytes, units), notice.periodLabel)
    val title = when (notice.state) {
        BudgetState.EXCEEDED -> UiText.res(R.string.budget_title_exceeded, notice.label)
        else -> UiText.res(R.string.budget_title_near, notice.label)
    }
    val spoken = UiText.res(R.string.sampler_title_then_details, title, spokenAmounts)
    return InsightText(title, amounts, spoken)
}

fun spikeText(event: SpikeEvent, label: String, units: ByteUnits): InsightText {
    val title = UiText.res(R.string.spike_title, label)
    val multiple = String.format(Locale.ROOT, "%.1f", event.multiple)
    val plain = UiText.res(R.string.spike_text, plainBytes(event.bytes, units), multiple)
    val spoken = UiText.res(R.string.spike_spoken, title, spokenBytes(event.bytes, units), multiple)
    return InsightText(title, plain, spoken)
}
