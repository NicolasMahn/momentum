package de.nicolasmahn.momentum.feature.logactivity.gym

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.BoulderingActivityId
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
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A workout taken one set at a time: what a set suggests, when it is stored, and what Finish leaves alone. The real editor over a routine held here. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h1600dp-xhdpi")
class WorkoutEditorTest {
    @get:Rule
    val compose = createComposeRule()

    private val campus = RoutineExercise("ex_campus", "Campus board", 3, 5..8, weight = null, startReps = 6)
    private val hang = RoutineExercise("ex_hang", "Hangboard", 3, 5..8, ExerciseWeight(20.0, 2.5), startReps = 6)
    private val session = RoutineDay("day_s", "Session", listOf(campus, hang))
    private val bouldering = ListedActivity(BoulderingActivityId, "Bouldering", ViewIcon.Bouldering, routine = Routine(listOf(session)))

    private var state by mutableStateOf(AppState())
    private var writes = 0
    private var stores = true
    private var finishedWith: String? = null

    private fun show(sessions: List<WorkoutSession> = emptyList(), exercises: List<RoutineExercise> = session.exercises) {
        val sport = bouldering.copy(routine = Routine(listOf(session.copy(exercises = exercises))))
        val rules = testActivityConfiguration()
        val configuration = rules.copy(activities = rules.activities.map { if (it.id == sport.id) sport else it })
        state = AppState(activity = configuration, sessions = sessions)
        compose.setContent {
            WorkoutTrackerTheme {
                // With the room the Activity screen leaves it.
                Box(Modifier.padding(horizontal = 16.dp)) {
                    GymWorkoutEditor(
                        configuration = configuration,
                        activity = sport,
                        selectedDay = session.id,
                        dateKey = Today,
                        durationMinutes = null,
                        durationIsValid = true,
                        state = state,
                        onStateChange = { if (stores) { state = it; writes += 1 }; stores },
                        onFinished = { finishedWith = it },
                    )
                }
            }
        }
    }

    /** A tap by someone who looked at the page first: the buttons rest for a moment after recording. */
    private fun click(tag: String) {
        compose.mainClock.advanceTimeBy(1_000)
        tapAtOnce(tag)
    }

    private fun tapAtOnce(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun type(tag: String, text: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString(text)) }
        compose.waitForIdle()
    }

    private fun input(tag: String): String = compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    /** Finishing hands over the workout it stored, whose page opens next. */
    private fun assertFinishedWith(sets: Int) {
        val workout = state.sessions.single { it.dateKey == Today }
        assertEquals(workout.id, finishedWith)
        assertEquals(sets, workout.totalLoggedSets)
    }

    private fun storedSets(exerciseId: String): List<LoggedSet> =
        state.sessionFor(bouldering, session, Today)?.exerciseLogs?.first { it.exerciseId == exerciseId }?.sets.orEmpty()

    private fun workout(dateKey: String, exerciseId: String, vararg sets: LoggedSet) = WorkoutSession(
        id = "$dateKey-day_s", activityId = BoulderingActivityId, day = session.id, dateKey = dateKey, timestampMillis = 1L,
        exerciseLogs = listOf(ExerciseLog(exerciseId, exerciseId, sets.toList())),
    )

    /** One tap for each exercise records its sets as they show, names what comes next, and ends on the list. */
    @Test
    fun oneTapRecordsAnExerciseAndGoesOnToTheNext() {
        show(listOf(workout("2026-10-07", "ex_hang", LoggedSet(25.0, 8.0), LoggedSet(25.0, 7.0), LoggedSet(25.0, 6.0))))
        compose.onNodeWithTag("workout_then").assertContentDescriptionEquals("Then: Hangboard")
        assertEquals(0, writes)
        click("workout_exercise_done")
        assertEquals(List(3) { LoggedSet(null, 6.0) }, storedSets("ex_campus"))

        compose.onNodeWithTag("workout_then").assertContentDescriptionEquals("Then: Finish workout")
        click("workout_ex_hang_weight_up")
        click("workout_exercise_done")
        assertEquals(listOf(LoggedSet(27.5, 8.0), LoggedSet(27.5, 7.0), LoggedSet(27.5, 6.0)), storedSets("ex_hang"))
        assertEquals(2, writes)
        click("finish_workout")
        assertFinishedWith(sets = 6)
    }

    /** Once the plan's reps were reached, the next weight is one tap away for every open set, and nothing is raised without it. */
    @Test
    fun aReachedTargetOffersTheNextWeight() {
        show(listOf(workout("2026-10-07", "ex_hang", *Array(3) { LoggedSet(25.0, 8.0) })), exercises = listOf(hang))
        assertEquals("25", input("workout_ex_hang_weight_0"))
        click("workout_ex_hang_increase")
        assertEquals(0, writes)
        compose.onNodeWithTag("workout_ex_hang_increase").assertIsNotEnabled()
        click("workout_ex_hang_weight_down")
        compose.onNodeWithTag("workout_ex_hang_increase").assertIsEnabled()
        click("workout_ex_hang_increase")
        click("workout_exercise_done")
        assertEquals(List(3) { LoggedSet(27.5, 8.0) }, storedSets("ex_hang"))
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

    /** A set recorded alone stays as it was recorded when the rest follow, and a set without a number is shown instead of left out. */
    @Test
    fun theRestOfAnExerciseFollowsASetRecordedAlone() {
        show(exercises = listOf(hang))
        click("workout_set_done")
        click("workout_ex_hang_set_2")
        type("workout_ex_hang_reps_2", "")
        click("workout_ex_hang_set_1")
        click("workout_ex_hang_weight_up")
        click("workout_exercise_done")
        assertEquals(listOf(LoggedSet(20.0, 6.0)), storedSets("ex_hang"))
        compose.onNodeWithTag("workout_ex_hang_reps_2").assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Reps missing"))

        type("workout_ex_hang_reps_2", "4")
        click("workout_exercise_done")
        assertEquals(listOf(LoggedSet(20.0, 6.0), LoggedSet(22.5, 6.0), LoggedSet(22.5, 4.0)), storedSets("ex_hang"))
    }

    /** What a set suggests is no record: each one is stored when it is done, and the workout moves on by itself to the list. */
    @Test
    fun aWorkoutGoesFromSetToSetAndStoresEachWhenItIsDone() {
        show(exercises = listOf(campus.copy(sets = 1), hang.copy(sets = 2)))
        assertEquals("6", input("workout_ex_campus_reps_0"))
        compose.onNodeWithTag("workout_ex_campus_weight_0").assertDoesNotExist()
        assertEquals(0, writes)

        click("workout_exercise_done")
        assertEquals(listOf(LoggedSet(null, 6.0)), storedSets("ex_campus"))
        assertEquals("20", input("workout_ex_hang_weight_0"))
        click("workout_ex_hang_weight_up")
        click("workout_ex_hang_reps_down")
        assertEquals(1, writes)
        click("workout_set_done")
        // The bar stays as it was loaded.
        assertEquals("22.5", input("workout_ex_hang_weight_1"))
        click("workout_exercise_done")
        assertEquals(listOf(LoggedSet(22.5, 5.0), LoggedSet(22.5, 6.0)), storedSets("ex_hang"))

        compose.onNodeWithTag("workout_overview").assertExists()
        click("finish_workout")
        assertEquals(3, writes)
        assertFinishedWith(sets = 3)
    }

    @Test
    fun aSetWithoutAFirstWeightAsksForItAndZeroIsAWeight() {
        show(exercises = listOf(hang.copy(weight = ExerciseWeight(null, 2.5))))
        assertEquals("", input("workout_ex_hang_weight_0"))
        click("workout_set_done")
        assertEquals(0, writes)
        compose.onNodeWithTag("workout_ex_hang_weight_0").assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "kg missing"))

        type("workout_ex_hang_weight_0", "0")
        click("workout_set_done")
        assertEquals(listOf(LoggedSet(0.0, 6.0)), storedSets("ex_hang"))
    }

    /** The list leads to any exercise in any order, and Finish leaves what was not done unrecorded. */
    @Test
    fun anExerciseCanBeTakenOutOfTurnAndTheRestLeftOut() {
        show()
        click("workout_all_exercises")
        click("finish_workout")
        compose.onNodeWithTag("finish_workout_error").assertExists()
        click("workout_open_ex_hang")
        click("workout_set_done")
        click("workout_all_exercises")
        click("finish_workout")
        assertFinishedWith(sets = 1)
        assertEquals(emptyList<LoggedSet>(), storedSets("ex_campus"))
    }

    /** A recorded workout opens on its list, and finished untouched it is left as it was. */
    @Test
    fun aRecordedWorkoutFinishedUntouchedWritesNothing() {
        val recorded = workout(Today, "ex_hang", LoggedSet(null, 6.0), LoggedSet(null, 6.0))
        show(listOf(recorded))
        click("finish_workout")
        assertEquals(0, writes)
        assertFinishedWith(sets = 2)
        assertEquals(listOf(recorded), state.sessions)
    }

    /** A done set is corrected in place; text that is no number leaves what is recorded. */
    @Test
    fun aCorrectionToADoneSetIsStoredAsItIsMade() {
        show(listOf(workout(Today, "ex_hang", LoggedSet(20.0, 6.0), LoggedSet(20.0, 6.0))))
        click("workout_open_ex_hang")
        click("workout_ex_hang_set_0")
        type("workout_ex_hang_reps_0", "")
        assertEquals(listOf(LoggedSet(20.0, 6.0), LoggedSet(20.0, 6.0)), storedSets("ex_hang"))
        type("workout_ex_hang_reps_0", "7")
        assertEquals(listOf(LoggedSet(20.0, 7.0), LoggedSet(20.0, 6.0)), storedSets("ex_hang"))
        // The set after it is a fact of its own.
        click("workout_ex_hang_weight_up")
        assertEquals(listOf(LoggedSet(22.5, 7.0), LoggedSet(20.0, 6.0)), storedSets("ex_hang"))
    }

    @Test
    fun aSetDoneByMistakeIsRemovedInTwoTaps() {
        show(listOf(workout(Today, "ex_hang", LoggedSet(20.0, 6.0), LoggedSet(20.0, 5.0))))
        click("workout_open_ex_hang")
        click("workout_ex_hang_set_0")
        click("workout_set_remove")
        assertEquals(2, storedSets("ex_hang").size)
        click("workout_set_remove")
        assertEquals(listOf(LoggedSet(20.0, 5.0)), storedSets("ex_hang"))
        compose.onNodeWithTag("workout_set_remove").assertDoesNotExist()
    }

    /** Sets suggest the workout before the open day, set by set, never a later one. */
    @Test
    fun setsSuggestTheWorkoutBeforeTheOpenDay() {
        show(
            listOf(
                workout("2026-10-07", "ex_hang", LoggedSet(25.0, 8.0), LoggedSet(24.0, 7.0)),
                workout("2026-10-21", "ex_hang", LoggedSet(40.0, 1.0)),
            ),
        )
        click("workout_all_exercises")
        click("workout_open_ex_hang")
        assertEquals("25", input("workout_ex_hang_weight_0"))
        assertEquals("8", input("workout_ex_hang_reps_0"))
        click("workout_ex_hang_set_1")
        assertEquals("24", input("workout_ex_hang_weight_1"))
        assertEquals("7", input("workout_ex_hang_reps_1"))
        click("workout_ex_hang_set_2")
        assertEquals("7", input("workout_ex_hang_reps_2"))
    }

    @Test
    fun aSetThatCannotBeStoredStaysOpenAndSaysSo() {
        stores = false
        show()
        type("workout_ex_campus_reps_0", "8")
        click("workout_set_done")
        compose.onNodeWithTag("workout_save_error_ex_campus").assertExists()
        assertEquals("8", input("workout_ex_campus_reps_0"))
        compose.onNodeWithTag("workout_set_remove").assertDoesNotExist()
    }

    /** The pencil changes the routine's step in place: a refused one stores nothing, and − and + add a stored one. */
    @Test
    fun theStepIsChangedInPlaceAndKeepsWhatWasTyped() {
        show(exercises = listOf(hang))
        type("workout_ex_hang_reps_0", "7")
        click("workout_ex_hang_step")
        type("workout_ex_hang_step_field", "50")
        click("workout_ex_hang_step_save")
        assertEquals(0, writes)

        type("workout_ex_hang_step_field", "1,25")
        click("workout_ex_hang_step_save")
        assertEquals(1.25, state.activity!!.routineExercise("ex_hang")!!.weight!!.stepKg, 0.0)
        assertEquals("7", input("workout_ex_hang_reps_0"))
        click("workout_ex_hang_weight_up")
        assertEquals("21.25", input("workout_ex_hang_weight_0"))
    }

    private companion object {
        const val Today = "2026-10-14"
    }
}
