package io.github.khaledbahaaeldin.emberbyte.settings

import android.app.Application
import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.data.Settings
import io.github.khaledbahaaeldin.emberbyte.sampler.NotificationChannels
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp")
class NotificationsLiveChannelRowTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun the_row_opens_the_channel_page_of_the_live_notification() {
        rule.setContent {
            EmberbyteTheme(EmberbyteThemeSpec.Default) {
                NotificationsContent(
                    settings = Settings(),
                    isDark = false,
                    onBack = {},
                    onToggleLive = {},
                    onToggleSpeed = {},
                )
            }
        }
        rule.onNodeWithText("Hide the status bar notification").performClick()
        val app = ApplicationProvider.getApplicationContext<Application>()
        val started: Intent = shadowOf(app).nextStartedActivity
        assertNotNull("the row must start the channel settings page", started)
        assertEquals(AndroidSettings.ACTION_CHANNEL_NOTIFICATION_SETTINGS, started.action)
        assertEquals(app.packageName, started.getStringExtra(AndroidSettings.EXTRA_APP_PACKAGE))
        assertEquals(NotificationChannels.LIVE, started.getStringExtra(AndroidSettings.EXTRA_CHANNEL_ID))
    }

    @Test
    fun the_channel_text_says_why_the_notification_is_there_and_that_measuring_continues() {
        val text = ApplicationProvider.getApplicationContext<Application>().getString(R.string.channel_live_description)
        assertTrue("explain that Android requires it: $text", text.contains("Android"))
        assertTrue("say that hiding it does not stop measuring: $text", text.contains("keeps measuring", ignoreCase = true))
    }

    @Test
    fun the_live_channel_stays_low_importance() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        NotificationChannels.ensure(app)
        val manager = app.getSystemService(android.app.NotificationManager::class.java)
        assertEquals(android.app.NotificationManager.IMPORTANCE_LOW, manager.getNotificationChannel(NotificationChannels.LIVE).importance)
    }
}
