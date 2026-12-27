package de.nicolasmahn.momentum.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** A number on a chart's vertical axis, and how it is written there. */
internal data class AxisNumber(val value: Double, val text: String)

/** A date written under a chart, at its place from 0 at the left end to 1 at the right. */
internal data class AxisDate(val place: Float, val text: String)

/** One point of a [LineChart], at its place in the time shown: 0 at the left end, 1 at the right. */
internal data class ValuePoint(val place: Float, val value: Double)

/**
 * The numbers an axis says so that it holds everything from [low] to [high]: multiples of the first
 * of [steps] that needs no more than [MostAxisSteps] of them. A line that never moves gets one step
 * of room on either side.
 */
internal fun axisNumbers(low: Double, high: Double, steps: Sequence<Double>): List<Double> {
    fun reach(step: Double): Pair<Double, Double> {
        val first = floor(low / step)
        val last = ceil(high / step)
        return if (first == last) (if (low == 0.0) 0.0 else first - 1) to last + 1 else first to last
    }
    val step = steps.first { step -> reach(step).let { (first, last) -> last - first <= MostAxisSteps } }
    val (first, last) = reach(step)
    return (0..(last - first).roundToInt()).map { (first + it) * step }
}

/** Steps a person counts in: [from], then 1, 2 and 5 times every power of ten above it. */
internal fun countingSteps(from: Double): Sequence<Double> = sequence {
    var power = from
    while (true) {
        yield(power)
        yield(power * 2)
        yield(power * 5)
        power *= 10
    }
}

/**
 * Amounts in a row as bars, over an axis that says how much and dates that say when. Touching or
 * dragging picks a bar, whose number the page then says; touching it again lets it go. [goal] is a
 * dashed line named on the axis. The chart is one element for TalkBack, which hears [description].
 */
@Composable
internal fun BarChart(
    values: List<Double>,
    axis: List<AxisNumber>,
    dates: List<AxisDate>,
    description: String,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    goal: AxisNumber? = null,
    height: Dp = ChartHeight,
    /** A bar that stays bright whichever is touched: the one the others are compared with. */
    kept: Int? = null,
    colors: ViewColors = LocalViewColors.current,
) {
    val points = remember(values) { values.mapIndexed { index, value -> ValuePoint(barPlace(index, values.size), value) } }
    ChartFrame(axis, dates, goal, points, description, selected, onSelect, height, modifier) { plot ->
        val width = minOf(plot.width / values.size * BarFraction, MaximumBarWidth.toPx()).coerceAtLeast(1f)
        val corner = CornerRadius(minOf(width / 2f, BarCorner.toPx()))
        points.forEachIndexed { index, (place, value) ->
            if (value <= 0.0) return@forEachIndexed
            val top = minOf(plot.yOf(value), plot.bottom - MinimumBar.toPx())
            drawRoundRect(
                color = colors.accent,
                topLeft = Offset(plot.xOf(place) - width / 2f, top),
                size = Size(width, plot.bottom - top),
                cornerRadius = corner,
                alpha = if (selected == null || index == selected || index == kept) 1f else UnselectedAlpha,
            )
        }
    }
}

/** Where the bar at [index] of [count] stands, for the date under it. */
internal fun barPlace(index: Int, count: Int): Float = (index + 0.5f) / count

/**
 * One thing measured again and again, as a line with a dot for each time, over the same axis,
 * dates and touch as [BarChart]. The [selected] point is the large one, and the newest while none is.
 */
@Composable
internal fun LineChart(
    points: List<ValuePoint>,
    axis: List<AxisNumber>,
    dates: List<AxisDate>,
    description: String,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = ChartHeight,
    colors: ViewColors = LocalViewColors.current,
) {
    val ground = MaterialTheme.colorScheme.background
    ChartFrame(axis, dates, null, points, description, selected, onSelect, height, modifier) { plot ->
        val spots = points.map { Offset(plot.xOf(it.place), plot.yOf(it.value)) }
        if (spots.size > 1) {
            val line = Path().apply {
                moveTo(spots.first().x, spots.first().y)
                spots.drop(1).forEach { lineTo(it.x, it.y) }
            }
            val under = Path().apply {
                addPath(line)
                lineTo(spots.last().x, plot.bottom)
                lineTo(spots.first().x, plot.bottom)
                close()
            }
            drawPath(under, Brush.verticalGradient(listOf(colors.accent.copy(alpha = FillAlpha), colors.accent.copy(alpha = 0f)), startY = plot.top, endY = plot.bottom))
            drawPath(line, colors.accent, style = Stroke(width = LineWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        val dot = LineDot.toPx()
        val large = selected ?: spots.lastIndex
        // Dots closer than they are wide would only thicken the line.
        val crowded = spots.zipWithNext().any { (a, b) -> b.x - a.x < dot * 3 }
        spots.forEachIndexed { index, spot ->
            if (index == large || (crowded && spots.size > 1)) return@forEachIndexed
            drawCircle(ground, radius = dot + DotRing.toPx(), center = spot)
            drawCircle(colors.accent, radius = dot, center = spot)
        }
        spots.getOrNull(large)?.let { spot ->
            drawCircle(ground, radius = SelectedDot.toPx() + DotRing.toPx(), center = spot)
            drawCircle(colors.accent, radius = SelectedDot.toPx(), center = spot)
        }
    }
}

/** Where a chart draws, between its axis on the left and its dates below. */
private class ChartPlot(val left: Float, val top: Float, val right: Float, val bottom: Float, private val low: Double, private val high: Double) {
    val width: Float get() = right - left

    fun xOf(place: Float): Float = left + width * place

    fun yOf(value: Double): Float = bottom - ((bottom - top) * ((value - low) / (high - low))).toFloat()
}

/** What every chart shares: the axis with its lines, the goal, the dates, and picking one of [points] by touch. */
@Composable
private fun ChartFrame(
    axis: List<AxisNumber>,
    dates: List<AxisDate>,
    goal: AxisNumber?,
    points: List<ValuePoint>,
    description: String,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    height: Dp,
    modifier: Modifier,
    drawValues: DrawScope.(ChartPlot) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val quiet = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val strong = quiet.copy(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
    val line = MaterialTheme.colorScheme.outlineVariant
    val goalLine = MaterialTheme.colorScheme.onSurface
    val numbers = remember(axis, quiet) { axis.map { it.value to measurer.measure(it.text, quiet) } }
    val goalNumber = remember(goal, strong) { goal?.let { it.value to measurer.measure(it.text, strong) } }
    val labels = remember(dates, quiet) { dates.map { it.place to measurer.measure(it.text, quiet) } }
    val density = LocalDensity.current
    val textHeight = remember(quiet, density) { with(density) { measurer.measure("0", quiet).size.height.toDp() } }
    val numberColumn = (listOfNotNull(goalNumber) + numbers).maxOfOrNull { it.second.size.width } ?: 0

    val currentSelected by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    fun plotIn(size: Size): ChartPlot = with(density) {
        ChartPlot(
            left = numberColumn + AxisGap.toPx(),
            top = textHeight.toPx() / 2f,
            right = size.width,
            bottom = textHeight.toPx() / 2f + height.toPx(),
            low = axis.first().value,
            high = axis.last().value,
        )
    }
    /** Two things of one day stand over each other, so between those the height of the touch decides. */
    fun nearest(at: Offset, size: IntSize): Int? {
        if (axis.size < 2) return null
        val plot = plotIn(size.toSize())
        return points.indices.minWithOrNull(compareBy({ abs(plot.xOf(points[it].place) - at.x) }, { abs(plot.yOf(points[it].value) - at.y) }))
    }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(textHeight / 2 + height + LabelGap + textHeight)
            .pointerInput(points, axis, numberColumn) {
                detectTapGestures { at -> nearest(at, size)?.let { select(it.takeUnless { touched -> touched == currentSelected }) } }
            }
            .pointerInput(points, axis, numberColumn) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    nearest(change.position, size)?.takeIf { it != currentSelected }?.let { select(it) }
                }
            }
            .clearAndSetSemantics { contentDescription = description },
    ) {
        if (axis.size < 2) return@Canvas
        val plot = plotIn(size)
        fun number(text: TextLayoutResult, y: Float) = drawText(text, topLeft = Offset(numberColumn - text.size.width.toFloat(), y - text.size.height / 2f))
        val goalAt = goalNumber?.let { plot.yOf(it.first) }
        numbers.forEach { (value, text) ->
            val y = plot.yOf(value)
            drawLine(line, Offset(plot.left, y), Offset(plot.right, y), strokeWidth = 1.dp.toPx())
            if (goalAt == null || abs(goalAt - y) > text.size.height * GoalClearance) number(text, y)
        }
        drawValues(plot)
        if (goalNumber != null && goalAt != null) {
            val dash = GoalDash.toPx()
            drawLine(goalLine, Offset(plot.left, goalAt), Offset(plot.right, goalAt), strokeWidth = GoalStroke.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
            number(goalNumber.second, goalAt)
        }
        drawDates(labels, plot)
    }
}

/**
 * The dates under a chart, each centred on its place but never past an edge. From the last back,
 * one that would touch the one drawn is left out.
 */
private fun DrawScope.drawDates(labels: List<Pair<Float, TextLayoutResult>>, plot: ChartPlot) {
    var free = Float.POSITIVE_INFINITY
    labels.asReversed().forEach { (place, text) ->
        val left = (plot.xOf(place) - text.size.width / 2f).coerceIn(0f, (size.width - text.size.width).coerceAtLeast(0f))
        if (left + text.size.width + LabelSpacing.toPx() > free) return@forEach
        drawText(text, topLeft = Offset(left, plot.bottom + LabelGap.toPx()))
        free = left
    }
}

private const val MostAxisSteps = 4
private const val BarFraction = 0.72f
private const val UnselectedAlpha = 0.4f
private const val FillAlpha = 0.3f
private const val GoalClearance = 0.9f
private val ChartHeight = 160.dp
private val MaximumBarWidth = 40.dp
private val BarCorner = 4.dp
private val MinimumBar = 3.dp
private val LineWidth = 3.dp
private val LineDot = 3.5.dp
private val DotRing = 1.5.dp
private val SelectedDot = 6.dp
private val GoalStroke = 1.5.dp
private val GoalDash = 5.dp
private val AxisGap = 8.dp
private val LabelGap = 6.dp
private val LabelSpacing = 8.dp
