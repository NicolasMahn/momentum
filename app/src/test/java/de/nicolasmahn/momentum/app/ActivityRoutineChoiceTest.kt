package de.nicolasmahn.momentum.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import de.nicolasmahn.momentum.core.time.currentDateKey
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ActivityEdit
import de.nicolasmahn.momentum.domain.activity.BoulderingActivityId
import de.nicolasmahn.momentum.domain.activity.GymActivityId
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.applyingEdits
import de.nicolasmahn.momentum.domain.activity.routine.Routine
import de.nicolasmahn.momentum.domain.activity.routine.RoutineDay
import de.nicolasmahn.momentum.domain.activity.routine.RoutineExercise
import de.nicolasmahn.momentum.domain.activity.testActivityConfiguration
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A routine comes with its activity wherever it is picked: Other shows the picker of an activity
 * that has a routine, and the reminder's tap chooses the activity it named. Walked through the app
 * on the real habit day, as the screen reads it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h1600dp-xhdpi")
class ActivityRoutineChoiceTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val todayKey = currentDateKey()
    private var state by mutableStateOf(AppState())
    private var request by mutableStateOf<AppNavigationRequest?>(null)

    /** Bouldering has a routine with a weightless exercise, and Yoga, listed fifth and so under Other, has one too. */
    private val configuration = testActivityConfiguration().applyingEdits(
        listOf(
            ActivityEdit.AddRoutineDay(BoulderingActivityId, RoutineDay("day_boulder", "Session", listOf(RoutineExercise("ex_campus", "Campus board", 3, 5..8, weight = null, startReps = 6)))),
            ActivityEdit.AddActivity(ListedActivity("act_yoga", "Yoga", ViewIcon.Bolt, routine = Routine(listOf(RoutineDay("day_flow", "Flow", listOf(RoutineExercise("ex_sun", "Sun salutation", 2, 5..10, weight = null, startReps = 5))))))),
        ),
        LocalDate.parse(todayKey),
    )

    private fun show() {
        state = AppState(activity = configuration)
        compose.setContent {
            WorkoutTrackerTheme {
                MomentumApp(state = state, onStateChange = { state = it; true }, onActivitySave = ActivitySaveNotExpected, requestedNavigation = request, onDestinationConsumed = { request = null })
            }
        }
        // Home fits the window, so there is nothing to scroll it by; the Activity screen always scrolls.
        compose.onNodeWithTag("home_log_activity").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    @Test
    fun otherShowsThePickerOfAnActivityWithARoutineAndATypedNameHasNone() {
        show()
        click("activity_choice_custom")
        compose.onNodeWithTag("activity_save").assertExists()

        click("activity_other_act_yoga")
        compose.onNodeWithTag("activity_other_act_yoga").assertIsSelected()
        compose.onNodeWithTag("gym_plan_day_flow").assertExists()
        compose.onNodeWithTag("activity_save").assertDoesNotExist()
        compose.onNodeWithTag("activity_name").assertExists()

        click("gym_plan_day_flow")
        compose.onNodeWithTag("workout_ex_sun_reps_0").assertExists()
        compose.onNodeWithTag("activity_name").assertDoesNotExist()
        back()
        back()
        compose.onNodeWithTag("gym_plan_day_flow").assertExists()
        compose.onNodeWithTag("activity_other_act_yoga").assertIsSelected()

        // Jogging has no routine, so the plain entry is back.
        click("activity_other_jogging")
        compose.onNodeWithTag("gym_plan_day_flow").assertDoesNotExist()
        compose.onNodeWithTag("activity_save").assertExists()
    }

    @Test
    fun anIncomingReminderCannotDropTheOpenExercise() {
        show()
        click("activity_choice_gym")
        click("gym_plan_a")
        click("workout_bench_press_edit_weight")
        val weight = compose.onNodeWithTag("workout_bench_press_weight_field")
        weight.performTextReplacement("31,25")

        fun remind(id: String) {
            compose.runOnIdle { request = AppNavigationRequest(AppDestination.Activity, activityTarget = ActivityLaunchTarget.Activity(id)) }
            compose.waitForIdle()
        }

        remind(GymActivityId)
        remind("act_gone")
        compose.onNodeWithTag("activity_discard").assertDoesNotExist()
        weight.assertTextContains("31,25")
        remind(BoulderingActivityId)
        compose.onNodeWithTag("activity_discard_stay").performSemanticsAction(SemanticsActions.OnClick)
        weight.assertTextContains("31,25")
        remind(BoulderingActivityId)
        compose.onNodeWithTag("activity_discard_confirm").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("activity_choice_bouldering").assertIsSelected()
    }

    @Test
    fun theRemindersTapChoosesTheActivityItNamedWhereverItIs() {
        show()

        compose.runOnIdle { request = AppNavigationRequest(AppDestination.Activity, activityTarget = ActivityLaunchTarget.Activity("act_yoga")) }
        compose.waitForIdle()
        compose.onNodeWithTag("activity_choice_custom").assertIsSelected()
        compose.onNodeWithTag("activity_other_act_yoga").assertIsSelected()
        compose.onNodeWithTag("gym_plan_day_flow").assertExists()

        compose.runOnIdle { request = AppNavigationRequest(AppDestination.Activity, activityTarget = ActivityLaunchTarget.Activity(BoulderingActivityId)) }
        compose.waitForIdle()
        compose.onNodeWithTag("activity_choice_bouldering").assertIsSelected()
        compose.onNodeWithTag("gym_plan_day_boulder").assertExists()

        // An activity nothing offers any more leaves the screen as it is.
        compose.runOnIdle { request = AppNavigationRequest(AppDestination.Activity, activityTarget = ActivityLaunchTarget.Activity("act_gone")) }
        compose.waitForIdle()
        compose.onNodeWithTag("activity_choice_bouldering").assertIsSelected()
        compose.onNodeWithTag("gym_plan_day_boulder").assertExists()
    }
}
