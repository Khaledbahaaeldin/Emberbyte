package io.github.khaledbahaaeldin.emberbyte.ui.design.tiles

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UsageBarRowUnitsTest {
    @get:Rule
    val rule = createComposeRule()

    private fun show(units: ByteUnits) = rule.setContent {
        EmberbyteTheme(EmberbyteThemeSpec.Default) {
            UsageBarRow(
                label = "Wi-Fi",
                bytes = 3_221_225_472L,
                fraction = 0.5f,
                color = Color.Red,
                valueText = "x",
                units = units,
            )
        }
    }

    @Test
    fun binary_units_speak_three_gibibytes() {
        show(ByteUnits.BINARY)
        rule.onNodeWithContentDescription("Wi-Fi, 3 gibibytes", substring = true).assertIsDisplayed()
    }

    @Test
    fun decimal_units_speak_three_point_two_gigabytes() {
        show(ByteUnits.DECIMAL)
        rule.onNodeWithContentDescription("Wi-Fi, 3.22 gigabytes", substring = true).assertIsDisplayed()
    }
}
