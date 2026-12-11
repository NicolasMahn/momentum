package de.nicolasmahn.momentum.app

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.domain.settings.NewInstallationVisibility
import de.nicolasmahn.momentum.persistence.FeatureVisibilitySettingsCodec
import de.nicolasmahn.momentum.persistence.PreferencesFeatureVisibilityRepository
import de.nicolasmahn.momentum.reminder.ReminderRescheduleReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Real activity on empty storage, including a broadcast that initializes storage before launch. */
@RunWith(RobolectricTestRunner::class)
class NewInstallationStartTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun aNewInstallationStartsWithNothingOnHome() = assertNewInstallationOnFirstStart()

    @Test
    fun aBroadcastBeforeTheFirstStartLeavesEverythingOffAllTheSame() {
        ReminderRescheduleReceiver().onReceive(context, Intent(Intent.ACTION_TIME_CHANGED))
        assertNewInstallationOnFirstStart()
    }

    private fun assertNewInstallationOnFirstStart() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            val stored = context.getSharedPreferences(PreferencesFeatureVisibilityRepository.PREFERENCES_NAME, Context.MODE_PRIVATE)
                .getString(PreferencesFeatureVisibilityRepository.SETTINGS_KEY, null)

            assertEquals(NewInstallationVisibility, stored?.let(FeatureVisibilitySettingsCodec::decode))
            compose.onNodeWithTag("settings_checklist_new").assertExists()
            compose.onNodeWithTag("settings_activity_new").assertExists()
            compose.onNodeWithTag("settings_substances_new").assertExists()
            compose.onNodeWithTag("settings_schedule_new").assertDoesNotExist()
            click("settings_checklist_new")
            compose.onNodeWithTag("checklist_setup_name").performTextReplacement("Morning")
            compose.onNodeWithTag("checklist_setup_item_0_0").performTextReplacement("Stretch")
            compose.onNodeWithTag("checklist_setup_item_0_1").assertExists()
            click("checklist_setup_create")
            compose.onNodeWithText("Stretch").assertExists()
            click("top_back")
            compose.onNodeWithTag("home_settings").assertExists()
            compose.onNodeWithTag("home_log_activity").assertDoesNotExist()
            click("home_statistics")
            compose.onNodeWithTag("statistics_screen").assertExists()
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithTag("start_examples").assertDoesNotExist()
            click("home_settings")
            click("settings_new")
            compose.onNodeWithTag("start_examples").assertDoesNotExist()
            click("settings_checklist_new")
            click("top_back")
            compose.onNodeWithTag("settings_measurement_new").assertExists()
            click("top_back")
            compose.onNodeWithTag("settings_open_sleep").assertExists()
        }
    }

    @Test
    fun aDraftSurvivesRecreationAndDiscardReturnsToThePicker() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            click("settings_checklist_new")
            compose.onNodeWithTag("checklist_setup_name").performTextReplacement("Morning")
            scenario.recreate()
            compose.waitForIdle()
            compose.onNodeWithText("Morning").assertExists()
            click("top_back")
            click("checklist_setup_discard_dialog_confirm")
            compose.onNodeWithTag("start_restore").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithTag("backup_restore").assertExists()
            click("top_back")
            compose.onNodeWithTag("start_examples").assertExists()
        }
    }

    @Test
    fun creatingActivityEnablesItAndOpensToday() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithTag("settings_activity_new").performScrollTo().performClick()
            compose.waitForIdle()
            click("new_activity_Running")
            click("new_activity_create")
            compose.onNodeWithTag("new_activity_create").assertDoesNotExist()
            click("top_back")
            compose.onNodeWithTag("home_log_activity").assertExists()
            click("home_settings")
            compose.onNodeWithTag("settings_group_activity").assertExists()
            click("settings_new")
            compose.onNodeWithTag("settings_activity_new").assertDoesNotExist()
        }
    }

    @Test
    fun examplesCreateOnlyTheChosenViewsAndLandOnHome() {
        ActivityScenario.launch(MainActivity::class.java).use {
            click("start_examples")
            click("example_Jonas")
            compose.onNodeWithTag("start_restore").assertDoesNotExist()
            compose.onNodeWithTag("example_view_1").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithTag("example_create").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithTag("home_settings").assertExists()
            compose.onNodeWithText(context.getString(de.nicolasmahn.momentum.R.string.example_reading)).assertExists()
            compose.onNodeWithText(context.getString(de.nicolasmahn.momentum.R.string.example_weight)).assertDoesNotExist()
        }
    }

    @Test
    fun backOnThePickerLeavesTheApp() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.waitForIdle()
            compose.onNodeWithTag("start_scratch").assertExists()
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            scenario.onActivity { assertTrue(it.isFinishing) }
        }
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }
}
