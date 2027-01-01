package io.github.khaledbahaaeldin.emberbyte.data.plan

/**
 * What is wrong with a plan, add-on, free rule, alert, budget or backup, as a stable code. core:data has no Android resources,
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
    const val ALREADY_SET = "already_set"
    const val PACKAGE_REQUIRED = "package_required"
    const val LIMIT_POSITIVE = "limit_positive"
    const val WARN_PERCENT_RANGE = "warn_percent_range"
    const val PASSPHRASE_SHORT = "passphrase_short"
    const val WRONG_PASSPHRASE = "wrong_passphrase"
    const val FILE_TOO_LARGE = "file_too_large"
    const val FILE_TOO_LARGE_FOR_DEVICE = "file_too_large_for_device"
    const val NEEDS_MORE_MEMORY = "needs_more_memory"
    const val NOT_A_BACKUP = "not_a_backup"
    const val UNSUPPORTED_SETTINGS = "unsupported_settings"
    const val BACKUP_DAMAGED = "backup_damaged"
    const val BACKUP_NEWER = "backup_newer"
    const val BACKUP_BAD_PLAN = "backup_bad_plan"
    const val BACKUP_BAD_BUDGET = "backup_bad_budget"
}
