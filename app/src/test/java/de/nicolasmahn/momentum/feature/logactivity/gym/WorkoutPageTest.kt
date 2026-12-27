package de.nicolasmahn.momentum.feature.logactivity.gym

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.GymActivityId
import de.nicolasmahn.momentum.domain.activity.routine.ExerciseLog
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.routine.WorkoutSession
import de.nicolasmahn.momentum.domain.activity.testActivityConfiguration
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h1600dp-xhdpi")
class WorkoutPageTest {
    @get:Rule
    val compose = createComposeRule()

    /** A finger picks a bar of the chart. TalkBack hears the chart as one thing, so it has an action for each workout instead. */
    @Test
    fun theWorkoutComparedWithCanBeChosenWithoutTouchingABar() {
        val workouts = listOf("2026-12-08", "2026-12-15", "2026-12-22").map { dateKey ->
            WorkoutSession(dateKey, GymActivityId, "A", dateKey, 1, listOf(ExerciseLog("bench_press", "Bench Press", listOf(LoggedSet(40.0, 8.0)))))
        }
        val state = AppState(activity = testActivityConfiguration(), sessions = workouts)
        compose.setContent {
            WorkoutTrackerTheme { WorkoutPage(state, workouts.last(), onRemove = { true }, onOpenActivity = {}, onDone = null) }
        }
        fun choices() = compose.onNodeWithTag("workout_recent").fetchSemanticsNode().config[SemanticsActions.CustomActions]

        compose.onNodeWithTag("workout_other_date").assertTextEquals("Dec 15")
        assertEquals(listOf("Compare with Dec 8"), choices().map { it.label })
        compose.runOnIdle { choices().single().action() }
        compose.onNodeWithTag("workout_other_date").assertTextEquals("Dec 8")
        assertEquals(listOf("Compare with Dec 15"), choices().map { it.label })
    }
}
