package de.nicolasmahn.momentum.app

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.CyclingActivityId
import de.nicolasmahn.momentum.domain.activity.testActivityConfiguration
import de.nicolasmahn.momentum.feature.logactivity.route.RouteRecorder
import org.junit.After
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
    fun theBannerStandsOnEveryScreenButTheRecordingsOwnPageAndLeadsThere() {
        compose.setContent {
            back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            WorkoutTrackerTheme {
                MomentumApp(state = state, onStateChange = { state = it; true }, onActivitySave = ActivitySaveNotExpected)
            }
        }
        compose.onNodeWithTag("activity_route_banner").assertIsDisplayed().assertTextContains("Go back to the recording: Cycling (paused)")

        // From Home it opens the recording's page, where it stands aside.
        click("activity_route_banner")
        compose.onNodeWithTag("activity_route_panel").assertIsDisplayed()
        compose.onNodeWithTag("activity_route_banner").assertDoesNotExist()

        // Back closes the page onto the Activity screen, where the banner is again.
        compose.runOnUiThread { requireNotNull(back).onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag("activity_route_panel").assertDoesNotExist()
        compose.onNodeWithTag("activity_standard_choices").assertExists()
        compose.onNodeWithTag("activity_route_banner").assertIsDisplayed()

        // And in Settings, from where it leads back as well.
        compose.runOnUiThread { requireNotNull(back).onBackPressed() }
        compose.waitForIdle()
        click("home_settings")
        compose.onNodeWithTag("activity_route_banner").assertIsDisplayed()
        click("activity_route_banner")
        compose.onNodeWithTag("activity_route_panel").assertIsDisplayed()
    }
}
