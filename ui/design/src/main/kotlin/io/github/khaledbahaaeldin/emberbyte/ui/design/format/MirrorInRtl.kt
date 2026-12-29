package io.github.khaledbahaaeldin.emberbyte.ui.design.format

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.LayoutDirection

/** For bars drawn by hand: a canvas always starts at the left, so flip it when the screen reads from the right. */
fun Modifier.mirrorInRtl(): Modifier = drawWithContent {
    if (layoutDirection == LayoutDirection.Rtl) {
        scale(scaleX = -1f, scaleY = 1f) { this@drawWithContent.drawContent() }
    } else {
        drawContent()
    }
}
