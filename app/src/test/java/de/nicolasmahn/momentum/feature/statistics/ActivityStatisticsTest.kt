package de.nicolasmahn.momentum.feature.statistics

import de.nicolasmahn.momentum.core.time.calendarWeeksWindow
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ActivityEntry
import de.nicolasmahn.momentum.domain.activity.GymActivityId
import de.nicolasmahn.momentum.domain.activity.JoggingActivityId
import de.nicolasmahn.momentum.domain.activity.routine.ExerciseLog
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.routine.WorkoutSession
import de.nicolasmahn.momentum.domain.activity.route.straightRoute
import de.nicolasmahn.momentum.domain.activity.withActivity
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What Statistics says of one activity: how often, how far, and whether an exercise's weight has been going up. */
class ActivityStatisticsTest {
    /** A Saturday; the four weeks begin on Monday, 30 November. */
    private val today = "2026-12-26"
    private val window = calendarWeeksWindow(today, StatisticsRange.FourWeeks.weekCount)

    @Test
    fun anAverageWeekIsOfTheWeeksThatAreOver() {
        // Nothing before the second week, three times in it, once in the third, twice in the one still running.
        val runs = listOf("2026-12-07", "2026-12-07", "2026-12-09", "2026-12-19", "2026-12-21", "2026-12-23").mapIndexed { index, day -> run("run-$index", day, index.toLong()) }
        val frequency = AppState(activityEntries = runs).withActivity().oneActivityStatistics(JoggingActivityId, window).frequency

        assertEquals(listOf(0, 3, 1, 2), frequency.weeks.map { it.amount })
        assertEquals(2.0, frequency.aWeek!!, 0.0)
        assertEquals(2, frequency.thisWeek)
    }

    @Test
    fun aWeeksDistanceIsTheSumOfWhatItsRecordingsShow() {
        val state = AppState(activityEntries = listOf(
            run("long", "2026-12-15", 1, kilometers = 8.0, secondsPerKilometer = 330),
            run("quick", "2026-12-17", 2, kilometers = 5.25, secondsPerKilometer = 290),
            run("short", "2026-12-22", 3, kilometers = 2.0, secondsPerKilometer = 280),
            // Logged without a recording: a time it was done, and no distance.
            run("plain", "2026-12-23", 4),
        )).withActivity()
        val statistics = state.oneActivityStatistics(JoggingActivityId, window)
        val routes = requireNotNull(statistics.routes)

        assertEquals(listOf("0.00", "0.00", "13.25", "2.00").map(::BigDecimal), routes.weeks.map { it.amount.setScale(2) })
        assertEquals("long", routes.longest?.entry?.id)
        // The fastest kilometre is of any recording, the fastest five only of one that went that far.
        assertEquals("short", routes.fastestOne?.recorded?.entry?.id)
        assertEquals("quick", routes.fastestFew?.recorded?.entry?.id)
        assertEquals(4, statistics.frequency.total)
    }

    @Test
    fun anActivityWithoutRecordingsHasNoDistances() {
        assertNull(AppState(activityEntries = listOf(run("plain", "2026-12-23", 1))).withActivity().oneActivityStatistics(JoggingActivityId, window).routes)
    }

    @Test
    fun anExerciseIsToldByTheHeaviestSetOfEachWorkout() {
        val bench = progress(
            workout("2026-12-01", "bench_press" to listOf(LoggedSet(40.0, 10.0), LoggedSet(45.0, 6.0))),
            workout("2026-12-22", "bench_press" to listOf(LoggedSet(50.0, 5.0), LoggedSet(47.5, 8.0))),
        ).single()

        assertTrue(bench.byWeight)
        assertEquals(listOf(45.0, 50.0), bench.workouts.map(bench::valueOf))
        assertEquals(5.0, bench.change!!, 0.0)
    }

    @Test
    fun lessHelpIsMoreWeightAndNoWeightAtAllIsToldByReps() {
        val done = progress(
            workout("2026-12-01", "pull_ups" to listOf(LoggedSet(-20.0, 8.0)), "leg_raises" to listOf(LoggedSet(null, 8.0), LoggedSet(null, 10.0))),
            workout("2026-12-22", "pull_ups" to listOf(LoggedSet(-12.5, 8.0)), "leg_raises" to listOf(LoggedSet(0.0, 12.0))),
        ).associateBy { it.exerciseId }

        assertEquals(7.5, done.getValue("pull_ups").change!!, 0.0)
        assertEquals(false, done.getValue("leg_raises").byWeight)
        assertEquals(listOf(10.0, 12.0), done.getValue("leg_raises").let { raises -> raises.workouts.map(raises::valueOf) })
    }

    /** One workout in the range is still an answer: it is compared with the last one before the range. */
    @Test
    fun oneWorkoutInTheRangeIsComparedWithTheLastBeforeIt() {
        val once = progress(
            workout("2026-10-01", "bench_press" to listOf(LoggedSet(40.0, 8.0))),
            workout("2026-11-02", "bench_press" to listOf(LoggedSet(42.5, 8.0))),
            workout("2026-12-22", "bench_press" to listOf(LoggedSet(50.0, 8.0))),
        ).single()
        assertEquals("2026-11-02", once.baseline?.dateKey)
        assertEquals(7.5, once.change!!, 0.0)

        val first = progress(workout("2026-12-22", "bench_press" to listOf(LoggedSet(50.0, 8.0)))).single()
        assertNull(first.baseline)
        assertNull(first.change)
        // An exercise not done in the range is not in it.
        assertTrue(progress(workout("2026-10-01", "bench_press" to listOf(LoggedSet(40.0, 8.0)))).isEmpty())
    }

    private fun progress(vararg sessions: WorkoutSession) = AppState(sessions = sessions.toList()).withActivity().exerciseProgress(GymActivityId, window)

    private fun workout(dateKey: String, vararg exercises: Pair<String, List<LoggedSet>>) =
        WorkoutSession("$dateKey-a", GymActivityId, "a", dateKey, 1, exercises.map { (id, sets) -> ExerciseLog(id, id, sets) })

    private fun run(id: String, dateKey: String, time: Long, kilometers: Double? = null, secondsPerKilometer: Long = 300) =
        ActivityEntry(id, JoggingActivityId, "Jogging", dateKey, time, route = kilometers?.let { straightRoute(it, secondsPerKilometer) })
}
