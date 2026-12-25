package io.github.khaledbahaaeldin.emberbyte.plans

import io.github.khaledbahaaeldin.emberbyte.data.plan.ValidationCode
import io.github.khaledbahaaeldin.emberbyte.i18n.en
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ValidationMessagesTest {
    @Test fun every_code_reads_as_the_english_message_it_replaced() {
        val expected = mapOf(
            ValidationCode.NAME_LENGTH to "Enter a name of up to 40 characters",
            ValidationCode.CAP_POSITIVE to "Enter a cap greater than zero",
            ValidationCode.DAY_OF_MONTH_RANGE to "Choose a day from 1 to 31",
            ValidationCode.EVERY_DAYS_RANGE to "Choose from 1 to 366 days",
            ValidationCode.AMOUNT_POSITIVE to "Enter an amount greater than zero",
            ValidationCode.CHOOSE_APP to "Choose at least one app",
            ValidationCode.CHOOSE_DAY to "Choose at least one day",
            ValidationCode.START_END_DIFFER to "Start and end must differ",
            ValidationCode.CHOOSE_SIM to "Choose a SIM from the list",
            ValidationCode.LABEL_REQUIRED to "Enter a label",
            ValidationCode.AFTER_START to "Must be after the start",
            ValidationCode.THRESHOLD_RANGE to "Must be 1..100",
        )
        expected.forEach { (code, text) -> assertEquals(code, text, validationMessage(code).en()) }
    }

    @Test fun an_unknown_reason_is_shown_as_it_arrives() {
        assertEquals("Something new", validationMessage("Something new").en())
    }
}
