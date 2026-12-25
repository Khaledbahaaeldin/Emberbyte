package io.github.khaledbahaaeldin.emberbyte.widget

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.toPath
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.data.ThemeMode
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.EmberbytePalette
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.ThemePresets

@StringRes
internal fun shapeLabel(shape: WidgetShape): Int = when (shape) {
    WidgetShape.ROUNDED -> R.string.w_shape_rounded
    WidgetShape.COOKIE -> R.string.w_shape_cookie
    WidgetShape.SUNNY -> R.string.w_shape_sunny
    WidgetShape.SOFT_BURST -> R.string.w_shape_softburst
    WidgetShape.CLOVER -> R.string.w_shape_clover
    WidgetShape.CIRCLE -> R.string.w_shape_circle
    WidgetShape.LEAF -> R.string.w_shape_leaf
    WidgetShape.SCALLOPED -> R.string.w_shape_scalloped
    WidgetShape.PILL -> R.string.w_shape_pill
    WidgetShape.ARCH -> R.string.w_shape_arch
}

/** The same silhouettes the widget draws, as a Compose shape for the live preview and the shape row. */
internal fun composeShapeOf(shape: WidgetShape): Shape = when (shape) {
    WidgetShape.ROUNDED -> CornerShape(24f, 24f, 24f, 24f)
    WidgetShape.PILL -> CornerShape(-1f, -1f, -1f, -1f)
    WidgetShape.LEAF -> CornerShape(40f, 6f, 40f, 6f)
    WidgetShape.ARCH -> CornerShape(52f, 52f, 20f, 20f)
    WidgetShape.SCALLOPED -> ScallopedShape
    else -> PolygonShape(shape)
}

/** Corner radii in dp, clockwise from the top-left (a negative value is a full half-height pill corner). */
private class CornerShape(private val tl: Float, private val tr: Float, private val br: Float, private val bl: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        fun r(v: Float) = if (v < 0f) size.minDimension / 2f else minOf(v * density.density, size.minDimension / 2f)
        return Outline.Rounded(
            androidx.compose.ui.geometry.RoundRect(
                Rect(Offset.Zero, size),
                androidx.compose.ui.geometry.CornerRadius(r(tl)), androidx.compose.ui.geometry.CornerRadius(r(tr)),
                androidx.compose.ui.geometry.CornerRadius(r(br)), androidx.compose.ui.geometry.CornerRadius(r(bl)),
            ),
        )
    }
}

private class PolygonShape(private val shape: WidgetShape) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val poly = polygonFor(shape) ?: return Outline.Rectangle(Rect(Offset.Zero, size))
        val path = poly.toPath().asComposePath()
        val side = minOf(size.width, size.height)
        val m = androidx.compose.ui.graphics.Matrix()
        m.translate((size.width - side) / 2f, (size.height - side) / 2f)
        m.scale(side / 100f, side / 100f)
        path.transform(m)
        return Outline.Generic(path)
    }
}

private object ScallopedShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = 6f * density.density
        val inner = Rect(r, r, size.width - r, size.height - r)
        var path = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(inner, androidx.compose.ui.geometry.CornerRadius(r * 2))) }
        fun bump(x: Float, y: Float) {
            val c = Path().apply { addOval(Rect(Offset(x, y), r)) }
            path = Path.combine(PathOperation.Union, path, c)
        }
        val nx = maxOf(3, (inner.width / (r * 2.6f)).toInt())
        val ny = maxOf(3, (inner.height / (r * 2.6f)).toInt())
        for (i in 0..nx) { val x = inner.left + inner.width * i / nx; bump(x, inner.top); bump(x, inner.bottom) }
        for (i in 0..ny) { val y = inner.top + inner.height * i / ny; bump(inner.left, y); bump(inner.right, y) }
        return Outline.Generic(path)
    }
}

/** A small sample of the widget in the chosen shape and colours. */
@Composable
internal fun WidgetPreview(kind: WidgetKind, shape: WidgetShape, palette: EmberbytePalette, modifier: Modifier = Modifier) {
    val wide = kind == WidgetKind.TODAY && shape in setOf(WidgetShape.SCALLOPED, WidgetShape.ARCH) ||
        kind in setOf(WidgetKind.OVERVIEW, WidgetKind.DASHBOARD, WidgetKind.WEEK, WidgetKind.TOP_APPS, WidgetKind.ALL_PLANS, WidgetKind.DATA_BAR) ||
        shape == WidgetShape.PILL
    val height = if (kind == WidgetKind.DATA_BAR) 64.dp else 150.dp
    val width = if (wide) 300.dp else 150.dp
    Box(
        modifier = modifier
            .size(width, height)
            .clip(composeShapeOf(shape))
            .background(palette.surface),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.w_today), color = palette.muted, style = MaterialTheme.typography.labelMedium)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(stringResource(R.string.w_cfg_sample_value), color = palette.primary, style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.size(3.dp))
                Text(stringResource(R.string.w_cfg_sample_unit), color = palette.primary, style = MaterialTheme.typography.titleSmall)
            }
            Text(stringResource(R.string.w_cfg_sample_caption), color = palette.text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun WidgetConfigScreen(
    model: WidgetConfigModel,
    title: String,
    appThemeMode: ThemeMode,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val config = model.config
    val palettes by produceState<WidgetPalettes?>(null, config) { value = WidgetTheme.resolvePalettes(context, config) }
    val preview = palettes?.forContext(context)

    Column(
        modifier = Modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall)

        Text(stringResource(R.string.w_cfg_preview), style = MaterialTheme.typography.titleSmall)
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (preview != null) WidgetPreview(model.kind, model.shownShape, preview)
        }

        Text(stringResource(R.string.w_cfg_shape), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (shape in model.shapes) {
                val chosen = shape == model.shownShape
                val label = stringResource(shapeLabel(shape))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable { model.selectShape(shape) }
                        .semantics { selected = chosen; contentDescription = label }
                        .padding(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(composeShapeOf(shape))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = if (chosen) 1f else 0.35f))
                            .then(if (chosen) Modifier.border(BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface), composeShapeOf(shape)) else Modifier),
                    )
                    Text(label, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Text(stringResource(R.string.w_cfg_theme), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (id in model.themeIds) {
                val chosen = id == config.themeId
                val preset = ThemePresets.firstOrNull { it.id == id }
                val name = preset?.name ?: stringResource(R.string.w_cfg_same_as_app)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable { model.selectTheme(id) }
                        .semantics { selected = chosen; contentDescription = name }
                        .padding(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(preset?.dark?.primary ?: MaterialTheme.colorScheme.primary)
                            .then(if (chosen) Modifier.border(BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface), CircleShape) else Modifier),
                    )
                    Text(name, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Text(stringResource(R.string.w_cfg_mode), style = MaterialTheme.typography.titleSmall)
        val shownMode = model.shownMode(appThemeMode)
        val modes = listOf(
            WidgetMode.AUTO to R.string.w_cfg_auto,
            WidgetMode.LIGHT to R.string.w_cfg_light,
            WidgetMode.DARK to R.string.w_cfg_dark,
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            modes.forEachIndexed { i, (mode, label) ->
                SegmentedButton(
                    selected = shownMode == mode,
                    onClick = { model.selectMode(mode) },
                    shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                ) { Text(stringResource(label)) }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.w_cfg_cancel)) }
            Button(onClick = onSave, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.w_cfg_save)) }
        }
    }
}
