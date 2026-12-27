package de.nicolasmahn.momentum.feature.measurement

import de.nicolasmahn.momentum.domain.measurement.MeasurementRecord
import de.nicolasmahn.momentum.domain.measurement.MeasurementValuePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasurementTrendWindowTest {
    @Test
    fun aShorterSpanFollowsAChangeSoonerAndLeavesTheRecordsAsTheyAre() {
        val steady = (1..14).map { day -> record(day, 80.0) }
        val dropped = (15..21).map { day -> record(day, 78.0) }
        val logs = steady + dropped

        val week = measurementHistoryWindow(logs, "2026-09-21", trendDays = 7)
        val threeWeeks = measurementHistoryWindow(logs, "2026-09-21", trendDays = 21)

        assertEquals(week.recordedDays.map { it.log }, threeWeeks.recordedDays.map { it.log })
        val weekLatest = week.trendPoints.last().value
        val threeWeeksLatest = threeWeeks.trendPoints.last().value
        assertTrue(weekLatest < threeWeeksLatest)
        assertTrue(threeWeeksLatest in 78.0..80.0)
    }

    @Test
    fun aRefusedValueKeepsItsDotButMovesNoTrend() {
        val logs = listOf(
            record(1, 80.0),
            record(2, 81.0),
            // The day's latest record decides it, so the earlier 82 is not fallen back to.
            record(3, 82.0, timestamp = 1),
            record(3, 0.0, timestamp = 2),
            record(4, 82.0),
        )
        val window = measurementHistoryWindow(logs, "2026-09-04", valuePolicy = MeasurementValuePolicy.Positive)
        val withoutTheDay = measurementHistoryWindow(logs.filterNot { it.dateKey == "2026-09-03" }, "2026-09-04")

        assertEquals(0.0, window.days.first { it.dateKey == "2026-09-03" }.log!!.value, 0.0)
        assertTrue(window.trendPoints.none { it.dateKey == "2026-09-03" })
        assertEquals(withoutTheDay.trendPoints.last().value, window.trendPoints.last().value, 0.0)
    }

    @Test
    fun theTrendAtTheWindowEdgeIsSeededByEarlierRecords() {
        val logs = listOf(record(1, 100.0), record(2, 100.0), record(3, 100.0), record(30, 80.0))
        // Four weeks up to 2026-10-05 begin on 2026-09-08, after the first three records.
        val window = measurementHistoryWindow(logs, "2026-10-05")

        assertNull(window.days.first().log)
        assertNotNull(window.days.first().trendValue)
        assertEquals(100.0, window.trendPoints.first().value, 0.0)
    }

    /** Over one day nothing is smoothed: the line runs through the values themselves. */
    @Test
    fun aTrendOverOneDayIsTheValues() {
        val logs = listOf(record(1, 80.0), record(2, 82.0), record(3, 79.0))
        assertEquals(listOf(80.0, 82.0, 79.0), measurementHistoryWindow(logs, "2026-09-03", trendDays = 1).trendPoints.map { it.value })
    }

    /** Half a kilo a week less goes on as half a kilo a week less, told in the steps it is logged in. */
    @Test
    fun theLineGoesOnAsTheLastFourWeeksWent() {
        // The first of August is long ago, and says nothing of how it goes now.
        val logs = (1..28).map { day -> record(day, 80.0 - day * 0.5 / 7) } + MeasurementRecord("2026-08-01", 0, 120.0)
        val ahead = requireNotNull(ahead(logs))
        assertEquals("2026-10-26", ahead.dateKey)
        assertEquals(28, ahead.days)
        assertEquals(76.0, ahead.shown, 0.0001)
        // It begins where the values it follows do.
        assertEquals(27, ahead.since)
        assertEquals(80.0 - 0.5 / 7, ahead.valueThen, 0.0001)
    }

    /** The number is told in steps of half a kilo, and the line stays the one the values make. */
    @Test
    fun aCoarseStepDoesNotBendTheLine() {
        val ahead = requireNotNull(ahead(listOf(80.0, 80.0, 80.5, 80.0, 80.0).mapIndexed { index, value -> record(16 + index * 3, value) }, step = 0.5))
        assertEquals(80.1, ahead.valueThen, 0.0001)
        assertEquals(80.1, ahead.value, 0.0001)
        assertEquals(80.0, ahead.shown, 0.0)
    }

    @Test
    fun theLargestValuesHaveALineToo() {
        val ahead = requireNotNull(ahead(listOf(16, 19, 22, 25, 28).map { record(it, Double.MAX_VALUE) }))
        assertEquals(Double.MAX_VALUE, ahead.value, 0.0)
        assertEquals(Double.MAX_VALUE, ahead.shown, 0.0)
        assertEquals(0.0, requireNotNull(ahead(listOf(16, 19, 22, 25, 28).map { record(it, 0.0) }, policy = MeasurementValuePolicy.Finite)).value, 0.0)
    }

    @Test
    fun aFewValuesSayNothingOfWhereTheyGo() {
        assertNull(ahead(emptyList()))
        // Four are too few, five within a week are too close together, and older ones are not how it goes now.
        assertNull(ahead(listOf(1, 10, 20, 28).map { record(it, 80.0 + it) }))
        assertNull(ahead((22..28).map { record(it, 80.0 + it) }))
        assertNull(ahead((1..20).map { record(it, 80.0 + it) }, "2026-11-28"))
        assertNotNull(ahead(listOf(1, 8, 15, 22, 28).map { record(it, 80.0 + it) }))
        // A weight cannot fall below nothing.
        assertNull(ahead(listOf(1, 8, 15, 22, 28).map { record(it, 60.0 - 2 * it) }))
    }

    private fun ahead(logs: List<MeasurementRecord>, todayKey: String = "2026-09-28", step: Double = 0.1, policy: MeasurementValuePolicy = MeasurementValuePolicy.Positive) =
        measurementProjection(logs, todayKey, daysAhead = 28, policy, step)

    private fun record(day: Int, value: Double, timestamp: Long = day.toLong()) =
        MeasurementRecord("2026-09-${day.toString().padStart(2, '0')}", timestamp, value)
}
