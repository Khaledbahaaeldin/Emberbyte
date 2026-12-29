package io.github.khaledbahaaeldin.emberbyte.widget

import io.github.khaledbahaaeldin.emberbyte.ui.design.format.withArabicDigits
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.localDigits
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.data.UnitSystem
import io.github.khaledbahaaeldin.emberbyte.engine.model.PlanState
import io.github.khaledbahaaeldin.emberbyte.engine.plan.percentUsed
import io.github.khaledbahaaeldin.emberbyte.home.toByteUnits
import io.github.khaledbahaaeldin.emberbyte.nav.DeepLinks
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.formatBytes
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BudgetStateUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.WidgetType
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.EmberbytePalette
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** What a widget has to say, decided once from the data (spec 8.4). */
internal enum class WidgetState { NO_ACCESS, NO_PLAN, STARTS_LATER, OK, NEARLY_OUT, OVER_CAP }

/** The last sample is "old" after this long (spec 8.4). */
internal const val STALE_AFTER_MINUTES = 30L

/** Same thresholds the rest of the widgets always used: 80% is a warning, the cap is exceeded. */
internal fun budgetStateOf(plan: PlanState): BudgetStateUi = when {
    plan.effectiveCapBytes > 0L && (plan.usedBytes >= plan.effectiveCapBytes || plan.remainingBytes <= 0L) -> BudgetStateUi.Exceeded
    plan.fractionUsed >= 1.0f -> BudgetStateUi.Exceeded
    plan.percentUsed() >= 80 -> BudgetStateUi.Warning
    else -> BudgetStateUi.Ok
}

/**
 * The percentage a widget shows. It never disagrees with the state: a plan the card calls over the cap reads
 * at least 100%, which includes a plan with no cap that has used data (the engine's own figure is 0% there).
 */
internal fun percentOf(plan: PlanState): Int {
    val percent = plan.percentUsed()
    return if (!plan.isDormant && budgetStateOf(plan) == BudgetStateUi.Exceeded) maxOf(percent, 100) else percent
}

internal fun stateOf(d: WidgetData): WidgetState {
    if (!d.permissionGranted) return WidgetState.NO_ACCESS
    val plan = d.plan
    if (plan == null) {
        return if (d.dormantText != null || d.allPlans.isNotEmpty()) WidgetState.STARTS_LATER else WidgetState.NO_PLAN
    }
    if (plan.isDormant) return WidgetState.STARTS_LATER
    return when (budgetStateOf(plan)) {
        BudgetStateUi.Exceeded -> WidgetState.OVER_CAP
        BudgetStateUi.Warning -> WidgetState.NEARLY_OUT
        BudgetStateUi.Ok -> WidgetState.OK
    }
}

/** True when the last usage sample is older than [STALE_AFTER_MINUTES] at render time. Unknown is not old. */
internal fun isStale(d: WidgetData): Boolean {
    val last = d.lastSampleAt ?: return false
    return Duration.between(last, d.now) > Duration.ofMinutes(STALE_AFTER_MINUTES)
}

internal fun Context.ws(@StringRes id: Int, vararg args: Any): String = withArabicDigits().getString(id, *args)

internal fun bytesText(bytes: Long, units: UnitSystem): String {
    val f = formatBytes(bytes.coerceAtLeast(0L), units.toByteUnits())
    return "${f.value} ${f.unit}"
}

internal fun dateText(at: Instant, zone: ZoneId, locale: Locale): String =
    localDigits(DateTimeFormatter.ofPattern("d MMM", locale).format(at.atZone(zone)))

internal fun timeText(at: Instant, zone: ZoneId, locale: Locale): String =
    localDigits(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(at.atZone(zone)))

internal fun Context.leftText(d: WidgetData, remaining: Long): String =
    if (remaining <= 0L) ws(R.string.w_no_data_left) else ws(R.string.w_left, bytesText(remaining, d.units))

internal fun Context.startsText(d: WidgetData): String {
    val dormant = d.allPlans.filter { it.isDormant }.mapNotNull { it.startsAt }.minOrNull()
    val starts = dormant ?: d.plan?.takeIf { it.isDormant }?.startsAt
    return when {
        starts != null -> ws(R.string.w_starts_on, dateText(starts, d.zone, d.locale))
        d.dormantText != null -> d.dormantText
        else -> ws(R.string.w_starts_next_cycle)
    }
}

/** "Runs out 14 Oct" when the forecast of the front plan has a date. */
internal fun Context.runOutText(d: WidgetData): String? {
    val at = d.forecast?.runOutExpected ?: return null
    return ws(R.string.w_runs_out_on, dateText(at, d.zone, d.locale))
}

internal fun Context.updatedText(d: WidgetData): String? =
    if (isStale(d)) d.lastSampleAt?.let { ws(R.string.w_updated_at, timeText(it, d.zone, d.locale)) } else null

/** The one line under a figure, by state. */
internal fun Context.captionFor(d: WidgetData, state: WidgetState): String = when (state) {
    WidgetState.NO_ACCESS -> ws(R.string.w_cant_read)
    WidgetState.NO_PLAN -> ws(R.string.w_no_plan)
    WidgetState.STARTS_LATER -> startsText(d)
    WidgetState.OVER_CAP -> ws(R.string.w_over_cap)
    WidgetState.NEARLY_OUT -> runOutText(d) ?: leftText(d, d.plan?.remainingBytes ?: 0L)
    WidgetState.OK -> leftText(d, d.plan?.remainingBytes ?: 0L)
}

/** How a card is filled and what colour its ink is. Nearly out is warning with dark ink, over the cap is danger. */
internal enum class Tone {
    NORMAL, WARN, DANGER, DASHED;

    fun fill(p: EmberbytePalette): Color = when (this) { WARN -> p.warn; DANGER -> p.danger; else -> p.surface }
    fun text(p: EmberbytePalette): Color = when (this) { WARN -> p.onWarn; DANGER -> p.onDanger; else -> p.text }
    fun muted(p: EmberbytePalette): Color = when (this) { WARN -> p.onWarn; DANGER -> p.onDanger; else -> p.muted }
    fun accent(p: EmberbytePalette): Color = when (this) { WARN -> p.onWarn; DANGER -> p.onDanger; else -> p.primary }
}

internal fun toneOf(state: WidgetState): Tone = when (state) {
    WidgetState.NEARLY_OUT -> Tone.WARN
    WidgetState.OVER_CAP -> Tone.DANGER
    WidgetState.STARTS_LATER -> Tone.DASHED
    else -> Tone.NORMAL
}

internal fun homeAction(context: Context): Action = actionStartActivity(DeepLinks.intent(context, DeepLinks.HOME))
internal fun plansAction(context: Context): Action = actionStartActivity(DeepLinks.intent(context, DeepLinks.PLANS))
internal fun planAction(context: Context, planId: Long): Action = actionStartActivity(DeepLinks.intent(context, DeepLinks.plan(planId)))
internal fun historyAction(context: Context): Action = actionStartActivity(DeepLinks.intent(context, DeepLinks.HISTORY))

@Composable
internal fun WText(
    text: String,
    color: ColorProvider,
    size: TextUnit,
    bold: Boolean = false,
    maxLines: Int = 1,
    align: TextAlign? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    Text(
        text = text,
        style = TextStyle(
            color = color,
            fontSize = size,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            textAlign = align,
        ),
        maxLines = maxLines,
        modifier = modifier,
    )
}

/**
 * The shaped, tinted, clickable card every widget sits on. [overlay] is drawn over the shape and under the
 * content without padding (the plan outline). [fillOf] overrides the tone's fill.
 */
@Composable
internal fun WidgetCard(
    kind: WidgetKind,
    config: WidgetConfig,
    palettes: WidgetPalettes,
    budget: ImageBudget,
    size: DpSize,
    tone: Tone,
    action: Action,
    description: String,
    fillOf: ((EmberbytePalette) -> Color)? = null,
    contentAlignment: Alignment = Alignment.Center,
    padding: androidx.compose.ui.unit.Dp? = null,
    overlay: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = effectiveShape(kind, size, config.shape)
    val pad = padding ?: if (shape in CENTRED_SHAPES) 22.dp else 12.dp
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(action)
            .semantics { contentDescription = description },
    ) {
        if (tone == Tone.DASHED) {
            Image(
                provider = ImageProvider(R.drawable.widget_shape_dashed),
                contentDescription = null,
                modifier = GlanceModifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
                colorFilter = ColorFilter.tint(palettes.colour { it.muted }),
            )
        } else {
            ShapedBackground(kind, config.shape, size, palettes.colour { fillOf?.invoke(it) ?: tone.fill(it) }, budget)
        }
        overlay?.invoke()
        Box(
            modifier = GlanceModifier.fillMaxSize().padding(pad),
            contentAlignment = contentAlignment,
        ) { content() }
    }
}

/** An inner tile of the tiled widgets. */
@Composable
internal fun Tile(fill: ColorProvider, modifier: GlanceModifier, content: @Composable () -> Unit) {
    if (android.os.Build.VERSION.SDK_INT >= 31) {
        Box(modifier = modifier.background(fill).cornerRadius(16.dp)) { content() }
    } else {
        Box(modifier = modifier) {
            Image(
                provider = ImageProvider(R.drawable.widget_shape_rounded),
                contentDescription = null,
                modifier = GlanceModifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
                colorFilter = ColorFilter.tint(fill),
            )
            content()
        }
    }
}

/** "Can't read usage" with an Allow pill, for every widget when usage access is missing. */
@Composable
internal fun PermissionContent(palettes: WidgetPalettes, tone: Tone = Tone.NORMAL) {
    val context = LocalContext.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
        WText(context.ws(R.string.w_cant_read), palettes.colour { tone.text(it) }, WidgetType.Title, bold = true, maxLines = 2, align = TextAlign.Center)
        Spacer(GlanceModifier.height(6.dp))
        Pill(context.ws(R.string.w_allow), palettes)
    }
}

@Composable
internal fun Pill(text: String, palettes: WidgetPalettes) {
    Box(
        modifier = GlanceModifier
            .background(palettes.colour { it.primary })
            .cornerRadius(14.dp)
            .padding(horizontal = 14.dp, vertical = 5.dp),
    ) {
        WText(text, palettes.colour { it.onPrimary }, WidgetType.Label, bold = true)
    }
}
