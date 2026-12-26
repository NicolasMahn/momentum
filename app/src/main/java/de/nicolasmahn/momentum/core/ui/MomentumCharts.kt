package de.nicolasmahn.momentum.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One bar of [ValueBars]: how tall it stands, and what is said above and under it. */
internal data class ValueBar(
    val value: Double,
    /** Its number, or null for a bar that says nothing. */
    val valueText: String? = null,
    val label: String? = null,
    /** Whether its week is not over: it stands on stripes, so a short bar reads as "so far". */
    val running: Boolean = false,
)

/**
 * Amounts in a row as bars that say their own numbers. Where the numbers have no room above every
 * bar, a line at the tallest says the scale instead, so no bar is ever left without one. Labels
 * under the bars keep the last and drop those that would touch. [goal] draws a dashed line, which
 * the words over the chart name: beside it there is a bar in the way. The chart is one element for
 * TalkBack, which hears [description].
 */
@Composable
internal fun ValueBars(
    bars: List<ValueBar>,
    description: String,
    modifier: Modifier = Modifier,
    height: Dp = 88.dp,
    /** The value a bar of no height has: 0 for an amount, just below the smallest for a speed. */
    floor: Double = 0.0,
    goal: Double? = null,
    colors: ViewColors = LocalViewColors.current,
) {
    val measurer = rememberTextMeasurer()
    val valueStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurface)
    val quietStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val idle = MaterialTheme.colorScheme.outlineVariant
    val guide = MaterialTheme.colorScheme.outline
    val values = remember(bars, valueStyle) { bars.map { bar -> bar.valueText?.let { measurer.measure(it, valueStyle) } } }
    val labels = remember(bars, quietStyle) { bars.map { bar -> bar.label?.let { measurer.measure(it, quietStyle) } } }
    val scale = remember(bars, quietStyle) { bars.maxByOrNull { it.value }?.valueText?.let { measurer.measure(it, quietStyle) } }
    val density = LocalDensity.current
    val textHeight = with(density) { measurer.measure("0", valueStyle).size.height.toDp() }
    val above = textHeight + LabelGap
    val below = if (labels.any { it != null }) textHeight + LabelGap else 0.dp

    Canvas(
        modifier.fillMaxWidth().height(above + height + below).clearAndSetSemantics { contentDescription = description },
    ) {
        if (bars.isEmpty()) return@Canvas
        val top = above.toPx()
        val room = height.toPx()
        val ground = top + room
        val highest = maxOf(bars.maxOf { it.value }, goal ?: 0.0)
        val range = (highest - floor).takeIf { it > 0.0 } ?: 1.0
        fun heightOf(value: Double) = (room * ((value - floor) / range)).toFloat().coerceIn(0f, room)
        val goalLine = goal?.let { ground - heightOf(it) }
        val slot = size.width / bars.size
        val barWidth = minOf(slot * BarFraction, MaximumBarWidth.toPx()).coerceAtLeast(1f)
        val corner = CornerRadius(minOf(barWidth / 2f, BarCorner.toPx()))
        val valuesFit = values.all { it == null || it.size.width + ValueGap.toPx() <= slot }
        val ink = colors.accent
        // An empty week is a tick on the ground, so it reads as a week and not as a gap in the chart.
        fun drawnHeightOf(bar: ValueBar) = if (bar.value > floor) heightOf(bar.value).coerceAtLeast(MinimumBar.toPx()) else IdleBar.toPx()

        bars.forEachIndexed { index, bar ->
            val centre = slot * index + slot / 2f
            val left = centre - barWidth / 2f
            if (bar.running) {
                drawRoundRect(colors.container, Offset(left, top), Size(barWidth, room), corner)
                drawRunningStripes(Offset(left, top), Size(barWidth, room), corner, colors.ledge)
            }
            val drawn = drawnHeightOf(bar)
            drawRoundRect(
                color = if (bar.value > floor) ink else idle,
                topLeft = Offset(left, ground - drawn),
                size = Size(barWidth, drawn),
                cornerRadius = corner,
            )
            if (valuesFit) values[index]?.let { text ->
                // Over the stripes a number would not read, so a running bar's stands on top of them.
                val under = if (bar.running) top else ground - drawn
                drawText(text, topLeft = Offset(centre - text.size.width / 2f, under - text.size.height - 1.dp.toPx()))
            }
        }
        if (!valuesFit && scale != null) {
            // At the tallest bar it names, which a higher goal leaves below the top. Its number stands
            // over the goal's line where that would run through it.
            val y = ground - bars.maxOf(::drawnHeightOf)
            val textRoom = scale.size.height + 1.dp.toPx()
            val under = goalLine?.takeIf { it < y && it > y - textRoom } ?: y
            drawLine(guide, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx(), alpha = GuideAlpha)
            drawText(scale, topLeft = Offset(0f, under - textRoom))
        }
        if (goalLine != null) {
            drawLine(guide, Offset(0f, goalLine), Offset(size.width, goalLine), strokeWidth = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
        }
        drawLabels(labels, y = ground + LabelGap.toPx()) { slot * it + slot / 2f }
    }
}

/** One point of [ValueLine], at its place in the time shown: 0 at the left end, 1 at the right. */
internal data class ValuePoint(val place: Float, val value: Double)

/**
 * One thing measured again and again, as a line with a dot for each time. [firstText] and
 * [lastText] say the numbers it begins and ends with, [firstLabel] and [lastLabel] when that was;
 * [lowerIsHigher] turns it over for a time, where less of it is faster.
 */
@Composable
internal fun ValueLine(
    points: List<ValuePoint>,
    firstText: String,
    lastText: String,
    firstLabel: String,
    lastLabel: String,
    description: String,
    modifier: Modifier = Modifier,
    height: Dp = 72.dp,
    lowerIsHigher: Boolean = false,
    colors: ViewColors = LocalViewColors.current,
) {
    val measurer = rememberTextMeasurer()
    val valueStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurface)
    val quietStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val first = remember(firstText, valueStyle) { measurer.measure(firstText, valueStyle) }
    val last = remember(lastText, valueStyle) { measurer.measure(lastText, valueStyle) }
    val labels = remember(firstLabel, lastLabel, quietStyle) { listOf(measurer.measure(firstLabel, quietStyle), measurer.measure(lastLabel, quietStyle)) }
    val ground = MaterialTheme.colorScheme.background
    val density = LocalDensity.current
    val above = with(density) { last.size.height.toDp() } + LabelGap
    val below = with(density) { labels.first().size.height.toDp() } + LabelGap

    Canvas(
        modifier.fillMaxWidth().height(above + height + below).clearAndSetSemantics { contentDescription = description },
    ) {
        if (points.isEmpty()) return@Canvas
        val dot = LineDot.toPx()
        val low = points.minOf { it.value }
        val range = points.maxOf { it.value } - low
        val top = above.toPx()
        val room = height.toPx() - dot * 2
        fun at(point: ValuePoint): Offset {
            val share = if (range == 0.0) 0.5f else ((point.value - low) / range).toFloat()
            return Offset(dot + (size.width - dot * 2) * point.place, top + dot + room * (if (lowerIsHigher) share else 1f - share))
        }
        val places = points.map(::at)
        if (places.size > 1) {
            val path = Path().apply {
                moveTo(places.first().x, places.first().y)
                places.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(path, colors.accent, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        // Dots closer than they are wide would only thicken the line; the ends always stand.
        val crowded = places.zipWithNext().any { (a, b) -> b.x - a.x < dot * 3 }
        places.forEachIndexed { index, place ->
            if (crowded && index != 0 && index != places.lastIndex) return@forEachIndexed
            drawCircle(ground, radius = dot + 1.5.dp.toPx(), center = place)
            drawCircle(colors.accent, radius = dot, center = place)
        }
        fun textAbove(text: TextLayoutResult, place: Offset) = drawText(
            text,
            topLeft = Offset((place.x - text.size.width / 2f).coerceIn(0f, (size.width - text.size.width).coerceAtLeast(0f)), place.y - dot - text.size.height - 2.dp.toPx()),
        )
        textAbove(last, places.last())
        if (places.size > 1 && places.last().x - places.first().x > first.size.width + last.size.width) textAbove(first, places.first())
        val foot = top + height.toPx() + LabelGap.toPx()
        if (places.size == 1) {
            drawLabels(labels.takeLast(1), foot) { places.last().x }
        } else {
            drawLabels(labels, foot) { places[if (it == 0) 0 else places.lastIndex].x }
        }
    }
}

/**
 * Labels under a chart, each centred on its place but never past an edge. The last says where the
 * chart ends, so it always stands; from there back, one that would touch the one drawn is left out.
 */
private fun DrawScope.drawLabels(labels: List<TextLayoutResult?>, y: Float, centreOf: (Int) -> Float) {
    var free = Float.POSITIVE_INFINITY
    for (index in labels.indices.reversed()) {
        val text = labels[index] ?: continue
        val left = (centreOf(index) - text.size.width / 2f).coerceIn(0f, (size.width - text.size.width).coerceAtLeast(0f))
        if (left + text.size.width + LabelSpacing.toPx() > free) continue
        drawText(text, topLeft = Offset(left, y))
        free = left
    }
}

/** Diagonal stripes over the ground of a bar whose week is not over, clipped to its rounded shape. */
internal fun DrawScope.drawRunningStripes(topLeft: Offset, size: Size, corner: CornerRadius, color: Color) {
    val shape = Path().apply { addRoundRect(RoundRect(topLeft.x, topLeft.y, topLeft.x + size.width, topLeft.y + size.height, corner)) }
    clipPath(shape) {
        var x = topLeft.x - size.height
        while (x < topLeft.x + size.width) {
            drawLine(color, Offset(x, topLeft.y + size.height), Offset(x + size.height, topLeft.y), strokeWidth = StripeWidth.toPx())
            x += StripeGap.toPx()
        }
    }
}

private const val BarFraction = 0.72f
private const val GuideAlpha = 0.6f
private val MaximumBarWidth = 40.dp
private val BarCorner = 4.dp
private val MinimumBar = 4.dp
private val IdleBar = 3.dp
private val LineDot = 3.5.dp
private val LabelGap = 4.dp
private val ValueGap = 4.dp
private val LabelSpacing = 8.dp
private val StripeGap = 5.dp
private val StripeWidth = 1.5.dp
