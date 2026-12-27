package de.nicolasmahn.momentum.feature.statistics

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ActivityEntry
import de.nicolasmahn.momentum.domain.activity.GymActivityId
import de.nicolasmahn.momentum.domain.activity.JoggingActivityId
import de.nicolasmahn.momentum.domain.activity.route.straightRoute
import de.nicolasmahn.momentum.domain.activity.routine.ExerciseLog
import de.nicolasmahn.momentum.domain.activity.routine.LoggedSet
import de.nicolasmahn.momentum.domain.activity.routine.WorkoutSession
import de.nicolasmahn.momentum.domain.activity.testActivityConfiguration
import de.nicolasmahn.momentum.domain.activity.withActivity
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.measurement.MeasurementLog
import de.nicolasmahn.momentum.domain.measurement.testWeightMeasurement
import de.nicolasmahn.momentum.domain.measurement.withWeight
import de.nicolasmahn.momentum.domain.ref
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.trackerRef
import de.nicolasmahn.momentum.domain.trackerStatisticsContributions
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What a person can do on the pages below Statistics, beyond reading them. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2400dp-xhdpi")
class StatisticsPagesTest {
    @get:Rule
    val compose = createComposeRule()

    /** A Saturday; the four weeks begin on Monday, 30 November. */
    private val today = "2026-12-26"
    private val opened = mutableListOf<StatisticsPage>()

    /** The exercise left out most leads and is the one whose workouts the calendar shows, until another is chosen. */
    @Test
    fun theGymAlsoTellsWhichExercisesAreLeftOut() {
        val activity = testActivityConfiguration()
        val day = requireNotNull(activity.activity(GymActivityId)?.routine).days.first()
        val (kept, skipped) = day.retainedExercises
        val workouts = listOf("2026-12-01" to false, "2026-12-08" to true, "2026-12-15" to false).map { (dateKey, whole) ->
            WorkoutSession(dateKey, GymActivityId, day.id, dateKey, 1, listOf(
                ExerciseLog(kept.id, kept.label, listOf(LoggedSet(40.0, 8.0))),
                ExerciseLog(skipped.id, skipped.label, if (whole) listOf(LoggedSet(20.0, 8.0)) else emptyList()),
            ))
        }
        show(StatisticsPage.Activity(GymActivityId), AppState(sessions = workouts).withActivity(activity))

        compose.onNodeWithTag("statistics_exercise_line_${kept.id}").assertExists()
        compose.onNodeWithTag("statistics_exercises_skipped").performSemanticsAction(SemanticsActions.OnClick)

        compose.onNodeWithTag("statistics_exercise_line_${kept.id}").assertDoesNotExist()
        val most = compose.onNodeWithTag("statistics_skipped_${skipped.id}").assertIsSelected().assertTextContains("2 of 3 times")
        val least = compose.onNodeWithTag("statistics_skipped_${kept.id}").assertTextContains("0 of 3 times")
        assertTrue(most.fetchSemanticsNode().positionInRoot.y < least.fetchSemanticsNode().positionInRoot.y)
        assertCalendarSays("${skipped.label}: Skipped 2 of 3 times")
        least.performSemanticsAction(SemanticsActions.OnClick)
        assertCalendarSays("${kept.label}: Skipped 0 of 3 times")
    }

    /** Nothing asks for an exercise no routine knows, so there it is never left out. */
    @Test
    fun withoutARoutineThereIsNothingToLeaveOut() {
        val workout = WorkoutSession("one", GymActivityId, "gone", today, 1, listOf(ExerciseLog("sled", "Sled", listOf(LoggedSet(80.0, 8.0)))))
        show(StatisticsPage.Activity(GymActivityId), AppState(sessions = listOf(workout)).withActivity())

        compose.onNodeWithTag("statistics_exercise_sled").assertExists()
        compose.onNodeWithTag("statistics_exercises_skipped").assertDoesNotExist()
    }

    /** The header's Back already leads to the page a run was opened from. */
    @Test
    fun aRunDoesNotOfferTheWayBackTwice() {
        val run = StatisticsPage.Recording("run")
        val jogging = StatisticsPage.Activity(JoggingActivityId)
        show(run, runs, cameFrom = jogging)
        compose.onNodeWithTag("route_page").assertExists()
        compose.onNodeWithTag("route_open_activity").assertDoesNotExist()
    }

    @Test
    fun aRunOpenedFromItsDayLeadsToTheOthers() {
        show(StatisticsPage.Recording("run"), runs, cameFrom = null)
        compose.onNodeWithTag("route_open_activity").performClick()
        assertEquals(listOf<StatisticsPage>(StatisticsPage.Activity(JoggingActivityId)), opened)
    }

    /** Touching where the line leads says the guess and what it is made from; touching it again lets it go. */
    @Test
    fun theEndOfTheLineSaysWhatItIsAGuessFrom() {
        val weight = testWeightMeasurement()
        val first = LocalDate.parse("2026-11-29")
        // 100 g less every day, so 14 days on it is 1.4 kg less than today's 77.3.
        val logs = (0..27).map { day -> MeasurementLog(weight.id, first.plusDays(day.toLong()).toString(), day.toLong(), 80.0 - day * 0.1) }
        show(StatisticsPage.View(weight.ref.trackerRef), AppState(measurementLogs = logs).withWeight(weight))

        val chart = compose.onNodeWithTag("measurement_history_chart")
        chart.assert(hasContentDescription("Going by the last 4 weeks: 75.9 kg on Sat, Jan 9", substring = true))
        fun touchTheEnd() = chart.performTouchInput { click(Offset(width * 0.95f, height / 2f)) }
        touchTheEnd()
        compose.onNodeWithTag("statistics_answer").assertTextContains("75.9", substring = true).assertTextContains("Jan 9, going by the last 4 weeks")
        touchTheEnd()
        compose.onNodeWithTag("statistics_answer").assertTextContains("77.3", substring = true)
    }

    private val runs = AppState(activityEntries = listOf(
        ActivityEntry("run", JoggingActivityId, "Jogging", "2026-12-22", 1, route = straightRoute(5.0, 330)),
    )).withActivity()

    private fun assertCalendarSays(words: String) {
        compose.onNodeWithTag("statistics_skipped_calendar", useUnmergedTree = true).assertExists()
        compose.onNode(hasContentDescription(words, substring = true)).assertExists()
    }

    private fun show(page: StatisticsPage, state: AppState, cameFrom: StatisticsPage? = null) {
        val ref = (page as? StatisticsPage.View)?.ref
        val contribution = state.trackerStatisticsContributions(FeatureVisibilitySettings()).firstOrNull { it.ref == ref }
        compose.setContent {
            WorkoutTrackerTheme {
                StatisticsPageScreen(page, state, today, StatisticsRange.FourWeeks, {}, contribution, null, HolidaySchedule(), opened::add, cameFrom, { true }, {})
            }
        }
    }
}
