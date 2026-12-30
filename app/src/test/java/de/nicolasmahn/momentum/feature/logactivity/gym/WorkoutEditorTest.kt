package de.nicolasmahn.momentum.feature.logactivity.gym

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.BoulderingActivityId
import de.nicolasmahn.momentum.domain.activity.GymActivityId
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.routine.ExerciseLog
import de.nicolasmahn.momentum.domain.activity.routine.ExerciseWeight
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.routine.Routine
import de.nicolasmahn.momentum.domain.activity.routine.RoutineDay
import de.nicolasmahn.momentum.domain.activity.routine.RoutineExercise
import de.nicolasmahn.momentum.domain.activity.routine.WorkoutSession
import de.nicolasmahn.momentum.domain.activity.testActivityConfiguration
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.feature.logactivity.WorkoutState
import de.nicolasmahn.momentum.feature.logactivity.rememberWorkoutState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A workout taken one exercise at a time: what its table suggests, when it is stored, and what it leaves alone. The real editor over a routine held here. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class WorkoutEditorTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val campus = RoutineExercise("ex_campus", "Campus board", 3, 5..8, weight = null, startReps = 6)
    private val hang = RoutineExercise("ex_hang", "Hangboard", 3, 5..8, ExerciseWeight(20.0, 2.5), startReps = 6)
    private val session = RoutineDay("day_s", "Session", listOf(campus, hang))
    private val bouldering = ListedActivity(BoulderingActivityId, "Bouldering", ViewIcon.Bouldering, routine = Routine(listOf(session)))

    private var state by mutableStateOf(AppState())
    private var writes = 0
    private var stores = true
    private var title = ""
    private lateinit var workout: OpenWorkout
    private val unsaved get() = workout.hasUnsavedExercise(requireNotNull(state.activity))

    private fun show(sessions: List<WorkoutSession> = emptyList(), exercises: List<RoutineExercise> = session.exercises) {
        val sport = bouldering.copy(routine = Routine(listOf(session.copy(exercises = exercises))))
        val rules = testActivityConfiguration()
        val configuration = rules.copy(activities = rules.activities.map { if (it.id == sport.id) sport else it })
        state = AppState(activity = configuration, sessions = sessions)
        workout = state.openWorkout(sport, requireNotNull(sport.day(session.id)), Today)
        compose.setContent {
            WorkoutTrackerTheme {
                // With the room the Activity screen leaves it.
                Box(Modifier.padding(horizontal = 16.dp)) {
                    GymWorkoutEditor(
                        workout = workout,
                        state = state,
                        onStateChange = { if (stores && it != state) { state = it; writes += 1 }; stores },
                        onTitleChange = { title = it },
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    /** A tap by someone who looked at the page first: the filled button rests for a moment after each use. */
    private fun click(tag: String) {
        compose.mainClock.advanceTimeBy(1_000)
        tapAtOnce(tag)
    }

    private fun tapAtOnce(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    /** Turns a column to [number], as TalkBack does. */
    private fun turn(tag: String, number: Double) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.SetProgress) { it(number.toFloat()) }
        compose.waitForIdle()
    }

    private fun shown(tag: String): String? = compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    private fun type(tag: String, text: String) {
        compose.onNodeWithTag(tag).performTextReplacement(text)
        compose.waitForIdle()
    }

    private fun storedSets(exerciseId: String): List<LoggedSet> =
        state.sessionFor(bouldering, session, Today)?.exerciseLogs?.first { it.exerciseId == exerciseId }?.sets.orEmpty()

    private fun workout(dateKey: String, exerciseId: String, vararg sets: LoggedSet) = WorkoutSession(
        id = "$dateKey-day_s", activityId = BoulderingActivityId, day = session.id, dateKey = dateKey, timestampMillis = 1L,
        exerciseLogs = listOf(ExerciseLog(exerciseId, exerciseId, sets.toList())),
    )

    @Test
    fun aPendingEditCannotReopenAClosedWorkout() {
        val rules = testActivityConfiguration()
        val gym = requireNotNull(rules.activity(GymActivityId))
        val recovery = WorkoutRecovery(compose.activity)
        state = AppState(activity = rules)
        lateinit var workouts: WorkoutState
        compose.setContent { workouts = rememberWorkoutState(state, recovery) }
        compose.runOnIdle { workouts.open(state, gym, requireNotNull(gym.day("A")), Today, "") }
        compose.waitForIdle()
        assertNotNull(recovery.read(state))

        // The last edit and closing the workout can reach the app before the next frame.
        compose.mainClock.autoAdvance = false
        compose.runOnIdle {
            requireNotNull(workouts.current).durationText = "25"
            workouts.close()
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        assertNull(recovery.read(state))
    }

    /** What the table suggests is no record. One tap records an exercise as it shows and goes on, and ends on the list. */
    @Test
    fun oneTapRecordsAnExerciseAndGoesOnToTheNext() {
        show(listOf(workout("2026-10-07", "ex_hang", LoggedSet(25.0, 8.0), LoggedSet(25.0, 7.0), LoggedSet(25.0, 6.0))))
        assertEquals("Campus board", title)
        compose.onNodeWithTag("workout_ex_campus_weight").assertDoesNotExist()
        assertEquals(0, writes)
        click("workout_exercise_done")
        assertEquals(List(3) { LoggedSet(null, 6.0) }, storedSets("ex_campus"))

        assertEquals("Hangboard", title)
        assertEquals("25 kg", shown("workout_ex_hang_weight"))
        turn("workout_ex_hang_weight", 27.5)
        turn("workout_ex_hang_reps_2", 5.0)
        assertTrue(unsaved)
        click("workout_exercise_done")
        assertEquals(listOf(LoggedSet(27.5, 8.0), LoggedSet(27.5, 7.0), LoggedSet(27.5, 5.0)), storedSets("ex_hang"))
        assertEquals(2, writes)
        assertEquals(false, unsaved)
        compose.onNodeWithTag("workout_overview").assertExists()
        assertEquals("Session", title)
    }

    /** The next exercise's button stands where the last one's was, so the second tap of a double tap records nothing. */
    @Test
    fun aDoubleTapRecordsOnlyOneExercise() {
        show()
        click("workout_exercise_done")
        tapAtOnce("workout_exercise_done")
        assertEquals(1, writes)
        assertEquals(emptyList<LoggedSet>(), storedSets("ex_hang"))
        click("workout_exercise_done")
        assertEquals(3, storedSets("ex_hang").size)
    }

    /** A finger turns the open column alone: the same swipe on another changes nothing until it is opened. */
    @Test
    fun aSwipeTurnsOnlyTheOpenColumn() {
        show(exercises = listOf(hang))
        fun swipeUpOneRow(tag: String) {
            compose.onNodeWithTag(tag).performTouchInput { swipe(start = center, end = center.copy(y = center.y - 60.dp.toPx() - viewConfiguration.touchSlop), durationMillis = 1_000) }
            compose.waitForIdle()
        }
        swipeUpOneRow("workout_ex_hang_weight")
        assertEquals("20 kg", shown("workout_ex_hang_weight"))
        assertEquals(false, unsaved)
        swipeUpOneRow("workout_ex_hang_reps_0")
        assertEquals("5 reps", shown("workout_ex_hang_reps_0"))

        click("workout_ex_hang_weight")
        swipeUpOneRow("workout_ex_hang_weight")
        assertEquals("17.5 kg", shown("workout_ex_hang_weight"))
        click("workout_exercise_done")
        assertEquals(listOf(LoggedSet(17.5, 5.0), LoggedSet(17.5, 6.0), LoggedSet(17.5, 6.0)), storedSets("ex_hang"))
    }

    @Test
    fun aSetTurnedDownToNoneIsNotRecorded() {
        show(exercises = listOf(hang))
        turn("workout_ex_hang_reps_2", 0.0)
        assertEquals("Not done", shown("workout_ex_hang_reps_2"))
        click("workout_exercise_done")
        assertEquals(List(2) { LoggedSet(20.0, 6.0) }, storedSets("ex_hang"))
        // Opened again, the set left out is not suggested as one to add.
        click("workout_open_ex_hang")
        assertEquals("Not done", shown("workout_ex_hang_reps_2"))
        click("workout_exercise_done")
        assertEquals(1, writes)
    }

    @Test
    fun anExerciseWithoutAFirstWeightAsksForItAndZeroIsAWeight() {
        show(exercises = listOf(hang.copy(weight = ExerciseWeight(null, 2.5))))
        assertEquals(true, compose.onNodeWithTag("workout_ex_hang_weight").fetchSemanticsNode().config[SemanticsProperties.Selected])
        click("workout_exercise_done")
        assertEquals(0, writes)
        compose.onNodeWithTag("workout_error").assertExists()

        click("workout_ex_hang_edit_weight")
        type("workout_ex_hang_weight_field", "0")
        click("workout_edit_done")
        click("workout_exercise_done")
        assertEquals(List(3) { LoggedSet(0.0, 6.0) }, storedSets("ex_hang"))
    }

    /** The list leads to any exercise in any order; numbers changed and not recorded wait there, and count for nothing. */
    @Test
    fun anExerciseCanBeTakenOutOfTurnAndItsNumbersWait() {
        show()
        turn("workout_ex_campus_reps_0", 8.0)
        back()
        compose.onNodeWithTag("workout_overview").assertExists()
        assertTrue(unsaved)
        click("workout_open_ex_hang")
        click("workout_exercise_done")
        assertEquals(emptyList<LoggedSet>(), storedSets("ex_campus"))
        click("workout_open_ex_campus")
        assertEquals("8 reps", shown("workout_ex_campus_reps_0"))
        turn("workout_ex_campus_reps_0", 6.0)
        assertEquals(false, unsaved)
    }

    /** The table has one weight; sets recorded with several keep them until the weight itself is changed. */
    @Test
    fun setsRecordedWithDifferentWeightsKeepThem() {
        val recorded = workout(Today, "ex_hang", LoggedSet(25.125, 6.0), LoggedSet(22.5, 6.5), LoggedSet(null, 5.0))
        show(listOf(recorded))
        click("workout_open_ex_hang")
        click("workout_exercise_done")
        assertEquals(0, writes)
        assertEquals(listOf(recorded), state.sessions)

        back()
        click("workout_open_ex_hang")
        // Opened and touched where it stands, the weight is not turned.
        repeat(2) {
            compose.onNodeWithTag("workout_ex_hang_weight").performTouchInput { click(center.copy(y = center.y + 20.dp.toPx())) }
            compose.waitForIdle()
        }
        assertEquals(false, unsaved)
        turn("workout_ex_hang_reps_0", 7.0)
        click("workout_exercise_done")
        assertEquals(listOf(LoggedSet(25.125, 7.0), LoggedSet(22.5, 6.5), LoggedSet(null, 5.0)), storedSets("ex_hang"))
    }

    /** Once the plan's reps were reached, the next weight is offered, and nothing is raised without a tap. */
    @Test
    fun aReachedTargetOffersTheNextWeight() {
        show(listOf(workout("2026-10-07", "ex_hang", *Array(3) { LoggedSet(25.0, 8.0) })), exercises = listOf(hang))
        assertEquals("25 kg", shown("workout_ex_hang_weight"))
        val offer = compose.onNodeWithTag("workout_ex_hang_weight").fetchSemanticsNode().config[SemanticsActions.CustomActions].single()
        assertEquals("Increase weight to 27.5 kg", offer.label)
        compose.runOnIdle { offer.action() }
        assertEquals("27.5 kg", shown("workout_ex_hang_weight"))
        assertEquals(null, compose.onNodeWithTag("workout_ex_hang_weight").fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions))
        assertEquals(0, writes)
    }

    /** Sets suggest the workout before the open day, set by set, never a later one. */
    @Test
    fun setsSuggestTheWorkoutBeforeTheOpenDay() {
        show(
            listOf(
                workout("2026-10-07", "ex_hang", LoggedSet(25.0, 8.0), LoggedSet(25.0, 7.0)),
                workout("2026-10-21", "ex_hang", LoggedSet(40.0, 1.0)),
            ),
            exercises = listOf(hang),
        )
        assertEquals("25 kg", shown("workout_ex_hang_weight"))
        assertEquals(listOf("8 reps", "7 reps", "7 reps"), List(3) { shown("workout_ex_hang_reps_$it") })
    }

    @Test
    fun anExerciseThatCannotBeStoredStaysOpenAndSaysSo() {
        stores = false
        show()
        turn("workout_ex_campus_reps_0", 8.0)
        click("workout_exercise_done")
        compose.onNodeWithTag("workout_error").assertExists()
        assertEquals("8 reps", shown("workout_ex_campus_reps_0"))
        assertTrue(unsaved)
    }

    /** The step is the plan's: a refused one stores nothing, a stored one turns the wheel, and what was dialled stays. */
    @Test
    fun theWeightsEditorChangesTheStepAndTakesATypedWeight() {
        show(exercises = listOf(hang))
        turn("workout_ex_hang_reps_0", 7.0)
        click("workout_ex_hang_edit_weight")
        type("workout_ex_hang_step_field", "50")
        click("workout_edit_done")
        assertEquals(0, writes)

        type("workout_ex_hang_step_field", "1,25")
        type("workout_ex_hang_weight_field", "31")
        click("workout_edit_done")
        assertEquals(1.25, state.activity!!.routineExercise("ex_hang")!!.weight!!.stepKg, 0.0)
        assertEquals("7 reps", shown("workout_ex_hang_reps_0"))
        assertEquals("31 kg", shown("workout_ex_hang_weight"))
        turn("workout_ex_hang_weight", 32.25)
        assertEquals("32.25 kg", shown("workout_ex_hang_weight"))
        assertEquals(emptyList<WorkoutSession>(), state.sessions)
    }

    /** Sets and the rep range are the plan's too; the open exercise follows at once. Back leaves the plan alone. */
    @Test
    fun theRepsEditorChangesThePlan() {
        show(exercises = listOf(hang))
        click("workout_ex_hang_edit_reps")
        click("workout_ex_hang_sets_more")
        back()
        assertEquals(0, writes)

        click("workout_ex_hang_edit_reps")
        repeat(3) { click("workout_ex_hang_sets_more") }
        click("workout_ex_hang_reps_to_more")
        click("workout_edit_done")
        val plan = state.activity!!.routineExercise("ex_hang")!!
        assertEquals(6 to 5..9, plan.sets to plan.reps)
        assertEquals(false, unsaved)
        click("workout_exercise_done")
        assertEquals(6, storedSets("ex_hang").size)
    }

    private companion object {
        const val Today = "2026-10-14"
    }
}
