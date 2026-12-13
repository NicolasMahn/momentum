package de.nicolasmahn.momentum.gallery

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextReplacement
import de.nicolasmahn.momentum.app.AppDestination
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SetupAndPageSpecimensTest {
    @get:Rule
    val compose = createComposeRule()

    private val specimens = viewSpecimens(AppDestination.SettingsPage).associateBy { it.name }
    private var shown by mutableStateOf<GallerySpecimen?>(null)

    private fun show(name: String) {
        shown = specimens.getValue(name)
        compose.waitForIdle()
    }

    @Test
    fun eachSpecimenOpensWhereItsNameSays() {
        compose.setContent { WorkoutTrackerTheme { shown?.let { specimen -> key(specimen.name) { specimen.content() } } } }

        show("MeasurementSetup")
        compose.onNodeWithTag("measurement_setup_name").assertTextContains("Measurement")
        compose.onNodeWithTag("measurement_setup_create").assertIsEnabled()
        compose.onNodeWithTag("measurement_setup_name").performTextReplacement("")
        compose.onNodeWithTag("measurement_setup_create").assertIsNotEnabled()
        compose.onNodeWithTag("measurement_setup_name").performTextReplacement("Example")
        compose.onNodeWithTag("measurement_setup_unit").assertExists()
        compose.onNodeWithTag("measurement_setup_create").assertIsEnabled()

        show("MadeMeasurementSettingsPage, Look")
        compose.onNodeWithTag("measurement_settings_tab_look").assertIsSelected()
        compose.onNodeWithTag("measurement_settings_name").assertExists()
        compose.onNodeWithTag("measurement_settings_unit").assertDoesNotExist()

        show("MadeMeasurementSettingsPage, Unit")
        compose.onNodeWithTag("measurement_settings_tab_unit").assertIsSelected().assertTextEquals("Unit")
        compose.onNodeWithTag("measurement_settings_unit").assertTextContains("cm")
        compose.onNodeWithTag("measurement_settings_step").assertDoesNotExist()
        compose.onNodeWithTag("measurement_settings_unit_note").assertExists()

        show("MeasurementUnitPart, a measurement's Unit part")
        compose.onNodeWithTag("gallery_measurement_unit").assertTextContains("cm")
        compose.onNodeWithTag("gallery_measurement_step").assertDoesNotExist()
        compose.onNodeWithTag("gallery_measurement_unit_note").assertExists()

        show("MadeMeasurementSettingsPage, Reminders")
        compose.onNodeWithTag("measurement_settings_tab_reminders").assertIsSelected()
        compose.onNodeWithTag("measurement_settings_reminder_time_after_wake").assertIsSelected()
        compose.onNodeWithTag("measurement_settings_reminder_test").assertIsEnabled()

        show("MadeMeasurementSettingsPage, Reminders, hidden")
        compose.onNodeWithTag("measurement_settings_tab_reminders").assertIsSelected()
        compose.onNodeWithTag("measurement_settings_reminder_test").assertIsNotEnabled()

        show("MadeMeasurementSettingsPage, Streak")
        compose.onNodeWithTag("measurement_settings_tab_streak").assertIsSelected()
        compose.onNodeWithTag("measurement_settings_rewards").assertIsOn()

        show("MadeMeasurementSettingsPage, Weight, Unit")
        compose.onNodeWithTag("measurement_settings_tab_unit").assertIsSelected().assertTextEquals("Unit")
        compose.onNodeWithTag("measurement_settings_unit").assertTextContains("kg")
        compose.onNodeWithTag("measurement_settings_step").assertDoesNotExist()
        compose.onNodeWithTag("measurement_settings_unit_note").assertExists()
        compose.onNodeWithTag("measurement_settings_delete").assertIsEnabled()

        // Weight's Streak part is a made view's: it counts and shows its seven tokens and six days in the steppers every
        // daily bank has, with the line that says the days still count within a week.
        show("MadeMeasurementSettingsPage, Weight, Streak")
        compose.onNodeWithTag("measurement_settings_rewards").assertIsOn()
        compose.onNodeWithTag("measurement_settings_max_passes_value").assertTextEquals("7")
        compose.onNodeWithTag("measurement_settings_every_kept_days_value").assertTextEquals("6 kept days")
        compose.onNodeWithTag("measurement_settings_earn_note").assertExists()
        compose.onNodeWithTag("measurement_settings_away_due").assertExists()

        show("ChecklistSetup")
        compose.onNodeWithTag("checklist_setup_name").assertExists()
        compose.onNodeWithTag("checklist_setup_item_0_0").assertExists()
        compose.onNodeWithTag("checklist_setup_create").assertIsNotEnabled()
        compose.onNodeWithTag("measurement_settings_rewards").assertDoesNotExist()
    }

    /** The page as it was made: its reminder is off and it is outside the streak. */
    @Test
    fun thePageOnLookIsAMeasurementAsItWasMade() {
        compose.setContent { WorkoutTrackerTheme { shown?.let { specimen -> key(specimen.name) { specimen.content() } } } }
        show("MadeMeasurementSettingsPage, Look")
        compose.onNodeWithTag("measurement_settings_save").assertIsNotEnabled()
        compose.onNodeWithTag("measurement_settings_delete").assertIsEnabled()
        compose.onNodeWithTag("measurement_settings_reminder").assertDoesNotExist()
        compose.onNodeWithTag("measurement_settings_rewards").assertDoesNotExist()
        compose.onNodeWithTag("measurement_settings_tab_reminders").assertIsEnabled()
    }
}
