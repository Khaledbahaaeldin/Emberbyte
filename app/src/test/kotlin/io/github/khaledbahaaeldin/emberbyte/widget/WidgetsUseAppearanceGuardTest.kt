package io.github.khaledbahaaeldin.emberbyte.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every widget must draw through [WithAppearance]: that is what makes a Save from the settings screen show
 * in a Glance session that is already running. The behaviour is tested on [WithAppearance] itself, so this
 * guard pins the wiring: each widget's `provideContent` block opens with a [WithAppearance] call.
 */
class WidgetsUseAppearanceGuardTest {
    private val widgetDir = File("src/main/kotlin/io/github/khaledbahaaeldin/emberbyte/widget")

    private fun widgetFiles(): List<File> =
        widgetDir.listFiles { f -> f.extension == "kt" }.orEmpty()
            .filter { Regex("""class\s+\w+\s*(\([^)]*\))?\s*:\s*GlanceAppWidget\(\)""").containsMatchIn(it.readText()) }

    @Test fun all_ten_widgets_are_found() {
        assertEquals(widgetFiles().map { it.name }.toString(), 10, widgetFiles().size)
    }

    @Test fun every_widget_provides_its_content_through_WithAppearance() {
        val bad = widgetFiles().filter { file ->
            val text = file.readText()
            val provide = text.substringAfter("override suspend fun provideGlance", missingDelimiterValue = "")
            val content = provide.substringAfter("provideContent {", missingDelimiterValue = "")
            // The first call inside provideContent must be WithAppearance, and its content lambda must be the layout.
            !content.trimStart().startsWith("WithAppearance(")
        }.map { it.name }
        assertTrue("Widgets whose provideGlance does not go through WithAppearance: $bad", bad.isEmpty())
    }
}
