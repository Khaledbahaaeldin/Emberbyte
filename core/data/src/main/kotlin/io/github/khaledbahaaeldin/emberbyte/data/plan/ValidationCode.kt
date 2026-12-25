package io.github.khaledbahaaeldin.emberbyte.data.plan

/**
 * What is wrong with a plan, an add-on or a free rule, as a stable code. core:data has no Android resources,
 * so it never words a message; the app maps each code to a string resource. The field keys that go with the
 * codes ("name", "capBytes", "addOn.0.bytes") are unchanged.
 */
object ValidationCode {
    const val NAME_LENGTH = "name_length"
    const val CAP_POSITIVE = "cap_positive"
    const val DAY_OF_MONTH_RANGE = "day_of_month_range"
    const val EVERY_DAYS_RANGE = "every_days_range"
    const val AMOUNT_POSITIVE = "amount_positive"
    const val CHOOSE_APP = "choose_app"
    const val CHOOSE_DAY = "choose_day"
    const val START_END_DIFFER = "start_end_differ"
    const val CHOOSE_SIM = "choose_sim"
    const val LABEL_REQUIRED = "label_required"
    const val AFTER_START = "after_start"
    const val THRESHOLD_RANGE = "threshold_range"
}
