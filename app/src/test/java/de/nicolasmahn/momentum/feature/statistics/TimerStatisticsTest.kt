package de.nicolasmahn.momentum.feature.statistics

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.core.text.UiText
import de.nicolasmahn.momentum.core.time.calendarWeeksWindow
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.holiday.DayRange
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.time.TimeLog
import de.nicolasmahn.momentum.domain.time.testMadeTime
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A timer is judged as Mo and the rewards judge it: a week's recorded minutes against what the
 * week asks. Today is Wednesday 2026-09-16, so the four weeks are three finished ones from Monday
 * 2026-08-24 and this one.
 */
@RunWith(RobolectricTestRunner::class)
class TimerStatisticsTest {
    private val resources = ApplicationProvider.getApplicationContext<Context>().resources
    private val timer = testMadeTime(goal = 60)

    private fun UiText.text(): String = resolve(resources)

    /** The case that showed it: two sittings a week reach the hour, which by days would read as 33%. */
    @Test
    fun `seventy minutes on two days of every week reads every week at its whole goal`() {
        val mondays = listOf("2026-08-24", "2026-08-31", "2026-09-07", "2026-09-14").map(LocalDate::parse)
        val row = rowOf(mondays.flatMap { listOf(log(it, 70), log(it.plusDays(1), 70)) })

        assertEquals(3, row.counted)
        assertEquals(3, row.kept)
        assertEquals(listOf(1f, 1f, 1f, 1f), row.weeks.map { it.fill.takeIf { _ -> it.started } })
        assertEquals("2 h 20 min a week" to "2 h 20 min so far this week", answerOf(mondays.flatMap { listOf(log(it, 70), log(it.plusDays(1), 70)) }))
    }

    @Test
    fun `a week with a mark and no minutes reached nothing`() {
        val row = rowOf(listOf(
            log("2026-08-24", 60),
            TimeLog(timer.id, "2026-09-01", 0L, minutes = null),
            log("2026-09-08", 30),
            log("2026-09-10", 30),
        ))

        assertEquals(listOf(1f, 0f, 1f, 0f), row.weeks.map { it.fill.takeIf { _ -> it.started } })
        assertEquals(WeekMinutes(0, 60), row.weeks[1].minutes)
        assertEquals(2 to 3, row.kept to row.counted)
    }

    /** The unfinished week fills its bar but waits for Sunday before the share counts it. */
    @Test
    fun `this week fills its bar and stays out of the share until it is over`() {
        val row = rowOf(listOf(log("2026-09-07", 60), log("2026-09-14", 15)))

        assertEquals(listOf(null, null, 1f, 0.25f), row.weeks.map { it.fill.takeIf { _ -> it.started } })
        assertEquals(1, row.counted)
        assertEquals(WeekMinutes(15, 60), row.weeks.last().minutes)
        assertEquals("1 h a week" to "15 min so far this week", answerOf(listOf(log("2026-09-07", 60), log("2026-09-14", 15))))
        assertTrue(row.weeks.last().running)
    }

    /** No week has finished yet: the honest number is how far this one is, and it says so. */
    @Test
    fun `a timer taken up this week shows this week's progress`() {
        val row = rowOf(listOf(log("2026-09-15", 45)))

        assertEquals(0, row.counted)
        assertEquals("45 min this week" to null, answerOf(listOf(log("2026-09-15", 45))))
    }

    @Test
    fun `a sick Sunday leaves its week unjudged and sick days lower what a week asks`() {
        val logs = listOf(log("2026-08-24", 45), log("2026-09-01", 45), log("2026-09-08", 10))
        val sick = HolidaySchedule()
            .withSickDays(DayRange(LocalDate.parse("2026-08-25"), LocalDate.parse("2026-08-26")))
            .withSickDays(DayRange(LocalDate.parse("2026-09-13"), LocalDate.parse("2026-09-13")))

        val healthy = rowOf(logs)
        assertEquals(0, healthy.kept)
        assertEquals(3, healthy.counted)

        val row = rowOf(logs, sick)
        // Two sick days take two sevenths off the hour, rounded up: 43 minutes, which 45 reach.
        assertEquals(WeekMinutes(45, 43), row.weeks[0].minutes)
        assertNull(row.weeks[2].minutes)
        assertFalse(row.weeks[2].started)
        assertEquals(2, row.counted)
        assertEquals(1, row.kept)
    }

    @Test
    fun `a week a sick Sunday leaves unjudged counts once it reached its goal`() {
        val sick = HolidaySchedule().withSickDays(DayRange(LocalDate.parse("2026-09-13"), LocalDate.parse("2026-09-13")))

        val week = rowOf(listOf(log("2026-09-08", 55)), sick).weeks[2]

        // One sick day takes a seventh off the hour, rounded up: 52 minutes.
        assertEquals(WeekConsistency(kept = 1, counted = 1, fill = 1f, minutes = WeekMinutes(55, 52)), week)
    }

    /** The line over the bars is what each week was judged against, so weeks asked differently have none. */
    @Test
    fun `the goal line is what every week asked`() {
        val state = AppState(time = listOf(timer), timeLogs = listOf(log("2026-08-24", 45)))
        val window = calendarWeeksWindow(Today, 4)
        assertEquals(60, state.timerStatistics(timer, window, HolidaySchedule()).goal)
        val sick = HolidaySchedule().withSickDays(DayRange(LocalDate.parse("2026-09-08"), LocalDate.parse("2026-09-09")))
        assertNull(state.timerStatistics(timer, window, sick).goal)
    }

    /** Weeks without any would average to nothing beside a week that holds some. */
    @Test
    fun `after weeks without any only this week is told`() {
        assertEquals("45 min this week" to null, answerOf(listOf(log("2026-06-02", 30), log("2026-09-15", 45))))
    }

    private fun rowOf(logs: List<TimeLog>, daysOff: HolidaySchedule = HolidaySchedule()): FeatureConsistency =
        statisticsSummary(AppState(time = listOf(timer), timeLogs = logs), Today, StatisticsRange.FourWeeks, daysOff = daysOff)
            .consistency.single()

    /** The number the timer's page leads with, and the line under it. */
    private fun answerOf(logs: List<TimeLog>): Pair<String, String?> =
        AppState(time = listOf(timer), timeLogs = logs).timerStatistics(timer, calendarWeeksWindow(Today, 4), HolidaySchedule()).answer(StatisticsRange.FourWeeks)
            .let { it.value.text() to it.line?.text() }

    private fun log(date: LocalDate, minutes: Int) = log(date.toString(), minutes)

    private fun log(dateKey: String, minutes: Int) = TimeLog(timer.id, dateKey, 0L, minutes = minutes)

    private companion object {
        const val Today = "2026-09-16"
    }
}
