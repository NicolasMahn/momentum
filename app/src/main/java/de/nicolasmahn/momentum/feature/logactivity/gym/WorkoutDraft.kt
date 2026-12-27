package de.nicolasmahn.momentum.feature.logactivity.gym

import de.nicolasmahn.momentum.core.format.formatMetricNumber
import de.nicolasmahn.momentum.core.format.parseMetricNumber
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.routine.RoutineDay
import java.util.Locale

/**
 * One set of an open workout: the numbers its page shows and, once it was done, the set recorded
 * for it. Numbers without a [recorded] set are a suggestion and never count as done.
 */
internal data class SetDraft(
    val weightText: String = "",
    val repsText: String = "",
    val recorded: LoggedSet? = null,
)

/** Where in a workout the person is: a set of an exercise, both by index. */
internal data class SetPlace(val exercise: Int, val set: Int)

internal data class WorkoutDraft(val setsByExercise: Map<String, List<SetDraft>>) {
    fun sets(exerciseId: String): List<SetDraft> = setsByExercise[exerciseId].orEmpty()

    /** The sets done, in order, as the session stores them. */
    fun recordedSets(exerciseId: String): List<LoggedSet> = sets(exerciseId).mapNotNull { it.recorded }
}

/**
 * The sets of [exercises] as a workout opens them: the recorded ones as they were recorded, then
 * open ones up to each exercise's count. An open set suggests what the same set of the last workout
 * was ([lastSets]), or the last one it had, and the routine's start where there is no workout yet.
 * After a set recorded today the weight goes on from that one.
 */
internal fun createDraft(
    activity: ListedActivity,
    day: RoutineDay,
    exercises: List<SessionExercise>,
    state: AppState,
    dateKey: String,
    locale: Locale,
): WorkoutDraft {
    val session = state.sessionFor(activity, day, dateKey)
    val last = lastSets(state, exercises, dateKey)
    return WorkoutDraft(
        exercises.associate { exercise ->
            val recorded = session?.exerciseLogs?.firstOrNull { it.exerciseId == exercise.id }?.sets.orEmpty()
            val before = last.getValue(exercise.id)
            exercise.id to List(exercise.rows) { index ->
                recorded.getOrNull(index)?.asDraft(exercise.weighted, locale) ?: run {
                    val same = before.getOrNull(index) ?: before.lastOrNull()
                    val weight = recorded.lastOrNull()?.weightKg ?: same?.weightKg ?: exercise.configured?.weight?.startKg
                    val reps = same?.reps ?: exercise.configured?.startReps?.toDouble()
                    SetDraft(
                        weightText = weight.takeIf { exercise.weighted }.asText(locale),
                        repsText = reps.asText(locale),
                    )
                }
            }
        },
    )
}

private fun LoggedSet.asDraft(weighted: Boolean, locale: Locale) =
    SetDraft(weightText = weightKg.takeIf { weighted }.asText(locale), repsText = reps.asText(locale), recorded = this)

private fun Double?.asText(locale: Locale): String = this?.let { formatMetricNumber(it, locale) }.orEmpty()

internal fun WorkoutDraft.withSet(exerciseId: String, index: Int, change: (SetDraft) -> SetDraft): WorkoutDraft =
    copy(setsByExercise = setsByExercise + (exerciseId to sets(exerciseId).mapIndexed { at, set -> if (at == index) change(set) else set }))

/** The weight of the set at [index] as [text], which the open sets after it take over: a bar once loaded stays loaded. */
internal fun WorkoutDraft.withWeight(exerciseId: String, index: Int, text: String): WorkoutDraft =
    copy(
        setsByExercise = setsByExercise + (
            exerciseId to sets(exerciseId).mapIndexed { at, set ->
                if (at == index || (at > index && set.recorded == null)) set.copy(weightText = text) else set
            }
            ),
    )

/**
 * [text] moved by [delta], but not below [least]. An empty field starts from zero; text that does
 * not read as a number is left for the person to fix rather than silently counted as zero.
 */
internal fun steppedNumber(text: String, delta: Double, locale: Locale, least: Double = Double.NEGATIVE_INFINITY): String {
    val current = if (text.isBlank()) 0.0 else parseMetricNumber(text) ?: return text
    return formatMetricNumber((current + delta).coerceAtLeast(least), locale)
}

/** Whether the set still needs a weight before it can be recorded. A set recorded without one stays as it is. */
internal fun SetDraft.lacksWeight(weighted: Boolean): Boolean =
    weighted && parseMetricNumber(weightText) == null && !(recorded != null && recorded.weightKg == null && weightText.isBlank())

/**
 * The set these numbers say, or null while they say none: reps above zero, with a weight where the
 * exercise is done with one ([weighted]). A number left as it was recorded stays exactly that
 * number, though the field shows it rounded, and a weight the exercise no longer asks for stays
 * with its set.
 */
internal fun SetDraft.toLoggedSetOrNull(weighted: Boolean, locale: Locale): LoggedSet? {
    if (lacksWeight(weighted)) return null
    val reps = recorded?.reps?.takeIf { it.asText(locale) == repsText } ?: parseMetricNumber(repsText)?.takeIf { it > 0.0 } ?: return null
    val weight = if (!weighted || (recorded != null && recorded.weightKg.asText(locale) == weightText)) recorded?.weightKg else parseMetricNumber(weightText)
    return LoggedSet(weightKg = weight, reps = reps)
}

/** The open sets of an exercise as its numbers say them, or null while one of them says none. */
internal fun WorkoutDraft.openSets(exercise: SessionExercise, locale: Locale): List<LoggedSet>? =
    sets(exercise.id).filter { it.recorded == null }.map { it.toLoggedSetOrNull(exercise.weighted, locale) ?: return null }

/** Every open set of [exercise] done with the numbers it shows, or null while one of them says none. */
internal fun WorkoutDraft.withAllDone(exercise: SessionExercise, locale: Locale): WorkoutDraft? {
    val done = sets(exercise.id).map { set -> if (set.recorded != null) set else set.copy(recorded = set.toLoggedSetOrNull(exercise.weighted, locale) ?: return null) }
    return copy(setsByExercise = setsByExercise + (exercise.id to done))
}

/** The first open set of the exercise at [index], or its first set where all are done. */
internal fun WorkoutDraft.placeIn(exercises: List<SessionExercise>, index: Int): SetPlace =
    SetPlace(index, sets(exercises[index].id).indexOfFirst { it.recorded == null }.coerceAtLeast(0))

/** The next open set in the exercises after the one at [index]; null once there is none. */
internal fun WorkoutDraft.nextExercise(exercises: List<SessionExercise>, index: Int): SetPlace? =
    nextOpen(exercises, SetPlace(index, sets(exercises[index].id).lastIndex))

/** The next open set after [place], in this exercise and then in those after it; null once there is none. */
internal fun WorkoutDraft.nextOpen(exercises: List<SessionExercise>, place: SetPlace): SetPlace? =
    exercises.indices.asSequence()
        .flatMap { exercise -> sets(exercises[exercise].id).indices.asSequence().map { SetPlace(exercise, it) } }
        .dropWhile { it != place }
        .drop(1)
        .firstOrNull { sets(exercises[it.exercise].id)[it.set].recorded == null }
