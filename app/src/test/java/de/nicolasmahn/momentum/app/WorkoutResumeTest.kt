package de.nicolasmahn.momentum.app

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.time.currentDateKey
import de.nicolasmahn.momentum.domain.activity.GymActivityId
import de.nicolasmahn.momentum.domain.activity.routine.ExerciseLog
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.routine.WorkoutSession
import de.nicolasmahn.momentum.domain.activity.testActivityConfiguration
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.persistence.PreferencesFeatureVisibilityRepository
import de.nicolasmahn.momentum.persistence.PreferencesTrackerRepository
import de.nicolasmahn.momentum.widget.MoWidgetProvider
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Separate launches have no saved instance state in common, as after swiping the task away. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class WorkoutResumeTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val repository = PreferencesTrackerRepository(context)
    private val today = currentDateKey()

    @Before
    fun installGym() {
        val last = WorkoutSession(
            id = "last", activityId = GymActivityId, day = "A",
            dateKey = LocalDate.parse(today).minusWeeks(1).toString(), timestampMillis = 1L,
            exerciseLogs = listOf(ExerciseLog("row", "Row", List(3) { LoggedSet(40.0, 10.0) })),
        )
        val initial = repository.load().copy(activity = testActivityConfiguration(), sessions = listOf(last))
        assertTrue(repository.save(initial))
        assertTrue(PreferencesFeatureVisibilityRepository(context).save(FeatureVisibilitySettings()))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun reopeningFromTheWidgetContinuesTheSetWithoutRecordingIt() {
        ActivityScenario.launch(MainActivity::class.java).use {
            openDayA()
            click("workout_exercise_done")
            click("workout_exercise_done")
            turn("workout_row_reps_0", 11)
            click("workout_row_reps_1")
        }
        val before = repository.load()
        assertEquals(6, before.sessions.single { it.dateKey == today }.totalLoggedSets)

        val widgets = shadowOf(AppWidgetManager.getInstance(context))
        val id = widgets.createWidget(MoWidgetProvider::class.java, R.layout.mo_widget)
        shadowOf(context).clearNextStartedActivities()
        assertTrue(widgets.getViewFor(id).performClick())
        val intent = requireNotNull(shadowOf(context).nextStartedActivity)
        assertEquals(MainActivity::class.java.name, intent.component?.className)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_SINGLE_TOP != 0)
        ActivityScenario.launch<MainActivity>(intent).use {
            assertEquals("40 kg", value("workout_row_weight"))
            assertEquals(listOf("11 reps", "10 reps", "10 reps"), List(3) { value("workout_row_reps_$it") })
            compose.onNodeWithTag("workout_row_reps_1").assertIsSelected()
            assertEquals(before, repository.load())

            click("workout_exercise_done")
            compose.onNodeWithTag("workout_lateral_raises_weight").assertExists()
            val saved = repository.load().sessions.single { it.dateKey == today }
            assertEquals(9, saved.totalLoggedSets)
            assertEquals(listOf(11.0, 10.0, 10.0), saved.exerciseLogs.single { it.exerciseId == "row" }.sets.map { it.reps })
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithTag("workout_lateral_raises_weight").assertExists()
            click("top_back")
            click("top_back")
            compose.onNodeWithTag("workout_page").assertExists()
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithTag("home_log_activity").assertExists()
            openDayA()
            compose.onNodeWithTag("workout_overview").assertExists()
        }
    }

    @Test
    fun theListKeepsDraftsBeforeTheFirstRecordUntilExplicitDiscard() {
        val before = repository.load()
        ActivityScenario.launch(MainActivity::class.java).use {
            openDayA()
            turn("workout_bench_press_reps_0", 8)
            click("top_back")
            click("workout_open_row")
            turn("workout_row_reps_1", 0)
            click("top_back")
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithTag("workout_overview").assertExists()
            click("top_back")
            click("activity_discard_stay")
            click("workout_open_bench_press")
            assertEquals("8 reps", value("workout_bench_press_reps_0"))
            click("top_back")
            click("workout_open_row")
            scenario.recreate()
            assertEquals("Not done", value("workout_row_reps_1"))
            compose.onNodeWithTag("workout_row_reps_1").assertIsSelected()
            click("top_back")
            click("top_back")
            click("activity_discard_confirm")
            compose.onNodeWithTag("gym_plan_a").assertExists()
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            openDayA()
            assertEquals("10 reps", value("workout_bench_press_reps_0"))
            assertEquals(before, repository.load())
        }
    }

    @Test
    fun returningToAWeightFieldKeepsTheDayBeingCorrectedAndDoesNotSubmitTheEdit() {
        val yesterday = LocalDate.parse(today).minusDays(1).toString()
        val before = repository.load()
        ActivityScenario.launch(MainActivity::class.java).use {
            click("home_log_activity")
            click("activity_history_$yesterday")
            click("activity_choice_gym")
            click("gym_plan_a")
            click("workout_bench_press_edit_weight")
            compose.onNodeWithTag("workout_bench_press_weight_field").performTextReplacement("31,25")
            compose.waitForIdle()
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithTag("workout_bench_press_weight_field").assertTextContains("31,25")
            click("workout_edit_done")
            assertEquals("31.25 kg", value("workout_bench_press_weight"))
            assertEquals(before, repository.load())
            click("workout_exercise_done")
            val saved = repository.load().sessions.single { it.dateKey == yesterday }
            assertEquals(31.25, saved.exerciseLogs.first().sets.first().weightKg)
            assertTrue(repository.load().sessions.none { it.dateKey == today })
        }
    }

    @Test
    fun anExplicitDestinationTakesPrecedenceWithoutDiscardingTheWorkout() {
        ActivityScenario.launch(MainActivity::class.java).use {
            openDayA()
            turn("workout_bench_press_reps_2", 7)
        }
        // Consuming a reminder clears its action, which ActivityScenario uses to identify its window.
        val reminder = shadowOf(homeDestinationPendingIntent(context)).savedIntent
        Robolectric.buildActivity(MainActivity::class.java, reminder).setup().use {
            openDayA()
            assertEquals("7 reps", value("workout_bench_press_reps_2"))
        }
        assertTrue(PreferencesFeatureVisibilityRepository(context).save(FeatureVisibilitySettings().hiding(DashboardFeature.Activity)))
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithTag("home_settings").assertExists()
            compose.onNodeWithTag("workout_exercise_page").assertDoesNotExist()
        }
    }

    private fun openDayA() {
        click("home_log_activity")
        click("activity_choice_gym")
        click("gym_plan_a")
    }

    private fun click(tag: String) {
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun turn(tag: String, reps: Int) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.SetProgress) { it(reps.toFloat()) }
        compose.waitForIdle()
    }

    private fun value(tag: String) =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.StateDescription]
}
