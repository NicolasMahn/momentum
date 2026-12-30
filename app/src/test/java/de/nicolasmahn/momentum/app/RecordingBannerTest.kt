package de.nicolasmahn.momentum.app

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.ui.WindowFold
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.CyclingActivityId
import de.nicolasmahn.momentum.domain.activity.testActivityConfiguration
import de.nicolasmahn.momentum.feature.logactivity.route.RouteRecorder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * A recording under way is said under the header of every screen, so one left running is not
 * forgotten: on Home, in Settings, and on the Activity screen once the recording's page is
 * closed. The banner opens that page from wherever it is tapped, and is not on that page itself.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h1600dp-xhdpi")
class RecordingBannerTest {
    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf(AppState(activity = testActivityConfiguration()))
    private val recorder get() = RouteRecorder.of(RuntimeEnvironment.getApplication())
    private var back: OnBackPressedDispatcher? = null

    @Before
    fun aRecordingWaitsPaused() {
        recorder.clear()
        recorder.start(CyclingActivityId, 1_763_366_400_000L)
        recorder.pause(1_763_366_460_000L)
    }

    @After
    fun letGoOfTheRecording() = recorder.clear()

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    @Test
    @Config(qualifiers = "w890dp-h900dp-mdpi")
    fun theRecordingStaysOpenAcrossBookCoverAndTabletop() {
        var size by mutableStateOf(DpSize(890.dp, 626.dp))
        var fold by mutableStateOf<WindowFold?>(WindowFold(vertical = true, start = 425, end = 445, separating = true))
        compose.setContent {
            WorkoutTrackerTheme {
                Box(Modifier.size(size)) {
                    MomentumApp(
                        state = state,
                        windowFold = fold,
                        onStateChange = { state = it; true },
                        onActivitySave = ActivitySaveNotExpected,
                    )
                }
            }
        }
        fun bounds(tag: String) = compose.onNodeWithTag("activity_route_$tag").fetchSemanticsNode().boundsInRoot
        val banner = bounds("banner")
        assertTrue("Recording link crosses the fold at 425 dp: $banner", banner.right <= 425)
        click("home_settings")
        val settingsBanner = bounds("banner")
        assertTrue("Settings link crosses the fold at 425 dp: $settingsBanner", settingsBanner.right <= 425)
        val savedFold = fold
        fold = WindowFold(vertical = true, start = 230, end = 250, separating = true)
        val narrow = bounds("banner")
        assertTrue("Only the right page fits the link: $narrow", narrow.left >= 250 && narrow.width >= 280)
        fold = savedFold
        click("activity_route_banner")
        compose.onNodeWithTag("activity_standard_choices").assertDoesNotExist()
        val bookMap = bounds("map")
        val bookFinish = bounds("finish")
        assertTrue("Map crosses the fold at 425 dp: $bookMap", bookMap.right <= 425)
        assertTrue("Finish should fit on the right page: $bookFinish", bookFinish.left >= 445 && bookFinish.height >= 48)

        fold = null
        size = DpSize(466.dp, 678.dp)
        val coverMap = bounds("map")
        val resume = bounds("pause")
        assertTrue("Resume should follow the map on the cover: $coverMap, $resume", coverMap.bottom <= resume.top)
        size = DpSize(728.dp, 810.dp)
        fold = WindowFold(vertical = false, start = 385, end = 405, separating = true)
        val upperMap = bounds("map")
        val lowerFinish = bounds("finish")
        assertTrue("The whole map should fit above the fold: $upperMap", upperMap.bottom <= 385 && upperMap.height == bookMap.height)
        assertTrue("Finish should fit below the fold: $lowerFinish", lowerFinish.top >= 405 && lowerFinish.height >= 48)
        compose.onNodeWithTag("activity_route_banner").assertDoesNotExist()
        assertTrue(recorder.recording.value?.paused == true)
    }

    private fun show() {
        compose.setContent {
            back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            WorkoutTrackerTheme {
                MomentumApp(state = state, onStateChange = { state = it; true }, onActivitySave = ActivitySaveNotExpected)
            }
        }
    }

    private fun goBack() {
        compose.runOnUiThread { requireNotNull(back).onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun aSetAddedToThePlanStillRecordsAfterVisitingTheRoute() {
        show()
        click("activity_route_banner")
        goBack()
        click("activity_choice_gym")
        click("gym_plan_a")
        click("workout_bench_press_edit_reps")
        click("workout_bench_press_sets_more")
        click("workout_edit_done")
        compose.onNodeWithTag("workout_bench_press_reps_3").performSemanticsAction(SemanticsActions.SetProgress) { it(9f) }
        compose.waitForIdle()
        click("activity_route_banner")
        compose.onNodeWithTag("activity_route_panel").assertIsDisplayed()
        goBack()
        click("workout_exercise_done")
        assertEquals(4, state.sessions.sumOf { it.totalLoggedSets })
    }

    @Test
    fun theBannerStandsOnEveryScreenButTheRecordingsOwnPageAndLeadsThere() {
        show()
        compose.onNodeWithTag("activity_route_banner").assertIsDisplayed().assertTextContains("Go back to the recording: Cycling (paused)")

        // From Home it opens the recording's page, where it stands aside.
        click("activity_route_banner")
        compose.onNodeWithTag("activity_route_panel").assertIsDisplayed()
        compose.onNodeWithTag("activity_route_banner").assertDoesNotExist()

        // Back closes the page onto the Activity screen, where the banner is again.
        goBack()
        compose.onNodeWithTag("activity_route_panel").assertDoesNotExist()
        compose.onNodeWithTag("activity_standard_choices").assertExists()
        compose.onNodeWithTag("activity_route_banner").assertIsDisplayed()

        // And in Settings, from where it leads back as well.
        goBack()
        click("home_settings")
        compose.onNodeWithTag("activity_route_banner").assertIsDisplayed()
        click("activity_route_banner")
        compose.onNodeWithTag("activity_route_panel").assertIsDisplayed()
    }
}
