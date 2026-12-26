package de.nicolasmahn.momentum.feature.statistics

import de.nicolasmahn.momentum.core.time.CalendarWeeksWindow
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.DistanceUnit
import de.nicolasmahn.momentum.domain.activity.activityRules
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.routine.WorkoutSession
import de.nicolasmahn.momentum.feature.logactivity.route.RecordedRoute
import de.nicolasmahn.momentum.feature.logactivity.route.fastestSeconds
import de.nicolasmahn.momentum.feature.logactivity.route.recordedRoutesOf
import de.nicolasmahn.momentum.feature.logactivity.route.shownDistance
import java.math.BigDecimal

/** What the records of one activity say. Which parts there are depends on what it records: routes, sets, or only that it was done. */
internal data class OneActivityStatistics(
    val frequency: WeeklyFrequency,
    val days: List<ActivityCalendarDay>,
    /** Null for an activity that never recorded a route. */
    val routes: RouteStatistics?,
    /** The exercises done in the range, in the routine's order. */
    val exercises: List<ExerciseProgress>,
)

internal fun AppState.oneActivityStatistics(activityId: String, window: CalendarWeeksWindow): OneActivityStatistics {
    val own = activityRecords().filter { it.kind.activityId == activityId }
    val byDate = own.groupBy({ it.dateKey }) { it.kind }
    return OneActivityStatistics(
        frequency = weeklyFrequency(own.map { it.dateKey }, window),
        days = window.dateKeys.map { key ->
            val happened = key in window.visibleDateKeys
            ActivityCalendarDay(key, if (happened) byDate[key].orEmpty().distinct() else emptyList(), upcoming = !happened)
        },
        routes = recordedRoutesOf(activityId).takeIf { it.isNotEmpty() }?.let { routeStatistics(it, activityRules.distanceUnit, window) },
        exercises = exerciseProgress(activityId, window),
    )
}

/** An activity's recorded routes: how far each week, and the best of the range. */
internal data class RouteStatistics(
    /** Every recording there is, newest first. */
    val all: List<RecordedRoute>,
    /** Those of the range that went far enough to measure, oldest first. */
    val inRange: List<RecordedRoute>,
    /** The distance of each week, in the unit it is shown in: the sum of what each recording shows. */
    val weeks: List<WeekAmount<BigDecimal>>,
    val longest: RecordedRoute?,
    val fastestOne: RouteBest?,
    val fastestFew: RouteBest?,
) {
    val thisWeek: BigDecimal get() = weeks.last().amount
    val lastWeek: WeekAmount<BigDecimal> get() = weeks[weeks.lastIndex - 1]
}

/** A recording with the time of its fastest kilometre or miles. */
internal data class RouteBest(val recorded: RecordedRoute, val seconds: Long)

/** How many whole kilometres or miles in a row the longer best covers: about half an hour of running in either. */
internal val DistanceUnit.fewInARow: Int
    get() = when (this) {
        DistanceUnit.Kilometers -> 5
        DistanceUnit.Miles -> 3
    }

private fun routeStatistics(routes: List<RecordedRoute>, unit: DistanceUnit, window: CalendarWeeksWindow): RouteStatistics {
    val inRange = routes.filter { it.entry.dateKey in window.visibleDateKeys && it.secondsPerKilometer != null }.reversed()
    fun fastest(count: Int) = inRange.mapNotNull { recorded -> recorded.fastestSeconds(count, unit)?.let { RouteBest(recorded, it) } }.minByOrNull { it.seconds }
    return RouteStatistics(
        all = routes,
        inRange = inRange,
        weeks = weekAmounts(routes, { it.entry.dateKey }, window) { week -> week.sumOf { shownDistance(it.meters, unit) } },
        longest = inRange.maxByOrNull { it.meters },
        fastestOne = fastest(1),
        fastestFew = fastest(unit.fewInARow),
    )
}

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
    /** Every workout of the range it was done in, oldest first, one whose sets kept no weight too. */
    val all: List<ExerciseWorkout>,
    /** Those of them that say that number; at least one. */
    val workouts: List<ExerciseWorkout>,
    /** The last such workout before the range, which a single one inside it is compared with. */
    private val before: ExerciseWorkout?,
    val byWeight: Boolean,
) {
    val latest: ExerciseWorkout get() = workouts.last()

    /** What the latest workout is compared with: the first of the range, or the last before it. Null for the only one ever. */
    val baseline: ExerciseWorkout? get() = workouts.first().takeIf { workouts.size > 1 } ?: before

    fun valueOf(workout: ExerciseWorkout): Double = if (byWeight) requireNotNull(workout.heaviest) else workout.mostReps

    val change: Double? get() = baseline?.let { valueOf(latest) - valueOf(it) }
}

internal fun AppState.exerciseProgress(activityId: String, window: CalendarWeeksWindow): List<ExerciseProgress> {
    val routine = activityRules.activity(activityId)?.routine
    val logged = sessions
        .filter { it.activityId == activityId }
        .sortedWith(WorkoutSession.ByDate)
        .flatMap { session -> session.exerciseLogs.filter { it.sets.isNotEmpty() }.map { session.dateKey to it } }
        .groupBy { (_, log) -> log.exerciseId }
    val start = window.dateKeys.first()
    val progress = logged.mapNotNull { (exerciseId, logs) ->
        val workouts = logs.map { (dateKey, log) -> ExerciseWorkout(dateKey, log.sets) }
        val shown = workouts.filter { it.dateKey in window.visibleDateKeys }
        // Nothing on the bar every time says nothing about progress, but its reps do.
        val byWeight = shown.any { (it.heaviest ?: 0.0) != 0.0 }
        val telling = if (byWeight) workouts.filter { it.heaviest != null } else workouts
        telling.filter { it.dateKey in window.visibleDateKeys }.takeIf { it.isNotEmpty() }?.let { inRange ->
            val recordedName = logs.last().second.exerciseName
            ExerciseProgress(
                exerciseId = exerciseId,
                label = routine?.exerciseLabel(exerciseId, recordedName) ?: recordedName,
                all = shown,
                workouts = inRange,
                before = telling.lastOrNull { it.dateKey < start },
                byWeight = byWeight,
            )
        }
    }
    val order = routine?.days.orEmpty().flatMap { it.exercises }.withIndex().associate { (index, exercise) -> exercise.id to index }
    val twice = progress.groupingBy { it.label }.eachCount().filterValues { it > 1 }.keys
    return progress
        // One name on two days is two exercises, which only their day tells apart.
        .map { one -> if (one.label in twice) one.copy(label = listOfNotNull(one.label, routine?.dayOf(one.exerciseId)?.label).joinToString(" · ")) else one }
        .sortedBy { order[it.exerciseId] ?: Int.MAX_VALUE }
}
