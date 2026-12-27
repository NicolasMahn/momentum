package de.nicolasmahn.momentum.feature.logactivity.gym

import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.routine.RoutineDay

/** One set as the workout's table shows it. No [reps] means it was not done, and it is not recorded. */
internal data class SetDraft(val weightKg: Double?, val reps: Double)

/**
 * An exercise of an open workout: the numbers its table shows and what is [recorded] of it. The
 * numbers of an exercise without a record are a suggestion and never count as done.
 */
internal data class ExerciseDraft(val sets: List<SetDraft>, val recorded: List<LoggedSet> = emptyList()) {
    /** The weight the table's one column shows: the first set's. A set recorded with another keeps it and says so itself. */
    val weightKg: Double? get() = sets.first().weightKg

    /** The sets done, as the session stores them. */
    val doneSets: List<LoggedSet> get() = sets.filter { it.reps > 0.0 }.map { LoggedSet(it.weightKg, it.reps) }

    fun withWeight(kg: Double): ExerciseDraft = copy(sets = sets.map { it.copy(weightKg = kg) })

    fun withReps(index: Int, reps: Double): ExerciseDraft = copy(sets = sets.mapIndexed { at, set -> if (at == index) set.copy(reps = reps) else set })

    /** With [rows] sets, but never fewer than are recorded. A new one suggests what the last does, or stays undone beside recorded ones. */
    fun withRows(rows: Int): ExerciseDraft {
        val kept = sets.take(rows.coerceAtLeast(recorded.size))
        val added = sets.last().let { if (recorded.isEmpty()) it else it.copy(reps = 0.0) }
        return copy(sets = kept + List((rows - kept.size).coerceAtLeast(0)) { added })
    }

    /**
     * Whether a set still needs a weight before the exercise, done with one ([weighted]), can be
     * recorded. One recorded without a weight, before the exercise had one, stays as it is.
     */
    fun lacksWeight(weighted: Boolean): Boolean = weighted && doneSets.any { it.weightKg == null } && recorded.none { it.weightKg == null }

    companion object {
        /** [recorded] as the table opens on it, with the rest of its [rows] not done. */
        fun of(recorded: List<LoggedSet>, rows: Int): ExerciseDraft = ExerciseDraft(
            sets = recorded.map { SetDraft(it.weightKg, it.reps) } + List((rows - recorded.size).coerceAtLeast(0)) { SetDraft(recorded.last().weightKg, reps = 0.0) },
            recorded = recorded,
        )
    }
}

/**
 * Each of [exercises], by ID, as a workout opens it: as it was recorded, or suggesting set by set
 * what the last workout was ([lastSets]), its last set again for one more, and the routine's start
 * where there is no workout yet.
 */
internal fun createDraft(
    activity: ListedActivity,
    day: RoutineDay,
    exercises: List<SessionExercise>,
    state: AppState,
    dateKey: String,
): Map<String, ExerciseDraft> {
    val session = state.sessionFor(activity, day, dateKey)
    val last = lastSets(state, exercises, dateKey)
    return exercises.associate { exercise ->
        val recorded = session?.exerciseLogs?.firstOrNull { it.exerciseId == exercise.id }?.sets.orEmpty()
        exercise.id to if (recorded.isNotEmpty()) ExerciseDraft.of(recorded, exercise.rows) else {
            val before = last.getValue(exercise.id)
            val start = exercise.configured
            ExerciseDraft(
                List(exercise.rows) { index ->
                    val same = before.getOrNull(index) ?: before.lastOrNull()
                    SetDraft(
                        weightKg = if (exercise.weighted) same?.weightKg ?: start?.weight?.startKg else null,
                        reps = same?.reps ?: start?.startReps?.toDouble() ?: 0.0,
                    )
                },
            )
        }
    }
}

/** [weightKg] moved by [steps] of [stepKg], without the crumbs adding fractions leaves. */
internal fun steppedWeight(weightKg: Double, stepKg: Double, steps: Int): Double =
    if (steps == 0) weightKg else Math.round((weightKg + steps * stepKg) * 1_000.0) / 1_000.0

/** What a weight's wheel holds, heaviest first: [aroundKg] with its steps either way, and [alsoKg] where that lies between two. */
internal fun wheelWeights(aroundKg: Double, stepKg: Double, alsoKg: Double?): List<Double> =
    ((-WheelStepsEitherWay..WheelStepsEitherWay).map { steppedWeight(aroundKg, stepKg, it) } + listOfNotNull(alsoKg)).distinct().sortedDescending()

/** What a set's wheel holds, most first, down to none. Reps recorded with a fraction, [recorded], are among them, or the wheel would change them by itself. */
internal fun wheelReps(most: Int, recorded: Double): List<Double> =
    ((0..most).map(Int::toDouble) + recorded).distinct().sortedDescending()

private const val WheelStepsEitherWay = 400
