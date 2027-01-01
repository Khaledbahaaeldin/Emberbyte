package io.github.khaledbahaaeldin.emberbyte.plans

import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.data.plan.ValidationCode
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText

/**
 * The words for a validation code from core:data. A reason that is not a known code (for example one from a
 * future rule or an unexpected storage error) is shown as it arrives rather than hidden.
 */
internal fun validationMessage(code: String): UiText = when (code) {
    ValidationCode.NAME_LENGTH -> UiText.res(R.string.validation_name_length)
    ValidationCode.CAP_POSITIVE -> UiText.res(R.string.validation_cap_positive)
    ValidationCode.DAY_OF_MONTH_RANGE -> UiText.res(R.string.validation_day_of_month_range)
    ValidationCode.EVERY_DAYS_RANGE -> UiText.res(R.string.validation_every_days_range)
    ValidationCode.AMOUNT_POSITIVE -> UiText.res(R.string.validation_amount_positive)
    ValidationCode.CHOOSE_APP -> UiText.res(R.string.validation_choose_app)
    ValidationCode.CHOOSE_DAY -> UiText.res(R.string.validation_choose_day)
    ValidationCode.START_END_DIFFER -> UiText.res(R.string.validation_start_end_differ)
    ValidationCode.CHOOSE_SIM -> UiText.res(R.string.validation_choose_sim)
    ValidationCode.LABEL_REQUIRED -> UiText.res(R.string.validation_label_required)
    ValidationCode.AFTER_START -> UiText.res(R.string.validation_after_start)
    ValidationCode.THRESHOLD_RANGE -> UiText.res(R.string.validation_threshold_range)
    ValidationCode.ALREADY_SET -> UiText.res(R.string.validation_already_set)
    ValidationCode.PACKAGE_REQUIRED -> UiText.res(R.string.validation_package_required)
    ValidationCode.LIMIT_POSITIVE -> UiText.res(R.string.validation_limit_positive)
    ValidationCode.WARN_PERCENT_RANGE -> UiText.res(R.string.validation_warn_percent_range)
    ValidationCode.PASSPHRASE_SHORT -> UiText.res(R.string.validation_passphrase_short)
    ValidationCode.WRONG_PASSPHRASE -> UiText.res(R.string.validation_wrong_passphrase)
    ValidationCode.FILE_TOO_LARGE -> UiText.res(R.string.validation_file_too_large)
    ValidationCode.FILE_TOO_LARGE_FOR_DEVICE -> UiText.res(R.string.validation_file_too_large_for_device)
    ValidationCode.NEEDS_MORE_MEMORY -> UiText.res(R.string.validation_needs_more_memory)
    ValidationCode.NOT_A_BACKUP -> UiText.res(R.string.validation_not_a_backup)
    ValidationCode.UNSUPPORTED_SETTINGS -> UiText.res(R.string.validation_unsupported_settings)
    ValidationCode.BACKUP_DAMAGED -> UiText.res(R.string.validation_backup_damaged)
    ValidationCode.BACKUP_NEWER -> UiText.res(R.string.validation_backup_newer)
    ValidationCode.BACKUP_BAD_PLAN -> UiText.res(R.string.validation_backup_bad_plan)
    ValidationCode.BACKUP_BAD_BUDGET -> UiText.res(R.string.validation_backup_bad_budget)
    else -> UiText.raw(code)
}
