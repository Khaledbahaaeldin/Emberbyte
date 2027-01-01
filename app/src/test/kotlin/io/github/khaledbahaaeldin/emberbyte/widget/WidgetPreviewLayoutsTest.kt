package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.test.core.app.ApplicationProvider
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.w3c.dom.Element

/**
 * A widget preview (`android:previewLayout`) is inflated as RemoteViews by the launcher,
 * which accepts only a short allow-list of classes. A plain `<View>` makes the picker show
 * "Can't load widget" on Android 12+, but a normal LayoutInflater (what Robolectric tests
 * use) accepts it, so these tests check the allow-list explicitly and inflate through
 * RemoteViews too.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetPreviewLayoutsTest {
    private val allowed = setOf(
        "FrameLayout", "LinearLayout", "RelativeLayout", "GridLayout", "AbsoluteLayout",
        "AnalogClock", "Button", "Chronometer", "ImageButton", "ImageView", "ProgressBar",
        "TextClock", "TextView", "ViewFlipper", "ListView", "GridView", "StackView",
        "AdapterViewFlipper", "ViewStub", "CheckBox", "RadioButton", "RadioGroup", "Switch",
    )

    private val layoutDir = File("src/main/res/layout")

    private fun previewFiles(): List<File> =
        layoutDir.listFiles { f -> f.name.startsWith("widget_preview_") && f.name.endsWith(".xml") }!!
            .sortedBy { it.name }

    @Test fun there_are_nine_preview_layouts() {
        assertTrue("found ${previewFiles().map { it.name }}", previewFiles().size == 9)
    }

    @Test fun every_preview_layout_uses_only_remote_views_classes() {
        val offenders = mutableListOf<String>()
        for (file in previewFiles()) {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val all = doc.getElementsByTagName("*")
            for (i in 0 until all.length) {
                val name = (all.item(i) as Element).tagName
                if (name !in allowed) offenders += "${file.name}: <$name>"
            }
        }
        assertTrue("classes RemoteViews rejects: $offenders", offenders.isEmpty())
    }

    @Test fun every_preview_layout_inflates_through_remote_views() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val failures = mutableListOf<String>()
        for (file in previewFiles()) {
            val id = context.resources.getIdentifier(file.nameWithoutExtension, "layout", context.packageName)
            try {
                RemoteViews(context.packageName, id).apply(context, FrameLayout(context))
            } catch (e: Exception) {
                failures += "${file.name}: ${e.javaClass.simpleName} ${e.message?.take(120)}"
            }
        }
        assertTrue("RemoteViews could not inflate: $failures", failures.isEmpty())
    }
}
