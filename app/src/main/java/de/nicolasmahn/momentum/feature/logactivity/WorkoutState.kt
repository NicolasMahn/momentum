package de.nicolasmahn.momentum.feature.logactivity

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.routine.RoutineDay
import de.nicolasmahn.momentum.feature.logactivity.gym.OpenWorkout
import de.nicolasmahn.momentum.feature.logactivity.gym.WorkoutRecovery
import de.nicolasmahn.momentum.feature.logactivity.gym.openWorkout
import de.nicolasmahn.momentum.feature.logactivity.gym.restoreWorkout
import de.nicolasmahn.momentum.feature.logactivity.gym.snapshot
import kotlinx.coroutines.flow.filterNotNull

/** Navigation owns the workout so leaving Activity can end it, but losing the window cannot. */
internal class WorkoutState(private val recovery: WorkoutRecovery?, initial: OpenWorkout?) {
    data class Heading(val title: String, val icon: ImageVector)

    var heading by mutableStateOf<Heading?>(null)
    var current by mutableStateOf(initial)
        private set

    fun open(state: AppState, activity: ListedActivity, day: RoutineDay, dateKey: String, minutes: String) {
        // After a longer break, picking the same workout still finds its unsaved sets.
        val saved = recovery?.read(state)?.takeIf {
            it.activity.id == activity.id && it.day.id == day.id && it.dateKey == dateKey
        }
        if (saved != null && saved.session?.durationMinutes == null && minutes.isNotBlank()) saved.durationText = minutes
        current = saved ?: state.openWorkout(activity, day, dateKey, minutes)
    }

    fun close() {
        // A reminder may have opened another screen without ever opening the saved workout.
        if (current == null) return
        current = null
        recovery?.clear()
    }
}

@Composable
internal fun rememberWorkoutState(state: AppState, recovery: WorkoutRecovery? = null, resume: Boolean = false): WorkoutState {
    val workouts = rememberSaveable(
        saver = Saver(
            save = { it.current?.snapshot().orEmpty() },
            restore = { WorkoutState(recovery, it.takeIf(String::isNotEmpty)?.let(state::restoreWorkout)) },
        ),
    ) { WorkoutState(recovery, if (resume) recovery?.read(state, recentOnly = true) else null) }
    if (recovery != null) {
        LaunchedEffect(workouts, recovery) {
            // Read the current workout inside the flow so a pending edit cannot undo close().
            snapshotFlow { workouts.current?.snapshot() }.filterNotNull().collect(recovery::write)
        }
        // Pausing can precede the next frame, and the break starts now even if the last edit was earlier.
        LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
            workouts.current?.let { recovery.write(it.snapshot()) }
        }
    }
    return workouts
}
