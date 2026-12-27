package de.nicolasmahn.momentum.feature.logactivity

import de.nicolasmahn.momentum.domain.activity.DistanceUnit
import android.content.pm.PackageManager
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import de.nicolasmahn.momentum.core.ui.MomentumWindow
import de.nicolasmahn.momentum.core.ui.WindowFold
import de.nicolasmahn.momentum.core.ui.assertWordsFit
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ActivityEdit
import de.nicolasmahn.momentum.domain.activity.CyclingActivityId
import de.nicolasmahn.momentum.domain.activity.GymActivityId
import de.nicolasmahn.momentum.domain.activity.activityDaysForWeek
import de.nicolasmahn.momentum.domain.activity.applyingEdits
import de.nicolasmahn.momentum.domain.activity.route.LocationFix
import de.nicolasmahn.momentum.domain.activity.route.Route
import de.nicolasmahn.momentum.domain.activity.route.RoutePoint
import de.nicolasmahn.momentum.domain.activity.route.RouteRecording
import de.nicolasmahn.momentum.domain.activity.testActivityConfiguration
import de.nicolasmahn.momentum.feature.logactivity.route.RecordingPage
import de.nicolasmahn.momentum.feature.logactivity.route.RouteRecorder
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h1600dp-xhdpi")
class ActivityRouteTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = "2026-11-17"
    private val configuration = testActivityConfiguration()
        .applyingEdits(listOf(ActivityEdit.SetActivityRecordsRoute(CyclingActivityId, true)), LocalDate.parse(today))
    private val started = 1_763_366_400_000L

    /** Two kilometres north and back, four minutes each way, with a pause of six in between. */
    private val ridden = Route(listOf(
        (0..10).map { RoutePoint.of(48.7758 + it * 0.0009, 9.1829, it * 24L) },
        (0..10).map { RoutePoint.of(48.7848 - it * 0.0009, 9.1829, 600 + it * 24L) },
    ))

    /** The ride as its recording stands when Finish is tapped: paused at the turn for six minutes, and ended back home. */
    private val recording = RouteRecording(CyclingActivityId, started, ridden, pausedAtMillis = started + 840_000, pausedMillis = 360_000)

    /** The ride as its entry keeps it, with the eight minutes it ran. */
    private val ride = ridden.copy(seconds = 480)

    @Test
    fun aFinishedRecordingIsAnEntryOfItsDayWithItsRouteAndTheMinutesItRan() {
        val result = recordRoute(AppState(activity = configuration), recording, today) as RecordActivityResult.Success
        val entry = result.entry
        assertEquals(CyclingActivityId, entry.activityId)
        assertEquals(today, entry.dateKey)
        assertEquals(started, entry.timestampMillis)
        assertEquals(ride, entry.route)
        // It ran for 480 seconds; the 360 s pause is not part of them.
        assertEquals(8, entry.durationMinutes)
        // A ride is an active day as any entry is: its distance makes it no more of one.
        assertEquals(1, activityDaysForWeek(result.state.activityEntries, emptyList(), LocalDate.parse("2026-11-17").minusDays(1)))
    }

    @Test
    fun aRecordingThatFoundNoGpsIsStillTheActivityDoneForAsLongAsItRan() {
        val indoors = RouteRecording(CyclingActivityId, started)
        val result = recordRoute(AppState(activity = configuration), indoors, today, finishedAtMillis = started + 12 * 60_000) as RecordActivityResult.Success
        assertNull(result.entry.route)
        assertEquals(12, result.entry.durationMinutes)
        // Stopped within half a minute, it has no minutes to keep.
        val atOnce = recordRoute(AppState(activity = configuration), indoors, today, finishedAtMillis = started + 20_000) as RecordActivityResult.Success
        assertNull(atOnce.entry.durationMinutes)
    }

    @Test
    fun finishingTheSameRecordingTwiceLeavesOneEntry() {
        val once = (recordRoute(AppState(activity = configuration), recording, today) as RecordActivityResult.Success).state
        val twice = (recordRoute(once, recording, today) as RecordActivityResult.Success).state
        assertEquals(1, twice.activityEntries.size)
    }

    @Test
    fun aRideOfAnActivityRemovedMeanwhileIsKeptAndTheActivityStaysRemoved() {
        val removed = configuration.applyingEdits(listOf(ActivityEdit.RemoveActivity(CyclingActivityId)), LocalDate.parse(today))
        val saved = (recordRoute(AppState(activity = removed), recording, today) as RecordActivityResult.Success).state
        assertEquals(ride, saved.activityEntries.single().route)
        assertEquals(true, requireNotNull(saved.activity).activity(CyclingActivityId)?.removed)
    }

    @Test
    fun onlyTodaysLogOfAnActivityRecordedWithGpsOffersARecording() {
        shadowOf(RuntimeEnvironment.getApplication().packageManager).setSystemFeature(PackageManager.FEATURE_LOCATION_GPS, true)
        var state by mutableStateOf(AppState(activity = configuration))
        compose.setContent {
            WorkoutTrackerTheme {
                ActivityLogScreen(state = state, onStateChange = { state = it; true }, onEmptyWorkoutFinished = {}, onOpenWorkout = { _, _ -> }, onOpenRoute = { _, _ -> }, todayKey = today)
            }
        }
        click("activity_choice_$CyclingActivityId")
        compose.onNodeWithTag("activity_route_start").assertIsDisplayed()
        // The button under it still logs the ride without a recording.
        compose.onNodeWithTag("activity_save").assertIsDisplayed()

        click("activity_history_2026-11-16")
        compose.onNodeWithTag("activity_route_start").assertDoesNotExist()

        click("activity_history_$today")
        // Another activity, here the gym with its routine, offers none.
        click("activity_choice_$GymActivityId")
        compose.onNodeWithTag("activity_route_start").assertDoesNotExist()
    }

    /** A routine and a recording go together where a person gave an activity both: the recording is offered above the routine's days. */
    @Test
    fun anActivityWithARoutineAndGpsRecordingOffersBoth() {
        shadowOf(RuntimeEnvironment.getApplication().packageManager).setSystemFeature(PackageManager.FEATURE_LOCATION_GPS, true)
        val both = configuration.applyingEdits(listOf(ActivityEdit.SetActivityRecordsRoute(GymActivityId, true)), LocalDate.parse(today))
        compose.setContent {
            WorkoutTrackerTheme {
                ActivityLogScreen(state = AppState(activity = both), onStateChange = { true }, onEmptyWorkoutFinished = {}, onOpenWorkout = { _, _ -> }, onOpenRoute = { _, _ -> }, todayKey = today)
            }
        }
        click("activity_choice_$GymActivityId")
        compose.onNodeWithTag("activity_route_start").assertIsDisplayed()
        compose.onNodeWithTag("gym_plan_a").assertIsDisplayed()
        // With a day open, the editor has the screen to itself.
        click("gym_plan_a")
        compose.onNodeWithTag("activity_route_start").assertDoesNotExist()
    }

    /**
     * A recording has the screen to itself: no tiles, no calendar. Back closes its page onto the
     * Activity screen, which works as ever and offers no second recording: the recorded activity's
     * card leads back to the page instead, as the app's banner does.
     */
    @Test
    fun aRecordingHasTheScreenToItselfUntilBackClosesItsPage() {
        shadowOf(RuntimeEnvironment.getApplication().packageManager).setSystemFeature(PackageManager.FEATURE_LOCATION_GPS, true)
        val recorder = RouteRecorder.of(RuntimeEnvironment.getApplication())
        recorder.clear()
        recorder.start(CyclingActivityId, started)
        recorder.pause(started + 60_000)
        val page = RecordingPage()
        try {
            var back: OnBackPressedDispatcher? = null
            compose.setContent {
                back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
                WorkoutTrackerTheme {
                    ActivityLogScreen(state = AppState(activity = configuration), onStateChange = { true }, onEmptyWorkoutFinished = {}, onOpenWorkout = { _, _ -> }, onOpenRoute = { _, _ -> }, todayKey = today, recordingPage = page)
                }
            }
            compose.onNodeWithTag("activity_route_panel").assertIsDisplayed()
            compose.onNodeWithTag("activity_standard_choices").assertDoesNotExist()
            compose.onNodeWithTag("activity_history").assertDoesNotExist()

            compose.runOnUiThread { requireNotNull(back).onBackPressed() }
            compose.waitForIdle()
            compose.onNodeWithTag("activity_route_panel").assertDoesNotExist()
            // Where Start recording stood, the same card now leads back; the ride can still be logged plainly.
            click("activity_choice_$CyclingActivityId")
            compose.onNodeWithTag("activity_route_start").assertDoesNotExist()
            compose.onNodeWithTag("activity_route_back").assertIsDisplayed().assertTextContains("Go back to the recording").assertTextContains("Paused")
            compose.onNodeWithTag("activity_save").assertIsDisplayed()

            click("activity_route_back")
            compose.onNodeWithTag("activity_route_panel").assertIsDisplayed()
            assertEquals(true, page.open)
        } finally {
            recorder.clear()
        }
    }

    @Test
    @Config(qualifiers = "de-w580dp-h742dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun germanRecordingActionsFitOnOneBookPage() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_LOCATION_GPS, true)
        val recorder = RouteRecorder.of(app)
        var scale by mutableStateOf(1.3f)
        recorder.clear()
        try {
            compose.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                    WorkoutTrackerTheme {
                        MomentumWindow(WindowFold(vertical = true, start = 290, end = 290, separating = true)) {
                            ActivityLogScreen(
                                state = AppState(activity = configuration),
                                onStateChange = { true },
                                onEmptyWorkoutFinished = {}, onOpenWorkout = { _, _ -> },
                                onOpenRoute = { _, _ -> },
                                todayKey = today,
                            )
                        }
                    }
                }
            }
            click("activity_choice_$CyclingActivityId")
            for (font in listOf(1.3f, 2f)) {
                scale = font
                compose.assertWordsFit("Aufzeichnung starten")
                compose.assertWordsFit("Strecke, Zeit, Geschwindigkeit und der Weg auf einer Karte")
            }
            compose.runOnIdle { recorder.start(CyclingActivityId, System.currentTimeMillis()) }
            for (font in listOf(2f, 1.3f)) {
                scale = font
                compose.onNodeWithTag("activity_route_cancel").assertIsDisplayed()
                val start = bounds("activity_route_start_now")
                val countdown = bounds("activity_route_countdown")
                assertTrue("Start now $start must fit inside $countdown", start.bottom <= countdown.bottom)
                compose.assertWordsFit("Abbrechen")
                compose.assertWordsFit("Jetzt starten")
                compose.assertWordsFit("Pausieren")
            }
        } finally {
            recorder.clear()
        }
    }

    @Test
    @Config(qualifiers = "en-w282dp-h1100dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun whenTheCountdownEndsALateTapOnStartNowCannotPauseTheRide() {
        val recorder = RouteRecorder.of(RuntimeEnvironment.getApplication())
        recorder.clear()
        try {
            val now = System.currentTimeMillis()
            recorder.start(CyclingActivityId, now, delayMillis = 60_000L)
            recorder.take(LocationFix(48.7758, 9.1829, 3f, now))
            compose.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                    WorkoutTrackerTheme {
                        ActivityLogScreen(state = AppState(activity = configuration), onStateChange = { true }, onEmptyWorkoutFinished = {}, onOpenWorkout = { _, _ -> }, onOpenRoute = { _, _ -> }, todayKey = today)
                    }
                }
            }

            // On a pinned book page “Cycling · GPS found” wraps where “Recording Cycling” fits.
            val start = bounds("activity_route_start_now")
            compose.runOnIdle { recorder.startNow() }
            val pause = compose.onNodeWithTag("activity_route_pause")
                .assertIsEnabled()
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            assertTrue("Start now $start must stay clear of Pause $pause", start.bottom <= pause.top)
        } finally {
            recorder.clear()
        }
    }

    /** Without a route there is no page to open. The entry says why, whichever activity is chosen after it. */
    @Test
    fun aRecordingThatFoundNoGpsStaysOnItsDayAndSaysWhy() {
        val recorder = RouteRecorder.of(RuntimeEnvironment.getApplication())
        recorder.clear()
        recorder.start(CyclingActivityId, started)
        recorder.pause(started + 12 * 60_000)
        var state by mutableStateOf(AppState(activity = configuration))
        var opened: String? = null
        try {
            compose.setContent {
                WorkoutTrackerTheme {
                    ActivityLogScreen(state = state, onStateChange = { state = it; true }, onEmptyWorkoutFinished = {}, onOpenWorkout = { _, _ -> }, onOpenRoute = { id, _ -> opened = id }, todayKey = today)
                }
            }
            click("activity_route_finish")
            assertNull(opened)
            assertEquals(1, state.activityEntries.size)
            compose.onNodeWithText("12 min · Saved without a route: the phone found no GPS.").assertIsDisplayed()
            click("activity_choice_$GymActivityId")
            compose.onNodeWithText("12 min · Saved without a route: the phone found no GPS.").assertExists()
        } finally {
            recorder.clear()
        }
    }

    @Test
    fun aRecordedRideShowsHowFarAndHowLongInTheDaysList() {
        val state = (recordRoute(AppState(activity = configuration), recording, today) as RecordActivityResult.Success).state
        compose.setContent {
            WorkoutTrackerTheme {
                ActivityLogScreen(state = state, onStateChange = { true }, onEmptyWorkoutFinished = {}, onOpenWorkout = { _, _ -> }, onOpenRoute = { _, _ -> }, todayKey = today)
            }
        }
        compose.onNodeWithText("2.00 km · 8:00", substring = true).assertIsDisplayed()
    }

    /** Set to miles, Activity shows every route in them, one recorded before the choice too: a route is stored as points. */
    @Test
    fun aRouteReadsInMilesOnceActivityIsSetToThem() {
        val state = (recordRoute(AppState(activity = configuration), recording, today) as RecordActivityResult.Success).state
        val inMiles = state.copy(activity = requireNotNull(state.activity).applyingEdits(listOf(ActivityEdit.SetDistanceUnit(DistanceUnit.Miles)), LocalDate.parse(today)))
        assertEquals(state.activityEntries, inMiles.activityEntries)
        compose.setContent {
            WorkoutTrackerTheme {
                ActivityLogScreen(state = inMiles, onStateChange = { true }, onEmptyWorkoutFinished = {}, onOpenWorkout = { _, _ -> }, onOpenRoute = { _, _ -> }, todayKey = today)
            }
        }
        compose.onNodeWithText("1.24 mi · 8:00", substring = true).assertIsDisplayed()
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).assertIsDisplayed().getUnclippedBoundsInRoot()

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }
}
