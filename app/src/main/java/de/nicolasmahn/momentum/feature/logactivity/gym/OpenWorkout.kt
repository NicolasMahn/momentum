package de.nicolasmahn.momentum.feature.logactivity.gym

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ActivityConfiguration
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.routine.RepsASet
import de.nicolasmahn.momentum.domain.activity.routine.RoutineDay
import de.nicolasmahn.momentum.domain.activity.routine.SetsAnExercise
import de.nicolasmahn.momentum.domain.activity.routine.WorkoutSession

/**
 * What is still on the table between exercises. Only Finished turns a draft into a record.
 * The exercise is identified by its ID even if the plan is reordered. Null means the list.
 */
internal class OpenWorkout(
    val activity: ListedActivity,
    val day: RoutineDay,
    val dateKey: String,
    session: WorkoutSession?,
    exerciseId: String?,
    columns: Map<String, Int> = emptyMap(),
    editing: ExerciseEdit? = null,
    changedSets: Map<String, List<SetDraft>> = emptyMap(),
    durationText: String = "",
    recordedChanges: Boolean = false,
) {
    var session by mutableStateOf(session)
        private set
    var exerciseId by mutableStateOf(exerciseId)
        private set
    var columns by mutableStateOf(columns)
        private set
    var editing by mutableStateOf(editing)
    var changedSets by mutableStateOf(changedSets)
        private set
    var durationText by mutableStateOf(durationText)
    var recordedChanges by mutableStateOf(recordedChanges)
        private set

    fun hasUnsavedExercise(rules: ActivityConfiguration): Boolean = changedSets.isNotEmpty() || when (val edit = editing) {
        is ExerciseEdit.Weight -> edit.weight != null || edit.step != null
        is ExerciseEdit.Reps -> {
            val plan = exerciseId?.let(rules::routineExercise)
            plan == null || edit.sets != plan.sets || edit.reps != plan.reps
        }
        null -> false
    }

    fun show(id: String?) {
        exerciseId = id
        editing = null
    }

    fun selectColumn(id: String, column: Int) {
        columns = columns + (id to column)
    }

    fun finish(id: String) {
        changedSets = changedSets - id
        columns = columns - id
    }

    fun change(id: String, sets: List<SetDraft>?) {
        changedSets = if (sets == null) changedSets - id else changedSets + (id to sets)
    }

    fun stored(after: WorkoutSession?) {
        if (session != after) recordedChanges = true
        session = after
    }
}

/** Unconfirmed edits on the two pages behind the pencil buttons. */
internal sealed interface ExerciseEdit {
    /** Null leaves the original number intact, even if its display rounds it. */
    data class Weight(val weight: String? = null, val step: String? = null) : ExerciseEdit

    data class Reps(val sets: Int, val reps: IntRange) : ExerciseEdit {
        init {
            require(sets in SetsAnExercise && !reps.isEmpty() && reps.first in RepsASet && reps.last in RepsASet)
        }
    }
}

internal fun AppState.openWorkout(activity: ListedActivity, day: RoutineDay, dateKey: String, minutes: String = ""): OpenWorkout {
    val session = sessionFor(activity, day, dateKey)
    return OpenWorkout(
        activity = activity,
        day = day,
        dateKey = dateKey,
        session = session,
        exerciseId = if (session == null) day.retainedExercises.first().id else null,
        durationText = session?.durationMinutes?.toString() ?: minutes,
    )
}
