package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.unit.ColorProvider
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import androidx.core.graphics.createBitmap
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.widget.WidgetShape.*

/** The nine widgets of the family, with the responsive sizes each one is rendered at (spec 8.1). */
enum class WidgetKind(val sizes: Set<DpSize>) {
    TODAY(setOf(DpSize(110.dp, 60.dp), DpSize(110.dp, 110.dp), DpSize(250.dp, 110.dp))),
    PLAN(setOf(DpSize(110.dp, 110.dp))),
    OVERVIEW(setOf(DpSize(180.dp, 110.dp), DpSize(260.dp, 140.dp), DpSize(280.dp, 180.dp))),
    DASHBOARD(setOf(DpSize(200.dp, 110.dp), DpSize(240.dp, 180.dp), DpSize(260.dp, 260.dp))),
    ALLOWANCE(setOf(DpSize(110.dp, 110.dp))),
    DATA_BAR(setOf(DpSize(250.dp, 40.dp))),
    WEEK(setOf(DpSize(250.dp, 110.dp), DpSize(250.dp, 180.dp))),
    TOP_APPS(setOf(DpSize(250.dp, 110.dp), DpSize(250.dp, 180.dp))),
    ALL_PLANS(setOf(DpSize(250.dp, 110.dp), DpSize(250.dp, 180.dp))),
}

private val EXPRESSIVE = listOf(ROUNDED, COOKIE, SUNNY, SOFT_BURST, CLOVER, CIRCLE, LEAF)
private val TILED = listOf(ROUNDED, SCALLOPED, LEAF)
private val BAR = listOf(ROUNDED, PILL)

/** Spec 8.3: tiled widgets get fewer shapes because pill and arch would clip their tiles. */
fun allowedShapes(widget: WidgetKind, size: DpSize): List<WidgetShape> = when (widget) {
    WidgetKind.PLAN, WidgetKind.ALLOWANCE -> EXPRESSIVE
    WidgetKind.DATA_BAR -> BAR
    WidgetKind.OVERVIEW, WidgetKind.WEEK, WidgetKind.TOP_APPS, WidgetKind.ALL_PLANS, WidgetKind.DASHBOARD -> TILED
    WidgetKind.TODAY -> when {
        size.height < 100.dp -> BAR
        size.width < 200.dp -> EXPRESSIVE
        size.height <= 130.dp -> listOf(ROUNDED, SCALLOPED, LEAF, PILL, ARCH)
        else -> listOf(ROUNDED, SCALLOPED, LEAF, ARCH)
    }
}

/**
 * The shape to draw: the saved one when the widget's current size allows it, otherwise Leaf for Leaf and
 * Rounded for everything else. The saved value is never changed, so enlarging the widget restores it.
 */
fun effectiveShape(widget: WidgetKind, size: DpSize, saved: WidgetShape): WidgetShape = when {
    saved in allowedShapes(widget, size) -> saved
    saved == LEAF -> LEAF
    else -> ROUNDED
}

/** Shapes drawn as a vector at a fixed proportion, centred in the cell. */
internal val CENTRED_SHAPES = setOf(COOKIE, SUNNY, SOFT_BURST, CLOVER, CIRCLE)

internal fun shapeDrawable(shape: WidgetShape): Int = when (shape) {
    ROUNDED, SCALLOPED -> R.drawable.widget_shape_rounded
    COOKIE -> R.drawable.widget_shape_cookie
    SUNNY -> R.drawable.widget_shape_sunny
    SOFT_BURST -> R.drawable.widget_shape_softburst
    CLOVER -> R.drawable.widget_shape_clover
    CIRCLE -> R.drawable.widget_shape_circle
    LEAF -> R.drawable.widget_shape_leaf
    PILL -> R.drawable.widget_shape_pill
    ARCH -> R.drawable.widget_shape_arch
}

/**
 * Polygons of the five centred shapes in a 100 by 100 box. The vector drawables are generated from these
 * (see [svgPath]) and the outline progress bitmap draws the same outline, so both agree.
 */
internal fun polygonFor(shape: WidgetShape): RoundedPolygon? = when (shape) {
    COOKIE -> RoundedPolygon.star(9, 50f, 40f, CornerRounding(15f), CornerRounding(15f), centerX = 50f, centerY = 50f)
    SUNNY -> RoundedPolygon.star(8, 50f, 42.5f, CornerRounding(15f), CornerRounding(15f), centerX = 50f, centerY = 50f)
    SOFT_BURST -> RoundedPolygon.star(12, 50f, 35f, CornerRounding(10f), CornerRounding(10f), centerX = 50f, centerY = 50f)
    CLOVER -> RoundedPolygon.star(4, 50f, 28f, CornerRounding(30f), CornerRounding(22f), centerX = 50f, centerY = 50f)
    CIRCLE -> RoundedPolygon.circle(8, 50f, 50f, 50f)
    else -> null
}

/** Vector drawable path data of [poly]. */
internal fun svgPath(poly: RoundedPolygon): String = buildString {
    val cubics = poly.cubics
    fun n(v: Float) = String.format(java.util.Locale.US, "%.2f", v)
    append("M").append(n(cubics.first().anchor0X)).append(",").append(n(cubics.first().anchor0Y))
    for (c in cubics) {
        append("C").append(n(c.control0X)).append(",").append(n(c.control0Y))
            .append(" ").append(n(c.control1X)).append(",").append(n(c.control1Y))
            .append(" ").append(n(c.anchor1X)).append(",").append(n(c.anchor1Y))
    }
    append("Z")
}

object WidgetShapes {
    /** Plan outline progress never exceeds this on its long side (spec 8.3). */
    const val OUTLINE_MAX_PX = 360

    /** Scalloped bitmaps are drawn at most at this multiple of the screen density (spec 8.3). */
    const val SCALLOP_MAX_DENSITY = 1.5f

    internal fun scaledSize(widthDp: Float, heightDp: Float, scale: Float, maxLongSidePx: Int): Pair<Int, Int> {
        var w = widthDp * scale
        var h = heightDp * scale
        val long = maxOf(w, h)
        if (long > maxLongSidePx) {
            val k = maxLongSidePx / long
            w *= k; h *= k
        }
        return maxOf(1, w.toInt()) to maxOf(1, h.toInt())
    }

    /**
     * White scalloped tile as an ALPHA_8 mask (one byte a pixel), tinted when drawn. Capped at 1.5x density
     * because a stretched vector would distort the waves.
     */
    fun scallopedMask(context: Context, size: DpSize): Bitmap {
        val density = minOf(context.resources.displayMetrics.density, SCALLOP_MAX_DENSITY)
        val (w, h) = scaledSize(size.width.value, size.height.value, density, maxLongSidePx = 1024)
        val bmp = createBitmap(w, h, Bitmap.Config.ALPHA_8)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        val r = 6f * density
        val inner = RectF(r, r, w - r, h - r)
        canvas.drawRoundRect(inner, r * 2, r * 2, paint)
        val perEdge = { len: Float -> maxOf(3, (len / (r * 2.6f)).toInt()) }
        val nx = perEdge(inner.width()); val ny = perEdge(inner.height())
        for (i in 0..nx) {
            val x = inner.left + inner.width() * i / nx
            canvas.drawCircle(x, inner.top, r, paint)
            canvas.drawCircle(x, inner.bottom, r, paint)
        }
        for (i in 0..ny) {
            val y = inner.top + inner.height() * i / ny
            canvas.drawCircle(inner.left, y, r, paint)
            canvas.drawCircle(inner.right, y, r, paint)
        }
        return bmp
    }

    internal fun outlinePath(shape: WidgetShape, w: Float, h: Float): Path {
        val poly = polygonFor(shape)
        if (poly != null) {
            val path = poly.toPath()
            val m = android.graphics.Matrix()
            m.setScale(minOf(w, h) / 100f, minOf(w, h) / 100f)
            m.postTranslate((w - minOf(w, h)) / 2f, (h - minOf(w, h)) / 2f)
            path.transform(m)
            return path
        }
        val rect = RectF(0f, 0f, w, h)
        val big = minOf(w, h) / 2f
        val radii = when (shape) {
            PILL -> floatArrayOf(big, big, big, big, big, big, big, big)
            LEAF -> floatArrayOf(big * 0.9f, big * 0.9f, 8f, 8f, big * 0.9f, big * 0.9f, 8f, 8f)
            ARCH -> floatArrayOf(big, big, big, big, 24f, 24f, 24f, 24f)
            else -> FloatArray(8) { minOf(big, 28f) }
        }
        return Path().apply { addRoundRect(rect, radii, Path.Direction.CW) }
    }

    /**
     * Plan progress drawn along the outline of [shape]: a track, and [fraction] of the outline in the
     * progress colour. At most 360 px on the long side.
     */
    fun outlineProgress(
        context: Context,
        shape: WidgetShape,
        size: DpSize,
        fraction: Float,
        trackColor: Int,
        progressColor: Int,
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        val (w, h) = scaledSize(size.width.value, size.height.value, density, OUTLINE_MAX_PX)
        val bmp = createBitmap(w, h)
        val canvas = Canvas(bmp)
        val stroke = minOf(w, h) * 0.06f
        val path = outlinePath(shape, w - stroke, h - stroke)
        canvas.translate(stroke / 2f, stroke / 2f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
        }
        paint.color = trackColor
        canvas.drawPath(path, paint)
        val f = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)
        if (f > 0f) {
            val measure = PathMeasure(path, false)
            val seg = Path()
            measure.getSegment(0f, measure.length * f, seg, true)
            paint.color = progressColor
            canvas.drawPath(seg, paint)
        }
        return bmp
    }
}

/**
 * The tinted shape behind a widget's content. Vector or shape drawables, except Scalloped which is a
 * small ALPHA_8 bitmap counted against [budget]. [fill] may be a day/night provider.
 */
@Composable
internal fun ShapedBackground(
    kind: WidgetKind,
    saved: WidgetShape,
    size: DpSize,
    fill: ColorProvider,
    budget: ImageBudget,
    modifier: GlanceModifier = GlanceModifier.fillMaxSize(),
) {
    val shape = effectiveShape(kind, size, saved)
    val context = LocalContext.current
    val mask = if (shape == SCALLOPED) {
        try {
            WidgetShapes.scallopedMask(context, size).takeIf { budget.add(it) }
        } catch (_: Throwable) {
            null
        }
    } else null
    val provider = if (mask != null) ImageProvider(mask) else ImageProvider(shapeDrawable(shape))
    Image(
        provider = provider,
        contentDescription = null,
        modifier = modifier,
        contentScale = if (shape in CENTRED_SHAPES) ContentScale.Fit else ContentScale.FillBounds,
        colorFilter = ColorFilter.tint(fill),
    )
}
