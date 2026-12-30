package de.nicolasmahn.momentum.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.ui.assertWordsFit
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.GymActivityId
import de.nicolasmahn.momentum.domain.activity.NamedActivityIds
import de.nicolasmahn.momentum.domain.activity.testActivityConfiguration
import de.nicolasmahn.momentum.feature.logactivity.gym.GymWorkoutEditor
import de.nicolasmahn.momentum.feature.logactivity.gym.openWorkout
import java.time.LocalDate
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** "Wiederholungen" is written out wherever an exercise's reps are set, and still reads whole on a narrow phone with a large font. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RepsWordsFitTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val activity = testActivityConfiguration()
    private val gym = requireNotNull(activity.activity(GymActivityId))
    private val day = requireNotNull(gym.day("A"))
    private val exercise = day.exercises.first()

    private fun show(fontScale: Float, content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                WorkoutTrackerTheme {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) { content() }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun settingsReadWhole(fontScale: Float, summaries: List<String>) {
        val draft = ActivitySettingsDraft(activity, LocalDate.of(2026, 7, 21))
        show(fontScale) {
            ActivitiesPart(
                view = draft.edited, draft = draft, named = NamedActivityIds(), level = ActivitiesLevel.Day(GymActivityId, day.id),
                onLevel = {}, testTag = "part",
            )
        }
        summaries.forEach(compose::assertWordsFit)
        compose.onNodeWithTag("part_exercise_${exercise.id}_plan").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        listOf("Wiederholungen von", "Wiederholungen bis", "Startwiederholungen").forEach(compose::assertWordsFit)
    }

    private fun workoutReadsWhole(fontScale: Float) {
        val state = AppState(activity = activity)
        show(fontScale) {
            GymWorkoutEditor(workout = state.openWorkout(gym, day, "2026-07-21"), state = state, onStateChange = { true }, onTitleChange = {})
        }
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        val ranges = day.exercises.map { "${it.reps.first}–${it.reps.last} Wiederholungen" }
        ranges.distinct().forEach(compose::assertWordsFit)
        // The widest range has to leave the pencil its size.
        val widest = day.exercises.maxBy { "${it.reps.first}–${it.reps.last}".length }
        compose.onNodeWithTag("workout_open_${widest.id}").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        val words = "${widest.reps.first}–${widest.reps.last} Wiederholungen"
        compose.assertWordsFit(words)
        val button = compose.onNodeWithTag("workout_${widest.id}_edit_reps").getBoundsInRoot()
        val label = compose.onNodeWithText(words, useUnmergedTree = true).getBoundsInRoot()
        assertTrue("The pencil is squeezed", button.right - label.right >= 24.dp + 18.dp + 8.dp - 1.dp)
    }

    private val whole = day.exercises.map { "${it.sets} Sätze · ${it.reps.first}–${it.reps.last} Wiederholungen" }.distinct()
    private val short = day.exercises.map { "${it.sets} × ${it.reps.first}–${it.reps.last}" }.distinct()

    @Test @Config(qualifiers = "de-w411dp-h891dp-xhdpi") fun settingsOnAUsualPhone() = settingsReadWhole(1f, whole)
    @Test @Config(qualifiers = "de-w360dp-h800dp-xhdpi") fun settingsOnASmallPhone() = settingsReadWhole(1f, short)
    @Test @Config(qualifiers = "de-w345dp-h800dp-xhdpi") fun settingsOnAPhoneWithALargeDisplaySize() = settingsReadWhole(1f, short)
    @Test @Config(qualifiers = "de-w320dp-h800dp-xhdpi") fun settingsOnANarrowPhone() = settingsReadWhole(1f, short)
    @Test @Config(qualifiers = "de-w320dp-h800dp-xhdpi") fun settingsOnANarrowPhoneInLargeText() = settingsReadWhole(1.3f, short)
    @Test @Config(qualifiers = "de-w411dp-h891dp-xhdpi") fun workoutOnAUsualPhone() = workoutReadsWhole(1f)
    @Test @Config(qualifiers = "de-w360dp-h800dp-xhdpi") fun workoutOnASmallPhone() = workoutReadsWhole(1f)
    @Test @Config(qualifiers = "de-w320dp-h800dp-xhdpi") fun workoutOnANarrowPhone() = workoutReadsWhole(1f)
    @Test @Config(qualifiers = "de-w320dp-h800dp-xhdpi") fun workoutOnANarrowPhoneInLargeText() = workoutReadsWhole(1.3f)
}
