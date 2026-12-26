package de.nicolasmahn.momentum.feature.statistics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.format.DateStyle
import de.nicolasmahn.momentum.core.format.dateText
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.ui.AxisDate
import de.nicolasmahn.momentum.core.ui.AxisNumber
import de.nicolasmahn.momentum.core.ui.BarChart
import de.nicolasmahn.momentum.core.ui.LineChart
import de.nicolasmahn.momentum.core.ui.ValuePoint
import de.nicolasmahn.momentum.core.ui.axisNumbers
import de.nicolasmahn.momentum.core.ui.barPlace
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Which bar or point of a chart is touched; another range starts without one. */
@Composable
internal fun rememberPicked(period: Period): MutableState<Int?> = remember(period.range, period.todayKey) { mutableStateOf(null) }

/** An amount for each week of the range, as bars. [goal] is what a week was asked, where every week was asked the same. */
@Composable
internal fun WeekChart(
    weeks: List<Double>,
    period: Period,
    steps: Sequence<Double>,
    number: @Composable (Double) -> String,
    description: String,
    picked: MutableState<Int?>,
    testTag: String,
    goal: Double? = null,
    /** The axis's highest number, which also says the unit. */
    highest: @Composable (Double) -> String = number,
) {
    val values = axisNumbers(0.0, maxOf(weeks.max(), goal ?: 0.0), steps)
    BarChart(
        values = weeks,
        axis = values.map { AxisNumber(it, if (it == values.last()) highest(it) else number(it)) },
        dates = period.weekDates(),
        description = description,
        selected = picked.value,
        onSelect = { picked.value = it },
        modifier = Modifier.testTag(testTag),
        goal = goal?.let { AxisNumber(it, stringResource(R.string.statistics_axis_goal, number(it))) },
    )
}

/** One value for each of [dateKeys], oldest first, as a line over the range. The newest is the large point until another is touched. */
@Composable
internal fun DayLineChart(
    dateKeys: List<String>,
    values: List<Double>,
    period: Period,
    steps: Sequence<Double>,
    number: @Composable (Double) -> String,
    description: String,
    picked: MutableState<Int?>,
    testTag: String,
    height: Dp,
    highest: @Composable (Double) -> String = number,
) {
    val axis = axisNumbers(values.min(), values.max(), steps)
    LineChart(
        points = dateKeys.zip(values) { key, value -> ValuePoint(period.placeOf(LocalDate.parse(key)), value) },
        axis = axis.map { AxisNumber(it, if (it == axis.last()) highest(it) else number(it)) },
        dates = period.dayDates(),
        description = description,
        selected = picked.value ?: values.lastIndex,
        onSelect = { picked.value = it },
        modifier = Modifier.testTag(testTag),
        height = height,
    )
}

/** Where a day stands between the range's first day and today. */
internal fun Period.placeOf(day: LocalDate): Float = (ChronoUnit.DAYS.between(start, day).toFloat() / ChronoUnit.DAYS.between(start, today).coerceAtLeast(1)).coerceIn(0f, 1f)

/** The dates under a bar for each week: a few weeks say their Mondays, more say where a month begins. */
@Composable
private fun Period.weekDates(): List<AxisDate> {
    val mondays = List(range.weekCount) { start.plusWeeks(it.toLong()) }
    val thisWeek = stringResource(R.string.statistics_axis_this_week)
    return mondays.mapIndexedNotNull { index, monday ->
        val place = barPlace(index, mondays.size)
        when {
            range == StatisticsRange.FourWeeks -> AxisDate(place, if (index == mondays.lastIndex) thisWeek else dayText(monday, DateStyle.DayMonth))
            index == 0 || mondays[index - 1].month != monday.month -> AxisDate(place, dayText(monday, DateStyle.Month))
            else -> null
        }
    }
}

/** The dates under a line: Mondays for a few weeks, the first of each month for more. */
@Composable
private fun Period.dayDates(): List<AxisDate> = when (range) {
    StatisticsRange.FourWeeks -> List(range.weekCount) { start.plusWeeks(it.toLong()) }.map { AxisDate(placeOf(it), dayText(it, DateStyle.DayMonth)) }
    else -> generateSequence(start.withDayOfMonth(1).plusMonths(1)) { it.plusMonths(1) }.takeWhile { it <= today }.toList().map { AxisDate(placeOf(it), dayText(it, DateStyle.Month)) }
}

@Composable
private fun dayText(day: LocalDate, style: DateStyle): String = dateText(day.toString(), style).resolve()
