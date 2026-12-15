package de.nicolasmahn.momentum.feature.settings

import androidx.annotation.StringRes
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.domain.activity.NamedActivityIds
import de.nicolasmahn.momentum.domain.activity.freshExerciseId
import de.nicolasmahn.momentum.domain.activity.freshRoutineDayId
import de.nicolasmahn.momentum.domain.activity.routine.ExerciseWeight
import de.nicolasmahn.momentum.domain.activity.routine.Routine
import de.nicolasmahn.momentum.domain.activity.routine.RoutineDay
import de.nicolasmahn.momentum.domain.activity.routine.RoutineExercise

/** Jeremy Ethier’s full-body beginner A/B tables. The plan gives no loads, so the first weight is left blank. */
internal fun beginnerRoutine(ids: NamedActivityIds, text: (Int) -> String): Routine {
    val days = ids.days.toMutableSet()
    val exercises = ids.exercises.toMutableSet()
    fun exercise(@StringRes name: Int, reps: IntRange, sets: Int = 3, weighted: Boolean = true) = RoutineExercise(
        id = freshExerciseId(exercises).also(exercises::add),
        label = text(name),
        sets = sets,
        reps = reps,
        weight = if (weighted) ExerciseWeight(startKg = null, stepKg = 2.5) else null,
        startReps = reps.first,
    )
    fun day(letter: String, vararg items: RoutineExercise) = RoutineDay(
        id = freshRoutineDayId(days).also(days::add),
        label = text(R.string.activity_settings_day_lettered).format(letter),
        exercises = items.toList(),
    )
    return Routine(
        listOf(
            day(
                "A",
                exercise(R.string.example_bench_press, 8..10),
                exercise(R.string.example_back_squat, 8..10),
                exercise(R.string.example_pull_ups, 6..10, weighted = false),
                exercise(R.string.example_leg_curl, 10..15),
                exercise(R.string.example_overhead_press, 6..10),
                exercise(R.string.example_face_pulls, 10..15, sets = 2),
            ),
            day(
                "B",
                exercise(R.string.example_deadlift, 8..10),
                exercise(R.string.example_incline_press, 8..12),
                exercise(R.string.example_split_squat, 8..10),
                exercise(R.string.example_row, 8..12),
                exercise(R.string.example_lateral_raise, 8..12),
            ),
        ),
    )
}
