package de.nicolasmahn.momentum.app

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.newInstallationActivity
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.measurement.testMadeMeasurement
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsSearchTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val mood = testMadeMeasurement(label = "Mood", unit = "", step = "1")
    private val state = AppState(
        measurements = listOf(mood),
        activity = newInstallationActivity("Training").copy(
            activities = listOf(
                ListedActivity("club", "Running club", ViewIcon.Running),
                ListedActivity("pool", "Swimming", ViewIcon.Swimming, removed = true),
            ),
        ),
        substances = SubstanceSettings(tracked = setOf("coffee")),
    )

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun openSearch(): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            WorkoutTrackerTheme {
                MomentumApp(state = state, onStateChange = { true }, onActivitySave = ActivitySaveNotExpected)
            }
        }
        click("home_settings")
        click("settings_search")
        return restoration
    }

    @Test
    fun openingAMatchKeepsTheFilterAndBackClosesItBeforeLeavingSettings() {
        val restoration = openSearch()
        val query = compose.onNodeWithTag("settings_query")
        query.performTextReplacement("  oOD ")
        compose.onNodeWithTag("settings_group_activity").assertDoesNotExist()
        compose.onNodeWithTag("settings_new").assertDoesNotExist()
        click("settings_group_measurement_${mood.id}")
        compose.onNodeWithTag("measurement_settings").assertExists()
        restoration.emulateSavedInstanceStateRestore()
        click("top_back")
        compose.onNodeWithTag("settings_group_measurement_${mood.id}").assertExists()
        compose.onNodeWithTag("settings_group_activity").assertDoesNotExist()

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        query.assertDoesNotExist()
        compose.onNodeWithTag("settings_group_activity").assertExists()

        click("settings_search")
        query.performTextReplacement(context.getString(R.string.settings_backups_title))
        compose.onNodeWithTag("settings_open_backups").assertExists()
        compose.onNodeWithTag("settings_group_measurement_${mood.id}").assertDoesNotExist()
        click("settings_search_clear")
        compose.onNodeWithTag("settings_new").assertExists()
        click("top_back")
        query.assertDoesNotExist()
        compose.onNodeWithTag("settings_group_activity").assertExists()
        click("top_back")
        compose.onNodeWithTag("home_settings").assertExists()
    }

    @Test
    fun matchesShowTheKindOrNameThatWasFoundAndSkipRemovedActivities() {
        openSearch()
        val query = compose.onNodeWithTag("settings_query")
        query.performTextReplacement("swimming")
        compose.onNodeWithTag("settings_no_results").assertExists()
        query.performTextReplacement("club")
        compose.onNodeWithTag("settings_no_results").assertDoesNotExist()
        compose.onNodeWithTag("settings_feature_activity_note", useUnmergedTree = true).assertTextEquals("Running club")
        val coffee = context.getString(R.string.substance_coffee)
        query.performTextReplacement(coffee)
        compose.onNodeWithTag("settings_feature_substances_note", useUnmergedTree = true).assertTextEquals(coffee)
        val measurement = context.getString(R.string.measurement_destination)
        query.performTextReplacement(measurement)
        compose.onNodeWithTag("settings_feature_measurement_${mood.id}_note", useUnmergedTree = true).assertTextEquals(measurement)
    }
}
