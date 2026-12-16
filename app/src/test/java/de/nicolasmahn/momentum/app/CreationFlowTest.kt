package de.nicolasmahn.momentum.app

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.time.currentHabitDate
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.applyingActivityEdits
import de.nicolasmahn.momentum.domain.activity.newInstallationActivity
import de.nicolasmahn.momentum.domain.checklist.ChecklistEdit
import de.nicolasmahn.momentum.domain.checklist.ChecklistTarget
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.addChecklist
import de.nicolasmahn.momentum.domain.checklist.applyingEdits
import de.nicolasmahn.momentum.domain.compatibility.madeMeasurements
import de.nicolasmahn.momentum.domain.measurement.MeasurementConfiguration
import de.nicolasmahn.momentum.domain.measurement.MeasurementEdit
import de.nicolasmahn.momentum.domain.measurement.addMeasurement
import de.nicolasmahn.momentum.domain.measurement.applyingMeasurementEdits
import de.nicolasmahn.momentum.domain.measurement.withWeight
import de.nicolasmahn.momentum.domain.reminder.ReminderSettings
import de.nicolasmahn.momentum.domain.settings.NewInstallationVisibility
import de.nicolasmahn.momentum.feature.settings.Example
import de.nicolasmahn.momentum.feature.settings.ExamplePreview
import de.nicolasmahn.momentum.feature.settings.ViewWrite
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.feature.weight.transcript
import de.nicolasmahn.momentum.persistence.isUntouched
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowAlarmManager
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class CreationFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val today = currentHabitDate()
    private var state by mutableStateOf(AppState().withWeight())

    /** What each press of Create came to, and the ID it was asked under. */
    private var outcomes = ArrayDeque<ViewWrite>()
    private val askedUnder = mutableListOf<String>()

    @Composable
    private fun App() {
        WorkoutTrackerTheme {
            MomentumApp(
                state = state,
                onStateChange = { state = it; true },
                onActivitySave = ActivitySaveNotExpected,
                onChecklistCreate = { starter, edits ->
                    state = state.addChecklist(starter).applyingEdits(starter.id, edits, today)
                    true
                },
                onMeasurementCreate = { starter: MeasurementConfiguration, edits: List<MeasurementEdit> ->
                    askedUnder += starter.id
                    val outcome = outcomes.removeFirstOrNull() ?: ViewWrite.Stored
                    if (outcome != ViewWrite.NotStored) state = state.addMeasurement(starter).applyingMeasurementEdits(starter.id, edits, today)
                    outcome
                },
            )
        }
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun openSetup(choice: String) {
        click("home_settings")
        click("settings_new")
        click(choice)
    }

    private fun line(tag: String): String = compose.transcript().single { it.startsWith("[$tag]") }

    private fun string(id: Int): String = context.getString(id)

    /**
     * A Create taken back leaves nothing: the setup stays open, says it could not save and
     * keeps its ID, and the next press creates the measurement once, under that ID.
     */
    @Test
    fun aCreateTakenBackKeepsTheSetupAndItsIdToTryAgain() {
        outcomes = ArrayDeque(listOf(ViewWrite.NotStored))
        compose.setContent { App() }
        openSetup("settings_measurement_new")
        compose.onNodeWithTag("measurement_setup_name").performTextReplacement("Waist")

        click("measurement_setup_create")
        compose.onNodeWithTag("measurement_setup").assertExists()
        assertEquals("[measurement_setup_error] text=\"${string(R.string.settings_error_view)}\"", line("measurement_setup_error"))
        assertEquals(emptyList<MeasurementConfiguration>(), state.madeMeasurements)

        click("measurement_setup_create")
        assertEquals(2, askedUnder.size)
        assertEquals(askedUnder[0], askedUnder[1])
        assertEquals(askedUnder[0], state.madeMeasurements.single().id)
        compose.onNodeWithTag("measurement_setup").assertDoesNotExist()
    }

    /**
     * A creation stored without the alarm it asked for is made: the setup closes as after any
     * creation, never saying that nothing was made.
     */
    @Test
    fun aCreateStoredWithoutItsAlarmIsMadeAndClosesTheSetup() {
        outcomes = ArrayDeque(listOf(ViewWrite.StoredWithoutAlarm))
        compose.setContent { App() }
        openSetup("settings_measurement_new")
        compose.onNodeWithTag("measurement_setup_name").performTextReplacement("Waist")

        click("measurement_setup_create")

        val made = state.madeMeasurements.single()
        compose.onNodeWithTag("measurement_setup").assertDoesNotExist()
        assertEquals(listOf(made.id), askedUnder)
    }

    @Test
    fun aChecklistCanBeCreatedFromTwoTypedRowsAfterRestoration() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { App() }
        openSetup("settings_checklist_new")
        compose.onNodeWithTag("checklist_setup_name").performTextReplacement("Plants")
        compose.onNodeWithTag("checklist_setup_create").assertIsNotEnabled().performClick()
        compose.waitForIdle()
        assertEquals("[checklist_setup_hint] text=\"${string(R.string.checklist_setup_items_needed)}\"", line("checklist_setup_hint"))
        compose.onNodeWithTag("checklist_setup_item_0_0").performTextReplacement("Water")
        compose.onNodeWithTag("checklist_setup_item_0_1").performTextReplacement("Prune")
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        click("checklist_setup_create")
        assertEquals(listOf("Water", "Prune"), state.checklists.single().items.map { it.label })
    }

    @Test
    fun reopeningAnExampleAfterAnOvernightRuleChangeKeepsEachItemOnceWithItsCurrentRule() {
        val example = Example.Jonas
        val draft = AppState().previewExample(example.views(::string), today.minusDays(1))
        val list = draft.state.checklists.single()
        val target = ChecklistTarget.PerWeek(2)
        val edit = ChecklistEdit.SetItemTarget(list.items.first().id, target)
        state = draft.state.applyingEdits(list.id, listOf(edit), today)
        assertEquals(2, state.checklists.single().items.count { it.id == list.items.first().id })
        fun change(updated: AppState): Boolean {
            state = updated
            return true
        }
        compose.setContent {
            WorkoutTrackerTheme {
                MomentumApp(
                    state = state,
                    featureVisibility = draft.visibility,
                    onStateChange = ::change,
                    onActivitySave = ActivitySaveNotExpected,
                    examplePreview = ExamplePreview(example, state, 3, {}, ::change) { false },
                )
            }
        }
        compose.onNodeWithText(list.label).performClick()
        compose.onNodeWithTag("checklist_setup_item_0_1").assertTextContains(list.items.last().label)
        click("checklist_setup_create")
        val items = state.checklists.single().items
        assertEquals(list.items.map { it.id }, items.map { it.id })
        assertEquals(target, items.first().target)
    }

    @Test
    fun theChecklistRhythmIsEditableBeforeTheFirstSave() {
        compose.setContent { App() }
        openSetup("settings_checklist_new")
        compose.onNodeWithTag("checklist_setup_item_0_0").performTextReplacement("Water")
        click("checklist_setup_details_items")
        click("checklist_editor_rhythm_weekly")
        click("checklist_editor_rhythm_times_3")
        click("checklist_setup_details_done")
        assertTrue(state.checklists.isEmpty())
        click("checklist_setup_create")
        assertEquals(ChecklistTarget.PerWeek(3), state.checklists.single().target)
    }

    @Test
    fun checklistDetailsSurviveSplittingAndReturningFromTheReminderPreview() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { App() }
        openSetup("settings_checklist_new")
        compose.onNodeWithTag("checklist_setup_name").performTextReplacement("Plants")
        compose.onNodeWithTag("checklist_setup_item_0_0").performTextReplacement("Water")
        click("checklist_setup_details")
        click("checklist_setup_tab_streak")
        click("checklist_editor_rewards")
        click("top_back")
        click("checklist_setup_split")
        compose.onNodeWithTag("checklist_setup_item_1_0").performTextReplacement("Prune")
        click("checklist_setup_details")
        click("checklist_setup_tab_reminders")
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        compose.onNodeWithTag("checklist_setup_tab_reminders").assertExists()
        click("checklist_setup_details_done")
        assertTrue(state.checklists.isEmpty())
        click("checklist_setup_create")

        val made = state.checklists.single()
        assertEquals(listOf("Water", "Prune"), made.items.map { it.label })
        assertEquals(made.checkpoints.map { it.id }, made.items.map { it.checkpoints?.single() })
        assertFalse(made.rewards?.takesPartOn(today) == true)
        assertTrue(made.checkpoints.none { it.remind })
    }

    @Test
    fun splittingAfterChoosingBeforeSleepKeepsTheTypedItemInTheEvening() {
        compose.setContent { App() }
        openSetup("settings_checklist_new")
        compose.onNodeWithTag("checklist_setup_item_0_0").performTextReplacement("Brush")
        click("checklist_setup_details")
        click("checklist_setup_tab_reminders")
        compose.onNodeWithText(string(R.string.checklist_editor_time_before_sleep)).performClick()
        click("checklist_setup_details_done")
        click("checklist_setup_split")
        compose.onNodeWithTag("checklist_setup_item_1_0").assertTextContains("Brush")
    }

    @Test
    fun removingMorningKeepsTheEnabledEveningReminderAtItsDisplayedTime() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        compose.setContent { App() }
        openSetup("settings_checklist_new")
        compose.onNodeWithTag("checklist_setup_name").performTextReplacement("Plants")
        click("checklist_setup_split")
        compose.onNodeWithTag("checklist_setup_item_1_0").performTextReplacement("Water")
        click("checklist_setup_details")
        click("checklist_setup_tab_reminders")
        compose.onNodeWithText(string(R.string.checklist_editor_reminder_nothing_due)).assertDoesNotExist()
        compose.onAllNodes(isToggleable())[1].performSemanticsAction(SemanticsActions.OnClick)
        click("checklist_setup_details_done")
        repeat(2) { click("checklist_setup_remove_0") }
        click("checklist_setup_create")
        val kept = state.checklists.single().checkpoints.single()
        assertTrue(kept.remind)
        assertEquals(CheckpointTime.Fixed(LocalTime.of(20, 0)), kept.at)
    }

    private var activitySaves = 0

    private var reminderSettings by mutableStateOf(ReminderSettings())
    private var reminderSaves = 0

    private fun startWithFirstWriteFailing(reminder: Boolean = false): StateRestorationTester {
        state = AppState(activity = newInstallationActivity("Activity"))
        var visibility by mutableStateOf(NewInstallationVisibility)
        var attempts = 0
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            var starting by remember { mutableStateOf(state.isUntouched()) }
            WorkoutTrackerTheme {
                MomentumApp(
                    state = state,
                    onStateChange = { state = it; true },
                    onMeasurementCreate = { starter, edits ->
                        state = state.addMeasurement(starter).applyingMeasurementEdits(starter.id, edits, today)
                        ViewWrite.Stored
                    },
                    onActivitySave = {
                        activitySaves++
                        state = state.applyingActivityEdits(it, today)
                        ViewWrite.Stored
                    },
                    reminderSettings = reminderSettings,
                    onReminderSettingsChange = {
                        reminderSaves++
                        if (reminder && reminderSaves == 1) false else {
                            reminderSettings = it
                            true
                        }
                    },
                    featureVisibility = visibility,
                    onFeatureVisibilityChange = {
                        if (!reminder && ++attempts == 1) false else {
                            visibility = it
                            true
                        }
                    },
                    firstStartOpen = starting,
                    onFirstStartAnswered = { starting = false },
                )
            }
        }
        return restoration
    }

    private fun startRunningActivity() {
        click("start_scratch")
        click("settings_activity_new")
        click("new_activity_Running")
    }

    @Test
    fun retryingJustTheWorkoutTimeKeepsTheReminderOff() {
        startWithFirstWriteFailing(reminder = true)
        startRunningActivity()
        click("new_activity_details_reminders")
        click("settings_workout_time")
        compose.onNodeWithContentDescription("17 hours").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText(string(R.string.settings_ok)).performClick()
        click("new_activity_details_done")
        click("new_activity_create")
        assertEquals(1, reminderSaves)
        compose.onNodeWithTag("new_activity_create").assertTextContains(string(R.string.setup_retry))
        compose.onNodeWithTag("settings_workout_reminder").assertIsOff()
        click("new_activity_create")
        assertEquals(1, activitySaves)
        assertEquals(2, reminderSaves)
        assertEquals(17, reminderSettings.workout.fixedTime.hour)
        assertFalse(reminderSettings.workout.enabled)
        compose.onNodeWithTag("settings_group_activity").assertExists()
    }

    @Test
    fun retryingTheWorkoutReminderOnlySavesThePendingChange() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val restore = startWithFirstWriteFailing(reminder = true)
        startRunningActivity()
        click("new_activity_details_reminders")
        compose.onNodeWithTag("settings_workout_reminder").assertIsOff()
        compose.onNodeWithTag("settings_workout_reminder_test").assertDoesNotExist()
        click("settings_workout_reminder")
        click("new_activity_details_done")
        assertEquals(0, reminderSaves)
        assertEquals(0, activitySaves)
        click("new_activity_create")
        assertEquals(1, reminderSaves)
        assertFalse(reminderSettings.workout.enabled)
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("settings_workout_reminder").assertIsOn()
        click("new_activity_create")
        assertEquals(1, activitySaves)
        assertEquals(2, reminderSaves)
        assertTrue(reminderSettings.workout.enabled)
        compose.onNodeWithTag("settings_group_activity").assertExists()
        click("settings_group_activity")
        compose.onNodeWithTag("feature_settings").assertExists()
        click("top_back")
        compose.onNodeWithTag("setup_home").assertExists()
    }

    @Test
    fun aSubstanceCheckInStaysInTheDraftUntilCreateAndSurvivesAVisibilityFailure() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val restore = startWithFirstWriteFailing()
        click("start_scratch")
        click("settings_substances_new")
        click("new_substances_coffee")
        click("new_substances_details_reminders")
        compose.onNodeWithTag("substance_settings_reminder").assertIsOff()
        compose.onNodeWithTag("substance_settings_reminder_test").assertDoesNotExist()
        click("substance_settings_reminder")
        restore.emulateSavedInstanceStateRestore()
        click("top_back")
        assertFalse(state.substances.checkIn.remind)
        click("new_substances_create")
        assertTrue(state.substances.checkIn.remind)
        assertEquals(0, reminderSaves)
        compose.onNodeWithTag("setup_home").assertDoesNotExist()
        click("new_substances_create")
        click("settings_group_substances")
        compose.onNodeWithTag("substance_settings").assertExists()
    }

    @Test
    fun visibleActivityAndSubstancesKeepTheirColorsInUseEvenWithEmptyLists() {
        state = AppState(activity = newInstallationActivity("Activity"), substances = SubstanceSettings(hue = ViewHue.Orange))
        compose.setContent { App() }
        compose.onNodeWithTag("home_log_activity").assertExists()
        compose.onNodeWithTag("home_substances").assertExists()
        openSetup("settings_measurement_new")
        click("measurement_setup_create")
        assertEquals(ViewHue.Sky, state.measurements.single().hue)
    }

    @Test
    fun creatingFromHomeNamesTheNewEntryAndBackFromItsEditorGoesHome() {
        compose.setContent { App() }
        click("home_new")
        click("settings_measurement_new")
        compose.onNodeWithTag("measurement_setup_name").performTextReplacement("Waist")
        click("measurement_setup_create")
        val homeTile = "home_measurement_${state.madeMeasurements.single().id}"
        compose.onNodeWithTag(homeTile).assertExists()
        compose.onNodeWithText(context.getString(R.string.setup_created, "Waist")).assertExists()
        compose.onNodeWithTag("measurement_value").assertDoesNotExist()
        click("created_edit")
        click("top_back")
        compose.onNodeWithTag(homeTile).assertExists()
        compose.onNodeWithTag("created_edit").assertDoesNotExist()
    }

    @Test
    fun theCreationShortcutEditsTheSavedTrackerAndOnlyShowsOnTheFirstVisit() {
        compose.setContent { App() }
        openSetup("settings_measurement_new")
        click("measurement_setup_create")
        val created = state.madeMeasurements.single()
        click("created_edit")
        compose.onNodeWithTag("measurement_settings_name").performTextReplacement("Waist")
        click("measurement_settings_save")
        assertEquals("Waist", state.madeMeasurements.single().label)
        compose.onNodeWithTag("created_edit").assertDoesNotExist()
        compose.onNodeWithTag("home_measurement_${created.id}").assertTextContains("Waist")
        click("home_measurement_${created.id}")
        compose.onNodeWithTag("measurement_value").assertTextContains("Waist")
        click("top_back")
        compose.onNodeWithTag("created_edit").assertDoesNotExist()
        click("home_settings")
        compose.onNodeWithTag("settings_group_measurement_${created.id}").assertExists()
    }

    @Test
    fun aSavedActivityCanStillBeShownAfterRestartWithoutSavingItAgain() {
        val restoration = startWithFirstWriteFailing()
        startRunningActivity()
        click("new_activity_create")
        assertEquals(1, requireNotNull(state.activity).activities.size)
        restoration.emulateSavedInstanceStateRestore()
        click("new_activity_create")
        assertEquals(1, activitySaves)
        click("setup_home")
        compose.onNodeWithTag("home_log_activity").assertExists()
    }

    @Test
    fun aPartialSaveDuringSetupCanStillBeShownOnHomeFromTheOverview() {
        startWithFirstWriteFailing()
        click("start_scratch")
        click("settings_measurement_new")
        click("measurement_setup_create")
        click("settings_new")
        click("settings_substances_new")
        click("new_substances_coffee")
        click("new_substances_create")
        compose.onNodeWithTag("new_substances_create").assertExists()
        click("top_back")
        click("top_back")
        compose.onNodeWithTag("settings_feature_substances").assertIsOff()
        click("settings_feature_substances")
        click("setup_home")
        compose.onNodeWithTag("home_substances").assertExists()
    }

    @Test
    fun backAfterAVisibilityFailureShowsTheSavedTrackerInTheOverview() {
        startWithFirstWriteFailing()
        click("start_scratch")
        click("settings_substances_new")
        click("new_substances_coffee")
        click("new_substances_create")
        assertEquals(setOf("coffee"), state.substances.tracked)
        compose.onNodeWithTag("new_substances_create").assertExists()
        click("top_back")
        compose.onNodeWithTag("settings_group_substances").assertExists()
        compose.onNodeWithTag("settings_open_reminders").assertDoesNotExist()
        compose.onNodeWithTag("example_Jonas").assertDoesNotExist()
        compose.onNodeWithTag("settings_feature_substances").assertIsOff()
        click("settings_feature_substances")
        click("setup_home")
        compose.onNodeWithTag("home_substances").assertExists()
    }
}
