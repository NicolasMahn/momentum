package de.nicolasmahn.momentum.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import de.nicolasmahn.momentum.core.time.currentDateKey
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ActivityEdit
import de.nicolasmahn.momentum.domain.activity.ActivityEntry
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.applyingEdits
import de.nicolasmahn.momentum.domain.activity.routine.ExerciseLog
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.routine.Routine
import de.nicolasmahn.momentum.domain.activity.routine.RoutineDay
import de.nicolasmahn.momentum.domain.activity.routine.RoutineExercise
import de.nicolasmahn.momentum.domain.activity.routine.WorkoutSession
import de.nicolasmahn.momentum.domain.activity.testActivityConfiguration
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.checklist.ChecklistItem
import de.nicolasmahn.momentum.domain.checklist.Checkpoint
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.checklist.recordOn
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * What a day screen holds and has not saved is not thrown away in passing: Back, the arrow and,
 * on a checklist, another day of its calendar ask first, and Keep editing keeps it. A screen with
 * nothing unsaved is left at once, and an activity picked from Other's list is no typing.
 */
@RunWith(RobolectricTestRunner::class)
class UnsavedDayWorkTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val today = currentDateKey()
    private val yesterday = LocalDate.parse(today).minusDays(1).toString()
    private val plants = ChecklistConfiguration(
        id = "chk_plants",
        label = "Plants",
        icon = ViewIcon.Checklist,
        hue = ViewHue.Pine,
        checkpoints = listOf(Checkpoint("cpt_morning", CheckpointTime.Fixed(LocalTime.of(8, 0)), remind = false)),
        items = listOf(ChecklistItem("itm_water", "Water")),
    )
    private val flow = RoutineDay("day_flow", "Flow", listOf(RoutineExercise("ex_sun", "Sun salutation", 2, 5..10, weight = null, startReps = 5)))
    private val activity = testActivityConfiguration().applyingEdits(
        listOf(ActivityEdit.AddActivity(ListedActivity("act_yoga", "Yoga", ViewIcon.Bolt, routine = Routine(listOf(flow))))),
        LocalDate.parse(today),
    ).copy(logsDuration = true)
    private val flowToday = WorkoutSession(
        id = "$today-day_flow", activityId = "act_yoga", day = "day_flow", dateKey = today, timestampMillis = 200L,
        exerciseLogs = listOf(ExerciseLog("ex_sun", "Sun salutation", listOf(LoggedSet(null, 6.0)))),
        durationMinutes = 20,
    )
    private val yogaEntry = ActivityEntry("entry-y", "act_yoga", "Yoga", today, 100L)
    private val stored = AppState(checklists = listOf(plants), activity = activity, activityEntries = listOf(yogaEntry), sessions = listOf(flowToday))
    private var state by mutableStateOf(stored)

    private val tag = "checklist_chk_plants"
    private val water = "${tag}_status_itm_water"
    private val discard = "${tag}_discard"

    private fun setApp() = compose.setContent {
        WorkoutTrackerTheme { MomentumApp(state = state, onStateChange = { state = it; true }, onActivitySave = ActivitySaveNotExpected) }
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    /** A day of the calendar, which sits below the form. */
    private fun clickDay(dateKey: String) {
        compose.onNodeWithTag("${tag}_history_$dateKey").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun systemBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun onHome() = compose.onNodeWithTag("home_checklist_${plants.id}").assertExists()

    @Test
    fun backAsksBeforeTicksAreLostAndKeepEditingKeepsThem() {
        setApp()
        click("home_checklist_${plants.id}")
        click(water)

        systemBack()
        compose.onNodeWithTag(discard).assertExists()
        click("${discard}_stay")
        compose.onNodeWithTag(discard).assertDoesNotExist()
        compose.onNodeWithTag(water).assertIsOn()

        click("top_back")
        click("${discard}_confirm")
        onHome()
        assertTrue(state.recordOn(plants.id, today).isEmpty)
    }

    @Test
    fun anotherDayAsksBeforeTicksAreLost() {
        setApp()
        click("home_checklist_${plants.id}")
        click(water)

        clickDay(yesterday)
        click("${discard}_stay")
        compose.onNodeWithTag(water).assertIsOn()
        compose.onNodeWithTag("${tag}_selected_day").assertDoesNotExist()

        clickDay(yesterday)
        click("${discard}_confirm")
        compose.onNodeWithTag("${tag}_selected_day").assertExists()
        compose.onNodeWithTag(water).assertIsOff()
        assertEquals(stored, state)
    }

    @Test
    fun anUntouchedScreenIsLeftWithoutAQuestion() {
        setApp()
        click("home_checklist_${plants.id}")
        clickDay(yesterday)
        compose.onNodeWithTag(discard).assertDoesNotExist()
        systemBack()
        onHome()
    }

    @Test
    fun activityAsksForATypedNameAndNotForAPickedOne() {
        setApp()
        click("home_log_activity")
        click("activity_choice_custom")
        click("activity_other_act_yoga")
        systemBack()
        onHome()

        click("home_log_activity")
        click("activity_choice_custom")
        compose.onNodeWithTag("activity_name").performTextReplacement("Rowing")
        compose.waitForIdle()
        systemBack()
        compose.onNodeWithTag("activity_discard").assertExists()
        click("activity_discard_confirm")
        onHome()
        assertEquals(stored, state)
    }

    /** A workout's numbers count once its exercise is recorded, so Back asks before it leaves with some that were not. */
    @Test
    fun backAsksBeforeAnExercisesChangedNumbersAreLost() {
        setApp()
        click("home_log_activity")
        click("activity_choice_custom")
        click("activity_other_act_yoga")
        click("gym_plan_day_flow")
        click("workout_open_ex_sun")
        compose.onNodeWithTag("workout_ex_sun_reps_0").performSemanticsAction(SemanticsActions.SetProgress) { it(9f) }
        compose.waitForIdle()
        systemBack()
        systemBack()
        click("activity_discard_stay")
        compose.onNodeWithTag("workout_overview").assertExists()
        systemBack()
        click("activity_discard_confirm")
        compose.onNodeWithTag("gym_plan_day_flow").assertExists()
        assertEquals(stored, state)
    }

    /** The minutes of a recorded workout are stored as they are typed, so there is nothing to ask about. */
    @Test
    fun aRecordedWorkoutsMinutesAreStoredAsTheyAreTyped() {
        setApp()
        click("home_log_activity")
        click("activity_choice_custom")
        click("activity_other_act_yoga")
        click("gym_plan_day_flow")
        compose.onNodeWithTag("activity_duration").performTextReplacement("35")
        compose.waitForIdle()
        assertEquals(35, state.sessions.single().durationMinutes)
        systemBack()
        compose.onNodeWithTag("activity_discard").assertDoesNotExist()
        compose.onNodeWithTag("workout_page").assertExists()
    }
}
