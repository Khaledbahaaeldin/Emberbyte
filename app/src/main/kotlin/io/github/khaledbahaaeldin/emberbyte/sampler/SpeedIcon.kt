package io.github.khaledbahaaeldin.emberbyte.sampler

import io.github.khaledbahaaeldin.emberbyte.ui.design.format.westernDigits
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.localDigits
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.formatBytes
import kotlin.math.roundToInt

/** The two lines of the status bar speed icon, such as "340" over "KB/s". */
data class SpeedIconLabel(val value: String, val unit: String)

/** At most four characters of number, so it stays legible in a status bar icon. */
fun speedIconLabel(bytesPerSecond: Long, units: ByteUnits): SpeedIconLabel {
    val speed = formatBytes(bytesPerSecond.coerceAtLeast(0L), units)
    val number = speed.value
    val short = if (number.length > 3) westernDigits(number).toBigDecimalOrNull()?.takeIf { it.toInt() >= 10 }?.toInt()?.let { localDigits(it.toString()) } ?: number else number
    return SpeedIconLabel(short, "${speed.unit}/s")
}

private const val CONDENSED_FAMILY = "sans-serif-condensed"

/** White on transparent: Android tints small icons from their alpha alone. */
fun speedIconBitmap(context: Context, label: SpeedIconLabel): Bitmap {
    val size = (24 * context.resources.displayMetrics.density).roundToInt().coerceAtLeast(24)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(CONDENSED_FAMILY, Typeface.BOLD)
    }
    fun line(text: String, textSize: Float, baseline: Float) {
        paint.textSize = textSize
        val width = paint.measureText(text)
        if (width > size) paint.textSize = textSize * size / width
        canvas.drawText(text, size / 2f, baseline, paint)
    }
    line(label.value, size * 0.62f, size * 0.54f)
    line(label.unit, size * 0.42f, size * 0.96f)
    return bitmap
}
