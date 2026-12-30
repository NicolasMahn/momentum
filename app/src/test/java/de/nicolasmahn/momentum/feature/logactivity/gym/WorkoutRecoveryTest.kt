package de.nicolasmahn.momentum.feature.logactivity.gym

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ActivityEdit
import de.nicolasmahn.momentum.domain.activity.GymActivityId
import de.nicolasmahn.momentum.domain.activity.applyingActivityEdits
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.withActivity
import de.nicolasmahn.momentum.feature.logactivity.WorkoutState
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class WorkoutRecoveryTest {
    private val dateKey = "2026-12-30"
    private val state = AppState().withActivity()
    private val gym = requireNotNull(state.activity?.activity(GymActivityId))
    private val day = requireNotNull(gym.day("A"))
    private val row = day.exercises.single { it.id == "row" }

    @After
    fun applyPendingSnapshots() {
        // These edits touch Compose state without a Compose test rule to drain the main queue.
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun aBriefInterruptionAcrossFourResumesAndALongOneWaitsForTheSameWorkout() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var now = Instant.parse("2026-12-31T03:59:00Z").toEpochMilli()
        val saved = state.openWorkout(gym, day, dateKey, "19")
        saved.show(row.id)
        saved.selectColumn(row.id, WeightColumn)
        saved.change(row.id, listOf(SetDraft(-2.125, 7.5), SetDraft(0.0, 0.0), SetDraft(null, 4.0)))
        saved.editing = ExerciseEdit.Reps(4, 9..11)
        WorkoutRecovery(context) { now }.write(saved.snapshot())

        now += Duration.ofMinutes(2).toMillis()
        val recovery = WorkoutRecovery(context) { now }
        val resumed = requireNotNull(recovery.read(state, recentOnly = true))
        assertEquals(saved.snapshot(), resumed.snapshot())
        assertEquals(dateKey, resumed.dateKey)
        assertNull(resumed.session)
        assertFalse(resumed.recordedChanges)

        now += Duration.ofHours(6).toMillis()
        assertNull(recovery.read(state, recentOnly = true))
        val workouts = WorkoutState(recovery, null)
        workouts.open(state, gym, day, dateKey, "")
        assertEquals(saved.snapshot(), workouts.current?.snapshot())
        workouts.close()
        assertNull(recovery.read(state))
    }

    @Test
    fun pickingTheSamePlanRespectsTheChosenDateAndNewMinutes() {
        val recovery = WorkoutRecovery(ApplicationProvider.getApplicationContext())
        val saved = state.openWorkout(gym, day, dateKey, "19")
        saved.show(row.id)

        fun pick(date: String): OpenWorkout {
            recovery.write(saved.snapshot())
            val workouts = WorkoutState(recovery, null)
            workouts.open(state, gym, day, date, "25")
            return requireNotNull(workouts.current)
        }

        assertEquals("bench_press", pick("2026-12-31").exerciseId)
        val sameDate = pick(dateKey)
        assertEquals(row.id, sameDate.exerciseId)
        assertEquals("25", sameDate.durationText)
    }

    @Test
    fun aDifferentPlanOrderStillFindsTheExerciseButARemovedDayCannotReopen() {
        val workout = state.openWorkout(gym, day, dateKey)
        workout.show(row.id)
        val snapshot = workout.snapshot()
        fun after(edit: ActivityEdit) = state.applyingActivityEdits(listOf(edit), LocalDate.parse(dateKey))
        val reordered = after(ActivityEdit.MoveExerciseUp(row.id))
        assertEquals(row.id, reordered.activity?.activity(gym.id)?.day(day.id)?.exercises?.get(1)?.id)
        assertEquals(row.id, reordered.restoreWorkout(snapshot)?.exerciseId)
        assertNull(after(ActivityEdit.RemoveRoutineDay(day.id)).restoreWorkout(snapshot))
        assertNull(AppState().restoreWorkout(snapshot))
        assertNull(state.restoreWorkout("{"))
    }

    @Test
    fun aWeightChangedInTheDraftMustStillBeVisibleToRecordIt() {
        val saved = state.openWorkout(gym, day, dateKey)
        saved.show(row.id)
        saved.change(row.id, List(row.sets) { SetDraft(40.0, 10.0) })
        val withoutWeight = ActivityEdit.SetExerciseNumbers(row.id, row.sets, row.reps, weight = null, startReps = row.startReps)
        fun AppState.unweighted() = applyingActivityEdits(listOf(withoutWeight), LocalDate.parse(dateKey))
        assertNull(state.unweighted().restoreWorkout(saved.snapshot()))

        val recorded = state.withReplacedWorkoutSets(gym, day, row.planned, List(row.sets) { LoggedSet(40.0, 9.0) }, dateKey)
        saved.stored(recorded.sessionFor(gym, day, dateKey))
        assertEquals(saved.changedSets, recorded.unweighted().restoreWorkout(saved.snapshot())?.changedSets)
    }

    @Test
    fun aReplacedOrDeletedRecordCannotBeOverwrittenByAnOldDraft() {
        val stored = state.withReplacedWorkoutSets(gym, day, row.planned, listOf(LoggedSet(40.0, 9.0)), dateKey, 100L)
        val workout = stored.openWorkout(gym, day, dateKey)
        workout.show(row.id)
        workout.change(row.id, List(3) { SetDraft(40.0, 11.0) })
        val snapshot = workout.snapshot()
        assertEquals(workout.changedSets, stored.restoreWorkout(snapshot)?.changedSets)
        val newer = stored.withReplacedWorkoutSets(gym, day, row.planned, listOf(LoggedSet(40.0, 12.0)), dateKey, 200L)
        assertNull(newer.restoreWorkout(snapshot))
        assertNull(stored.withWorkoutDuration(gym, day, dateKey, 20).restoreWorkout(snapshot))
        assertNull(state.restoreWorkout(snapshot))
    }
}
