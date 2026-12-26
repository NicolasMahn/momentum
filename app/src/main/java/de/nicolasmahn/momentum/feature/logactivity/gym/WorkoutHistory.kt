package de.nicolasmahn.momentum.feature.logactivity.gym

import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.activityRules
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.routine.RoutineDay
import de.nicolasmahn.momentum.domain.activity.routine.WorkoutSession

/** One exercise of one workout: what was done of it, or nothing where the workout went without it. */
internal data class WorkoutExercise(
    val id: String,
    val label: String,
    val sets: List<LoggedSet>,
    /** How many sets the routine asks for now; for an exercise it does not know, those that were done. */
    val setsAsked: Int,
) {
    val skipped: Boolean get() = sets.isEmpty()

    /** How much of it was done; more than was asked is all of it. */
    val share: Float get() = if (setsAsked == 0) 0f else (sets.size.toFloat() / setsAsked).coerceAtMost(1f)
}

/**
 * An activity's workouts, exercise by exercise, those a workout left out included. A workout keeps
 * a line for each exercise its day asked for, done or not. One from before workouts kept them is
 * read by what the day asks now, from the first time the exercise was done.
 */
internal class WorkoutHistory(state: AppState, activityId: String) {
    private val routine = state.activityRules.activity(activityId)?.routine

    /** Every workout with a set, oldest first. */
    val sessions: List<WorkoutSession> = state.sessions.filter { it.activityId == activityId && it.totalLoggedSets > 0 }.sortedWith(WorkoutSession.ByDate)

    private val firstDone: Map<String, String> = buildMap {
        sessions.forEach { session -> session.exerciseLogs.filter { it.sets.isNotEmpty() }.forEach { putIfAbsent(it.exerciseId, session.dateKey) } }
    }

    /** Every exercise the workout asked for or did, in the routine's order. */
    fun exercisesOf(session: WorkoutSession): List<WorkoutExercise> {
        val logs = session.exerciseLogs.associateBy { it.exerciseId }
        val asked = dayOf(session)?.retainedExercises.orEmpty().map { it.id }.filter { id -> firstDone[id]?.let { it <= session.dateKey } == true }
        val order = routine?.days.orEmpty().flatMap { it.exercises }.withIndex().associate { (index, exercise) -> exercise.id to index }
        return (logs.keys + asked).sortedBy { order[it] ?: Int.MAX_VALUE }.map { id ->
            val log = logs[id]
            val exercise = routine?.exercise(id)
            WorkoutExercise(
                id = id,
                label = exercise?.label ?: requireNotNull(log).exerciseName,
                sets = log?.sets.orEmpty(),
                setsAsked = exercise?.sets ?: log?.sets.orEmpty().size,
            )
        }
    }

    fun dayOf(session: WorkoutSession): RoutineDay? = routine?.day(session.day)

    /** The workouts of the same routine day up to [session], itself last: the ones it can fairly be compared with. */
    fun upTo(session: WorkoutSession): List<WorkoutSession> = sessions.filter { it.day == session.day && WorkoutSession.ByDate.compare(it, session) <= 0 }
}
