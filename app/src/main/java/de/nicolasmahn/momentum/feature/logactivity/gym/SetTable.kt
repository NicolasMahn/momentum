package de.nicolasmahn.momentum.feature.logactivity.gym

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.core.ui.theme.MomentumReward
import kotlin.math.abs

/** One number of the table: a wheel under its [header]. */
internal class WheelColumn(
    val header: String,
    /** What TalkBack calls the column, and how it reads its value. */
    val spoken: String,
    val spokenValue: String,
    /** The numbers it turns through, from the top down. */
    val values: List<Double>,
    /** The one it stands on; null shows a dash until it is turned. */
    val value: Double?,
    val text: (Double) -> String,
    /** Said small under the number, such as how far it is from last time. */
    val note: String?,
    val testTag: String,
    val onValue: (Double) -> Unit,
    /** Whether a number is one the plan aims for. */
    val aimedFor: (Double) -> Boolean = { false },
    /** A number worth going to, shown in gold even while the column rests, and what TalkBack calls going there. */
    val hint: Double? = null,
    val spokenHint: String? = null,
)

/**
 * An exercise's numbers as one row under their headers: the weight, if it has one ([weight]), and
 * each set's reps. Only the [open] column turns (−1 is the weight), so a stray swipe on another
 * changes nothing and the row stays readable; a tap opens a column. Sets that do not fit are
 * swiped to sideways, past the weight, which stays.
 */
@Composable
internal fun SetTable(weight: WheelColumn?, sets: List<WheelColumn>, open: Int, onOpen: (Int) -> Unit) {
    val colors = LocalViewColors.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val weightWidth = if (weight != null) maxWidth * WeightShare else 0.dp
        val setWidth = (maxWidth - weightWidth) / (if (sets.size > SetsAcross) SetsAcross + PeekingSet else sets.size.toFloat())
        val density = LocalDensity.current
        // Every number of the row in one size, the largest at which the widest fits its column. A set
        // has room for three digits, so two never run into the next set's.
        val numberSize = with(density) {
            val weightRoom = weight?.let { weightWidth / it.value?.let(it.text).orEmpty().length.coerceAtLeast(4) }
            min(NumberSize.toDp(), min(setWidth / 3, weightRoom ?: setWidth) / DigitWidth).toSp()
        }
        val cell = CellHeight * density.fontScale.coerceIn(1f, 1.3f)
        val header = HeaderHeight * density.fontScale.coerceIn(1f, 1.5f)
        val scroll = rememberScrollState()
        LaunchedEffect(open, setWidth) {
            if (open < 0) return@LaunchedEffect
            val left = with(density) { (setWidth * open).toPx() }
            val peek = with(density) { (setWidth * PeekingSet).toPx() }
            val right = left + with(density) { setWidth.toPx() } + peek
            if (left - peek < scroll.value) scroll.animateScrollTo((left - peek).toInt().coerceAtLeast(0))
            else if (right > scroll.value + scroll.viewportSize) scroll.animateScrollTo((right - scroll.viewportSize).toInt())
        }

        Box(Modifier.offset(y = header + cell * RowsAbove).fillMaxWidth().height(cell).clip(RoundedCornerShape(BandCorner)).background(colors.container))
        Row {
            if (weight != null) Wheel(weight, open < 0, { onOpen(WeightColumn) }, numberSize, header, cell, Modifier.width(weightWidth))
            Row(if (sets.size > SetsAcross) Modifier.horizontalScroll(scroll) else Modifier) {
                sets.forEachIndexed { index, set -> Wheel(set, open == index, { onOpen(index) }, numberSize, header, cell, Modifier.width(setWidth)) }
            }
        }
    }
}

@Composable
private fun Wheel(column: WheelColumn, open: Boolean, onOpen: () -> Unit, numberSize: TextUnit, headerHeight: Dp, cell: Dp, modifier: Modifier) {
    val colors = LocalViewColors.current
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val values = column.values
    fun nearestTo(number: Double): Int = values.indices.minBy { abs(values[it] - number) }
    val target = nearestTo(column.value ?: 0.0)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = target)
    val cellPx = with(LocalDensity.current) { cell.toPx() }
    val middle by remember(list, cellPx) { derivedStateOf { list.firstVisibleItemIndex + if (list.firstVisibleItemScrollOffset > cellPx / 2) 1 else 0 } }
    val current by rememberUpdatedState(column)

    // A number set from elsewhere turns the wheel there; one the wheel is being turned to does not.
    LaunchedEffect(values, target) { if (!list.isScrollInProgress && middle != target) list.scrollToItem(target) }
    LaunchedEffect(list) {
        // Only a number the wheel was moved to is a choice: touching it changes nothing.
        var stood = middle
        // The last of a turn can arrive with the wheel already at rest, as every flick does without animations.
        var turning = false
        snapshotFlow { list.isScrollInProgress to middle }.collect { (moving, at) ->
            if ((moving || turning) && at != stood) current.values.getOrNull(at)?.let { if (it != current.value) current.onValue(it) }
            stood = at
            turning = moving
        }
    }

    fun choose(number: Double) {
        onOpen()
        if (number != column.value) column.onValue(number)
    }

    Column(
        modifier = modifier.clearAndSetSemantics {
            testTag = column.testTag
            contentDescription = column.spoken
            stateDescription = column.spokenValue
            selected = open
            onClick { onOpen(); true }
            // Measured upward, so a step more is a number more.
            progressBarRangeInfo = ProgressBarRangeInfo((column.value ?: 0.0).toFloat(), values.last().toFloat()..values.first().toFloat(), steps = (values.size - 2).coerceAtLeast(0))
            setProgress { asked -> choose(values[nearestTo(asked.toDouble())]); true }
            if (column.hint != null && column.spokenHint != null) customActions = listOf(CustomAccessibilityAction(column.spokenHint) { choose(column.hint); true })
        },
    ) {
        Box(Modifier.fillMaxWidth().height(headerHeight).clickable(onClick = onOpen), contentAlignment = Alignment.Center) {
            Text(
                text = column.header,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (open) FontWeight.ExtraBold else FontWeight.Medium,
                color = if (open) MaterialTheme.colorScheme.onSurface else quiet,
                maxLines = 1,
            )
            HorizontalDivider(Modifier.align(Alignment.BottomCenter), thickness = if (open) 2.dp else 1.dp, color = if (open) colors.accent else MaterialTheme.colorScheme.outlineVariant)
        }
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxWidth().height(cell * (2 * RowsAbove + 1)),
            contentPadding = PaddingValues(vertical = cell * RowsAbove),
            flingBehavior = rememberSnapFlingBehavior(list),
            userScrollEnabled = open,
        ) {
            itemsIndexed(values, key = { _, number -> number }) { index, number ->
                val standing by remember(index) { derivedStateOf { middle == index } }
                val hinted = number == column.hint && !standing
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(cell)
                        .clickable(interactionSource = null, indication = null) { if (open || hinted) choose(number) else onOpen() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (standing) {
                        Text(
                            text = if (column.value == null) NoNumber else column.text(number),
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = numberSize, lineHeight = numberSize),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                        if (column.note != null) Text(
                            text = column.note,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = quiet,
                            maxLines = 1,
                            softWrap = false,
                        )
                    } else if (open || hinted) {
                        Text(
                            text = column.text(number),
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = numberSize * RestingSize, lineHeight = numberSize),
                            fontWeight = if (hinted) FontWeight.ExtraBold else FontWeight.Medium,
                            color = when {
                                hinted -> MomentumReward.face
                                column.aimedFor(number) -> colors.label
                                else -> MaterialTheme.colorScheme.outline
                            },
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

/** The weight's place among the columns, before the first set. */
internal const val WeightColumn = -1

/** What stands for no number: a set not done, or a weight not chosen yet. */
internal const val NoNumber = "–"

/** More sets than this scroll sideways, with part of the next one in sight to say so. */
private const val SetsAcross = 5
private const val PeekingSet = 0.4f
private const val WeightShare = 0.26f
private const val RowsAbove = 2

/** How wide a digit is, and how large the numbers beside the row's own are, each against the row's size. */
private const val DigitWidth = 0.62f
private const val RestingSize = 0.62f
private val NumberSize = 34.sp
private val CellHeight = 60.dp
private val HeaderHeight = 40.dp
private val BandCorner = 16.dp
