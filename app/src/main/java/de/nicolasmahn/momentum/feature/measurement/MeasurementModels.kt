package de.nicolasmahn.momentum.feature.measurement

import androidx.annotation.StringRes
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.time.isValidDateKey
import de.nicolasmahn.momentum.core.time.parseDateKey
import de.nicolasmahn.momentum.core.time.requireValidDateKey
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.measurement.replaceMeasurementForDate
import de.nicolasmahn.momentum.domain.measurement.MeasurementRecord
import de.nicolasmahn.momentum.domain.measurement.MeasurementValuePolicy
import de.nicolasmahn.momentum.domain.measurement.IndexedMeasurement
import de.nicolasmahn.momentum.domain.measurement.DefaultMeasurementTrendDays
import de.nicolasmahn.momentum.domain.measurement.measurementTrendSeries
import de.nicolasmahn.momentum.domain.measurement.measurementTrendSmoothing
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.round
import java.time.temporal.ChronoUnit

internal const val MeasurementHistoryDayCount = 28

/** Under this many readings an average is just the readings again, so the chart shows only them. */
internal const val MinimumTrendMeasurements = 3

/** How far the chart can be asked to look back; months of data stay readable, decades do not. */
private const val MaximumHistoryDayCount = 1830

private const val ThreeMonthDayCount = 91
private const val MillisPerDay = 24L * 60L * 60L * 1000L

/** How far back the chart looks. "All" stretches to the first reading, never past the limit. */
internal enum class MeasurementHistoryRange(@param:StringRes val label: Int) {
    FourWeeks(R.string.measurement_range_four_weeks),
    ThreeMonths(R.string.measurement_range_three_months),
    All(R.string.measurement_range_all),
}

internal data class MeasurementHistoryDay(
    val dateKey: String,
    val dayIndex: Int,
    val log: MeasurementRecord?,
    /** The smoothed value in force on this day, or null while a trend would say nothing. */
    val trendValue: Double? = null,
)

internal data class MeasurementTrendPoint(
    val dateKey: String,
    val dayIndex: Int,
    val value: Double,
)

internal data class MeasurementHistoryWindow(
    val days: List<MeasurementHistoryDay>,
    /** The line the chart draws: the trend once [smoothed], otherwise the measurements themselves. */
    val trendPoints: List<MeasurementTrendPoint>,
    val smoothed: Boolean = false,
) {
    val recordedDays: List<MeasurementHistoryDay> = days.filter { it.log != null }
}

/**
 * [state] with what [measurementId] holds for [dateKey] replaced by the one record saved now. Only
 * that measurement's day is touched: every other record stays as it was, another measurement's of
 * the same day too.
 */
internal fun replaceMeasurementDay(
    state: AppState,
    measurementId: String,
    dateKey: String,
    timestampMillis: Long,
    value: Double,
): AppState {
    requireValidDateKey(dateKey, subject = "Measurement date")

    return state.copy(
        measurementLogs = replaceMeasurementForDate(state.measurementLogs, measurementId, dateKey, timestampMillis, value),
    )
}

/**
 * The chart's days up to today with the trend that follows [trendDays]. Every record shows as a
 * dot; only a value [valuePolicy] accepts moves the trend, which is an estimate.
 */
internal fun measurementHistoryWindow(
    logs: List<MeasurementRecord>,
    todayKey: String,
    range: MeasurementHistoryRange = MeasurementHistoryRange.FourWeeks,
    trendDays: Int = DefaultMeasurementTrendDays,
    valuePolicy: MeasurementValuePolicy = MeasurementValuePolicy.Finite,
): MeasurementHistoryWindow {
    val today = requireValidDateKey(todayKey, subject = "Today")
    return measurementHistoryWindow(logs, todayKey, historyDayCount(logs, today, range), trendDays, valuePolicy)
}

/** The same window for a reader that brings its own span, such as Statistics' range switch. */
internal fun measurementHistoryWindow(
    logs: List<MeasurementRecord>,
    todayKey: String,
    dayCount: Int,
    trendDays: Int = DefaultMeasurementTrendDays,
    valuePolicy: MeasurementValuePolicy = MeasurementValuePolicy.Finite,
): MeasurementHistoryWindow {
    require(dayCount > 0) { "Measurement history must cover at least one day." }
    val today = requireValidDateKey(todayKey, subject = "Today")
    // A rolling window, not a week grid: the chart's axis is time itself, so it ends on today.
    val windowStart = today.minusDays(dayCount - 1L)
    val dateKeys = List(dayCount) { index -> windowStart.plusDays(index.toLong()).toString() }
    // One reading per day: a second weighing on the same date replaces the earlier one.
    val latestLogByDate = logs
        .asSequence()
        .filter { isValidDateKey(it.dateKey) }
        .groupBy { it.dateKey }
        .mapValues { (_, sameDayLogs) -> sameDayLogs.maxBy { it.timestampMillis } }

    // The trend runs over the whole history, including readings older than the window: started at
    // the window's left edge it would be seeded with one reading and wrong exactly where it shows.
    // A day's latest record decides it first; a value the policy refuses then moves no trend.
    val measurements = latestLogByDate.values
        .filter { valuePolicy.accepts(it.value) }
        .map {
            IndexedMeasurement(
                dayIndex = daysBetween(windowStart, parseDateKey(it.dateKey)!!),
                value = it.value,
            )
        }
        .filter { it.dayIndex <= dateKeys.lastIndex }
        .sortedBy { it.dayIndex }
    val trendSeries = measurementTrendSeries(measurements, measurementTrendSmoothing(trendDays))
    // A trend over one day is the values themselves.
    val smoothed = measurements.size >= MinimumTrendMeasurements && trendDays > 1

    var cursor = 0
    var carriedTrend: Double? = null
    val days = dateKeys.mapIndexed { index, dateKey ->
        while (cursor < trendSeries.size && trendSeries[cursor].dayIndex <= index) {
            carriedTrend = trendSeries[cursor].trendValue
            cursor++
        }
        MeasurementHistoryDay(
            dateKey = dateKey,
            dayIndex = index,
            log = latestLogByDate[dateKey],
            trendValue = if (smoothed) carriedTrend else null,
        )
    }

    // The line turns at measured days; between them it is an estimate the chart draws differently.
    val vertices = days.filter { day -> day.log?.value?.let(valuePolicy::accepts) == true }
    val edgeValue = if (smoothed) {
        days.first().trendValue
    } else {
        measurements.lastOrNull { it.dayIndex < 0 }?.value
    }
    val trendPoints = buildList {
        if (edgeValue != null && vertices.firstOrNull()?.dayIndex != 0) {
            add(MeasurementTrendPoint(dateKeys.first(), 0, edgeValue))
        }
        vertices.forEach { day ->
            add(
                MeasurementTrendPoint(
                    dateKey = day.dateKey,
                    dayIndex = day.dayIndex,
                    value = if (smoothed) day.trendValue!! else day.log!!.value,
                ),
            )
        }
        lastOrNull()?.takeIf { it.dayIndex < days.lastIndex }?.let { latestPoint ->
            add(MeasurementTrendPoint(dateKeys.last(), days.lastIndex, latestPoint.value))
        }
    }

    return MeasurementHistoryWindow(days = days, trendPoints = trendPoints, smoothed = smoothed)
}

/**
 * Where a measurement would be [days] from now if it went on as in the last four weeks: the
 * straight line through their values, from [since] days ago, where it stood at [valueThen], to
 * [value]. A guess, and always shown as one: its number is [shown], in the step the values are
 * logged in, for a guess is no finer than what it is made from.
 */
internal data class MeasurementProjection(val dateKey: String, val days: Int, val value: Double, val shown: Double, val since: Int, val valueThen: Double)

/**
 * The straight line that fits the values of the last four weeks best, followed [daysAhead] on. It
 * is a line of its own, so it is the same whichever trend the chart shows.
 * Null where those are too few or too close together to say where they go, and where they would
 * lead to a value the measurement cannot have.
 */
internal fun measurementProjection(
    logs: List<MeasurementRecord>,
    todayKey: String,
    daysAhead: Int,
    valuePolicy: MeasurementValuePolicy,
    step: Double,
): MeasurementProjection? {
    val today = LocalDate.parse(todayKey)
    val recent = logs
        .filter { valuePolicy.accepts(it.value) }
        .mapNotNull { log -> parseDateKey(log.dateKey)?.let { daysBetween(it, today) to log } }
        .filter { (ago, _) -> ago in 0 until ProjectionDays }
        .groupBy({ (ago, _) -> ago }) { (_, log) -> log }
        .map { (ago, sameDay) -> ago to sameDay.maxBy { it.timestampMillis }.value }
    if (recent.size < ProjectionRecords) return null
    val since = recent.maxOf { (ago, _) -> ago }
    if (since - recent.minOf { (ago, _) -> ago } < ProjectionSpan) return null
    val meanAgo = recent.map { (ago, _) -> ago }.average()
    // As shares of the largest, so the sums of values near the end of what a number holds stay numbers.
    val scale = recent.maxOf { (_, value) -> abs(value) }.takeIf { it > 0.0 } ?: 1.0
    val meanValue = recent.map { (_, value) -> value / scale }.average()
    val slope = recent.sumOf { (ago, value) -> (meanAgo - ago) * (value / scale - meanValue) } / recent.sumOf { (ago, _) -> (meanAgo - ago) * (meanAgo - ago) }
    fun at(day: Int): Double = (meanValue + slope * (day + meanAgo)) * scale
    val value = at(daysAhead)
    val shown = (round(value / step) * step).takeIf { it.isFinite() } ?: value
    if (!valuePolicy.accepts(value) || !valuePolicy.accepts(shown) || !at(-since).isFinite()) return null
    return MeasurementProjection(today.plusDays(daysAhead.toLong()).toString(), daysAhead, value, shown, since, at(-since))
}

/** The days whose records say how a measurement is moving now, and how many of them over how long that takes. */
private const val ProjectionDays = 28
private const val ProjectionRecords = 5
private const val ProjectionSpan = 10

private fun historyDayCount(logs: List<MeasurementRecord>, today: LocalDate, range: MeasurementHistoryRange): Int =
    when (range) {
        MeasurementHistoryRange.FourWeeks -> MeasurementHistoryDayCount
        MeasurementHistoryRange.ThreeMonths -> ThreeMonthDayCount
        MeasurementHistoryRange.All -> {
            val earliest = logs.mapNotNull { parseDateKey(it.dateKey) }.minOrNull()
            val span = earliest?.let { daysBetween(it, today) + 1 } ?: MeasurementHistoryDayCount
            span.coerceIn(MeasurementHistoryDayCount, MaximumHistoryDayCount)
        }
    }

private fun daysBetween(from: LocalDate, to: LocalDate): Int =
    ChronoUnit.DAYS.between(from, to).toInt()
