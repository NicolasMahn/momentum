package de.nicolasmahn.momentum.feature.statistics

import de.nicolasmahn.momentum.core.time.CalendarWeeksWindow
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.DistanceUnit
import de.nicolasmahn.momentum.domain.activity.activityRules
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.routine.RoutineDay
import de.nicolasmahn.momentum.feature.logactivity.route.RecordedRoute
import de.nicolasmahn.momentum.feature.logactivity.route.recordedRoutesOf
import de.nicolasmahn.momentum.feature.logactivity.gym.WorkoutHistory
import de.nicolasmahn.momentum.feature.logactivity.route.shownDistance
import java.math.BigDecimal
import java.time.LocalDate

/** What the records of one activity say. Which parts there are depends on what it records: routes, sets, or only that it was done. */
internal data class OneActivityStatistics(
    val frequency: WeeklyFrequency,
    val days: List<ActivityCalendarDay>,
    /** Null for an activity that never recorded a route. */
    val routes: RouteStatistics?,
    /** The exercises of the range's workouts, in the routine's order. */
    val exercises: List<ExerciseProgress>,
    /** What a week plans of it, where every week of the range planned the same; null while they differ or plan none. */
    val goal: Int?,
)

internal fun AppState.oneActivityStatistics(activityId: String, window: CalendarWeeksWindow): OneActivityStatistics {
    val own = activityRecords().filter { it.kind.activityId == activityId }
    val byDate = own.groupBy({ it.dateKey }) { it.kind }
    val frequency = weeklyFrequency(own.map { it.dateKey }, window)
    return OneActivityStatistics(
        frequency = frequency,
        days = window.dateKeys.map { key ->
            val happened = key in window.visibleDateKeys
            ActivityCalendarDay(key, if (happened) byDate[key].orEmpty().distinct() else emptyList(), upcoming = !happened)
        },
        routes = recordedRoutesOf(activityId).takeIf { it.isNotEmpty() }?.let { routeStatistics(it, activityRules.distanceUnit, window) },
        exercises = exerciseProgress(activityId, window),
        goal = frequency.weeks.map { activityRules.timesPlanned(activityId, LocalDate.parse(it.mondayKey)) }.distinct().singleOrNull()?.takeIf { it > 0 },
    )
}

/**
 * How much of what each week asked was done, for the bars of a card: null for a week before the
 * first record and for one that asked nothing. A year's weeks are too fine for a card, so there
 * several stand together in one bar. Null altogether where the week today is in asks nothing.
 */
internal fun WeeklyFrequency.goalShares(asked: (LocalDate) -> Int): List<Float?>? {
    if (asked(LocalDate.parse(weeks.last().mondayKey)) == 0) return null
    return weeks.chunked((weeks.size + MostGoalBars - 1) / MostGoalBars).map { group ->
        val counted = group.filter { it.started }
        val goal = counted.sumOf { asked(LocalDate.parse(it.mondayKey)) }
        if (goal == 0) null else counted.sumOf { it.amount }.toFloat() / goal
    }
}

private const val MostGoalBars = 13

/** An activity's recorded routes: how far each week, and how fast each one was. */
internal data class RouteStatistics(
    /** Every recording there is, newest first. */
    val all: List<RecordedRoute>,
    /** Those of the range that went far enough to measure, oldest first. */
    val inRange: List<RecordedRoute>,
    /** The distance of each week, in the unit it is shown in: the sum of what each recording shows. */
    val weeks: List<WeekAmount<BigDecimal>>,
) {
    val thisWeek: BigDecimal get() = weeks.last().amount
    val lastWeek: WeekAmount<BigDecimal> get() = weeks[weeks.lastIndex - 1]
}

private fun routeStatistics(routes: List<RecordedRoute>, unit: DistanceUnit, window: CalendarWeeksWindow) = RouteStatistics(
    all = routes,
    inRange = routes.filter { it.entry.dateKey in window.visibleDateKeys && it.secondsPerKilometer != null }.reversed(),
    weeks = weekAmounts(routes, { it.entry.dateKey }, window) { week -> week.sumOf { shownDistance(it.meters, unit) } },
)

/** One workout's sets of one exercise. */
internal data class ExerciseWorkout(val dateKey: String, val sets: List<LoggedSet>) {
    /** The most weight a set was done with. Help is stored below zero, so less help is more. Null where no set recorded a weight. */
    val heaviest: Double? = sets.mapNotNull { it.weightKg }.maxOrNull()
    val mostReps: Double = sets.maxOf { it.reps }
}

/**
 * One exercise over the range, told by one number for each workout: its heaviest set, or its most
 * reps where the exercise is done without any weight.
 */
internal data class ExerciseProgress(
    val exerciseId: String,
    val label: String,
    /** The routine day it is done on, or was; null for one no routine knows. */
    val day: RoutineDay?,
    /** Whether the routine still asks for it. */
    val asked: Boolean,
    /** Every workout of the range that says that number, oldest first; none for an exercise that was always skipped. */
    val workouts: List<ExerciseWorkout>,
    val byWeight: Boolean,
    /** The workouts that went without it, of those that asked for it. */
    val skipped: DaysOf,
    /** The days of the workouts that asked for it, each with whether all of them did it. */
    val days: Map<String, Boolean>,
) {
    fun valueOf(workout: ExerciseWorkout): Double = if (byWeight) requireNotNull(workout.heaviest) else workout.mostReps
}

/** Every exercise a workout of the range did or left out, in the routine's order. */
internal fun AppState.exerciseProgress(activityId: String, window: CalendarWeeksWindow): List<ExerciseProgress> {
    val routine = activityRules.activity(activityId)?.routine
    val history = WorkoutHistory(this, activityId)
    val order = routine?.days.orEmpty().flatMap { it.exercises }.withIndex().associate { (index, exercise) -> exercise.id to index }
    return history.sessions
        .filter { it.dateKey in window.visibleDateKeys }
        .flatMap { session -> history.exercisesOf(session).map { session.dateKey to it } }
        .groupBy { (_, exercise) -> exercise.id }
        .mapNotNull { (exerciseId, asked) ->
            val day = routine?.dayOf(exerciseId)
            val stillAsked = day?.takeUnless { it.removed }?.retainedExercises.orEmpty().any { it.id == exerciseId }
            val done = asked.filterNot { (_, exercise) -> exercise.skipped }.map { (dateKey, exercise) -> ExerciseWorkout(dateKey, exercise.sets) }
            if (done.isEmpty() && !stillAsked) return@mapNotNull null
            // Nothing on the bar every time says nothing about progress, but its reps do.
            val byWeight = done.any { (it.heaviest ?: 0.0) != 0.0 }
            ExerciseProgress(
                exerciseId = exerciseId,
                label = asked.last().second.label,
                day = day,
                asked = stillAsked,
                workouts = if (byWeight) done.filter { it.heaviest != null } else done,
                byWeight = byWeight,
                skipped = DaysOf(asked.size - done.size, asked.size),
                days = asked.groupBy({ (dateKey, _) -> dateKey }) { (_, exercise) -> !exercise.skipped }.mapValues { (_, did) -> did.all { it } },
            )
        }
        .sortedBy { order[it.exerciseId] ?: Int.MAX_VALUE }
}
