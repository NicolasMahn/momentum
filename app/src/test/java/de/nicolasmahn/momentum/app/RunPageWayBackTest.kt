package de.nicolasmahn.momentum.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import de.nicolasmahn.momentum.core.time.currentDateKey
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.ActivityTrackerRef
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ActivityEntry
import de.nicolasmahn.momentum.domain.activity.JoggingActivityId
import de.nicolasmahn.momentum.domain.activity.route.straightRoute
import de.nicolasmahn.momentum.domain.activity.withActivity
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A run leads on to the other runs, but not where Back leads already. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2400dp-xhdpi")
class RunPageWayBackTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aRunLeadsToItsActivityOnlyWhereItWasNotOpenedFromIt() {
        val run = ActivityEntry("run", JoggingActivityId, "Jogging", currentDateKey(), 1, route = straightRoute(5.0, 330))
        compose.setContent {
            WorkoutTrackerTheme {
                MomentumApp(
                    state = AppState(activityEntries = listOf(run)).withActivity(),
                    onStateChange = { true },
                    onActivitySave = ActivitySaveNotExpected,
                    featureVisibility = FeatureVisibilitySettings(disabledFeatures = emptySet()),
                )
            }
        }

        click("home_statistics")
        click("statistics_open_${ActivityTrackerRef.type.value}_${ActivityTrackerRef.id}")
        click("statistics_open_activity_$JoggingActivityId")
        click("statistics_open_recording_run")
        compose.onNodeWithTag("route_page").assertExists()
        compose.onNodeWithTag("route_open_activity").assertDoesNotExist()
        repeat(4) { click("top_back") }

        click("home_log_activity")
        click("activity_open_route_run")
        click("route_open_activity")
        compose.onNodeWithTag("statistics_page_one_activity").assertExists()
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }
}
