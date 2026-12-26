package de.nicolasmahn.momentum.feature.logactivity.gym

import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.routine.ExerciseLog
import de.nicolasmahn.momentum.domain.activity.GymActivityId
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.routine.WorkoutSession
import de.nicolasmahn.momentum.domain.activity.testActivityConfiguration
import org.junit.Assert.assertEquals
import org.junit.Test

/** What a workout did and went without, read from what it kept. */
class WorkoutHistoryTest {
    private val day = requireNotNull(testActivityConfiguration().activity(GymActivityId)?.routine).days.first { it.retainedExercises.size > 2 }
    private val exercises = day.retainedExercises.map { it.id }
    private val set = LoggedSet(40.0, 8.0)

    @Test
    fun anExerciseKeptWithoutASetWasSkipped() {
        val workout = workout("2026-12-22", exercises[1] to listOf(set), exercises[0] to emptyList())
        val done = history(workout).exercisesOf(workout)

        // In the order the routine has them, whatever order they were logged in.
        assertEquals(exercises.take(2), done.map { it.id })
        assertEquals(listOf(true, false), done.map { it.skipped })
        assertEquals(0f, done.first().share, 0f)
    }

    /** A workout from before exercises were kept unlogged is asked for what its day asks now, once that had been done at all. */
    @Test
    fun anOlderWorkoutIsReadByWhatItsDayAsks() {
        val first = workout("2026-12-01", exercises[0] to listOf(set))
        val second = workout("2026-12-08", exercises[1] to listOf(set))
        val history = history(first, second)

        assertEquals(listOf(exercises[0]), history.exercisesOf(first).map { it.id })
        assertEquals(mapOf(exercises[0] to true, exercises[1] to false), history.exercisesOf(second).associate { it.id to it.skipped })
    }

    @Test
    fun moreSetsThanAskedAreAllOfIt() {
        val asked = day.retainedExercises.first().sets
        val workout = workout("2026-12-22", exercises[0] to List(asked + 2) { set })
        assertEquals(1f, history(workout).exercisesOf(workout).single().share, 0f)
    }

    /** One of another day, one after it and one with nothing in it are none of the workouts it is compared with. */
    @Test
    fun aWorkoutIsComparedWithThoseOfItsDayUpToIt() {
        val sets = exercises[0] to listOf(set)
        val chosen = workout("2026-12-15", sets)
        val history = history(
            workout("2026-12-22", sets),
            chosen,
            workout("2026-12-08", sets),
            workout("2026-12-09", exercises[0] to emptyList()),
            WorkoutSession("other", GymActivityId, "another day", "2026-12-10", 1, listOf(ExerciseLog("x", "x", listOf(set)))),
        )
        assertEquals(listOf("2026-12-08", "2026-12-15"), history.upTo(chosen).map { it.dateKey })
    }

    private fun history(vararg sessions: WorkoutSession) = WorkoutHistory(AppState(activity = testActivityConfiguration(), sessions = sessions.toList()), GymActivityId)

    private fun workout(dateKey: String, vararg logs: Pair<String, List<LoggedSet>>) =
        WorkoutSession(dateKey, GymActivityId, day.id, dateKey, 1, logs.map { (id, sets) -> ExerciseLog(id, id, sets) })
}
