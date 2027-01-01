package io.github.khaledbahaaeldin.emberbyte.data.plan

import io.github.khaledbahaaeldin.emberbyte.engine.model.AddOn
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScopeMode
import io.github.khaledbahaaeldin.emberbyte.engine.model.Cycle
import io.github.khaledbahaaeldin.emberbyte.engine.model.EmberbyteError.Invalid
import io.github.khaledbahaaeldin.emberbyte.engine.model.FreeRule
import io.github.khaledbahaaeldin.emberbyte.engine.model.Plan
import io.github.khaledbahaaeldin.emberbyte.engine.model.Rollover

/** Contract 10.2 validation: the first problem found, naming the field. null = valid. The reason is a [ValidationCode]. */
internal object PlanValidation {
    private const val MAX_CAP = 1_000_000_000_000_000L

    fun planAll(plan: Plan): Map<String, String> {
        val problems = LinkedHashMap<String, String>()
        if (plan.name.isBlank() || plan.name.trim().length > 40) problems["name"] = ValidationCode.NAME_LENGTH
        if (plan.capBytes !in 1L..MAX_CAP) problems["capBytes"] = ValidationCode.CAP_POSITIVE
        when (val cycle = plan.cycle) {
            is Cycle.MonthlyOnDay -> if (cycle.dayOfMonth !in 1..31) problems["cycle.dayOfMonth"] = ValidationCode.DAY_OF_MONTH_RANGE
            is Cycle.EveryNDays -> if (cycle.days !in 1..366) problems["cycle.days"] = ValidationCode.EVERY_DAYS_RANGE
        }
        val rollover = plan.rollover
        if (rollover is Rollover.Capped && rollover.maxBytes <= 0L) problems["rollover.maxBytes"] = ValidationCode.AMOUNT_POSITIVE
        // ONLY and EXCEPT both need at least one app: ONLY with none counts nothing, EXCEPT with none is ALL in disguise.
        if (plan.scope.mode != AppScopeMode.ALL && plan.scope.packages.isEmpty()) problems["scope.packages"] = ValidationCode.CHOOSE_APP
        plan.countedHours?.let { hours ->
            if (hours.days.isEmpty()) problems["countedHours.days"] = ValidationCode.CHOOSE_DAY
            else if (hours.start == hours.end) problems["countedHours.time"] = ValidationCode.START_END_DIFFER
        }
        val subscription = plan.subscriptionId
        if (subscription != null && subscription < 0) problems["subscriptionId"] = ValidationCode.CHOOSE_SIM
        return problems
    }

    fun plan(plan: Plan): Invalid? =
        planAll(plan).entries.firstOrNull()?.let { Invalid(it.key, it.value) }

    fun addOn(addOn: AddOn): Invalid? = when {
        addOn.label.isBlank() -> Invalid("label", ValidationCode.LABEL_REQUIRED)
        addOn.bytes <= 0L -> Invalid("bytes", ValidationCode.AMOUNT_POSITIVE)
        addOn.validUntil <= addOn.validFrom -> Invalid("validUntil", ValidationCode.AFTER_START)
        else -> null
    }

    fun freeRule(rule: FreeRule): Invalid? = when {
        rule.label.isBlank() -> Invalid("label", ValidationCode.LABEL_REQUIRED)
        rule.days.isEmpty() -> Invalid("days", ValidationCode.CHOOSE_DAY)
        rule.start == rule.end -> Invalid("time", ValidationCode.START_END_DIFFER)
        else -> null
    }
}
