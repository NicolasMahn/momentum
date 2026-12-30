package de.nicolasmahn.momentum.app

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.time.currentHabitDate
import de.nicolasmahn.momentum.domain.activity.OtherActivityIcon
import de.nicolasmahn.momentum.domain.LoggedViewKind
import de.nicolasmahn.momentum.domain.LoggedViewRef
import de.nicolasmahn.momentum.domain.SubstancesTrackerRef
import de.nicolasmahn.momentum.domain.checklist.ChecklistTarget
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.domain.settings.NewInstallationVisibility
import de.nicolasmahn.momentum.domain.settings.ViewRef
import de.nicolasmahn.momentum.domain.substance.SubstanceGoal
import de.nicolasmahn.momentum.domain.trackerRef
import de.nicolasmahn.momentum.domain.trackerStatisticsContributions
import de.nicolasmahn.momentum.feature.settings.Example
import de.nicolasmahn.momentum.persistence.FeatureVisibilitySettingsCodec
import de.nicolasmahn.momentum.persistence.FirstStartLocal
import de.nicolasmahn.momentum.persistence.PreferencesFeatureVisibilityRepository
import de.nicolasmahn.momentum.persistence.PreferencesTrackerRepository
import de.nicolasmahn.momentum.reminder.ReminderRescheduleReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

/** Real activity on empty storage, including a broadcast that initializes storage before launch. */
@RunWith(RobolectricTestRunner::class)
class NewInstallationStartTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun allowNotifications() = phoneAllowsNotifications(true)

    private fun phoneAllowsNotifications(allowed: Boolean) {
        shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(allowed)
        // As Android 14 leaves a new installation, whatever the person answers.
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
    }

    @Test
    fun anExampleAsksForNotificationsBeforeHomeAndNothingElse() {
        phoneAllowsNotifications(false)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            click("example_Jonas")
            click("example_create")
            compose.onNodeWithTag("home_settings").assertDoesNotExist()
            compose.onNodeWithTag("notification_ask").assertExists()

            phoneAllowsNotifications(true)
            returnToApp(scenario)
            compose.onNodeWithTag("home_settings").assertExists()
            assertTrue(shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.isNotEmpty())
        }
    }

    @Test
    fun theQuestionBeforeHomeOutlivesAClosedAppAndNotNowEndsIt() {
        phoneAllowsNotifications(false)
        ActivityScenario.launch(MainActivity::class.java).use {
            click("start_scratch")
            scrollAndClick("settings_time_new")
            click("time_setup_create")
            click("setup_home")
            compose.onNodeWithTag("notification_ask").assertExists()
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            click("notification_ask_later")
            compose.onNodeWithTag("home_settings").assertExists()
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithTag("home_settings").assertExists()
        }
    }

    @Test
    fun anInstallationPastItsSetupIsNotAsked() {
        phoneAllowsNotifications(false)
        FirstStartLocal(context).answer()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithTag("home_settings").assertExists()
        }
    }

    @Test
    fun dismissingThePhonesDialogLeadsHome() {
        phoneAllowsNotifications(false)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            click("example_Jonas")
            click("example_create")
            click("notification_ask_allow")
            scenario.onActivity { activity ->
                val asked = requireNotNull(shadowOf(activity).lastRequestedPermission)
                // The phone's dialog is itself the first activity started.
                shadowOf(activity).nextStartedActivityForResult
                activity.activityResultRegistry.dispatchResult(asked.requestCode, false)
                assertNull(shadowOf(activity).nextStartedActivityForResult)
            }
            compose.waitForIdle()
            compose.onNodeWithTag("home_settings").assertExists()
        }
    }

    private fun returnToApp(scenario: ActivityScenario<MainActivity>) {
        scenario.moveToState(Lifecycle.State.STARTED)
        scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
    }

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
            compose.onNodeWithTag("example_Jonas").assertExists()
            compose.onNodeWithTag("start_restore").assertExists()
            compose.onNodeWithTag("new_tracker_choices").assertDoesNotExist()
            click("start_scratch")
            compose.onNodeWithTag("settings_checklist_new").assertExists()
            compose.onNodeWithTag("settings_activity_new").assertExists()
            compose.onNodeWithTag("settings_substances_new").assertExists()
            compose.onNodeWithTag("settings_schedule_new").assertDoesNotExist()
            click("settings_checklist_new")
            compose.onNodeWithTag("checklist_setup_name").performTextReplacement("Morning")
            compose.onNodeWithTag("checklist_setup_item_0_0").performTextReplacement("Stretch")
            compose.onNodeWithTag("checklist_setup_item_0_1").assertExists()
            click("checklist_setup_create")
            compose.onNodeWithText("Morning").assertExists()
            compose.onNodeWithText("Stretch").assertDoesNotExist()
            click("setup_home")
            compose.onNodeWithTag("home_settings").assertExists()
            compose.onNodeWithText("Morning").performClick()
            compose.onNodeWithText("Stretch").assertExists()
            click("top_back")
            compose.onNodeWithTag("home_log_activity").assertDoesNotExist()
            click("home_statistics")
            compose.onNodeWithTag("statistics_screen").assertExists()
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithTag("example_Jonas").assertDoesNotExist()
            click("home_settings")
            click("settings_new")
            compose.onNodeWithTag("example_Jonas").assertDoesNotExist()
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
            click("start_scratch")
            click("settings_checklist_new")
            compose.onNodeWithTag("checklist_setup_name").performTextReplacement("Morning")
            scenario.recreate()
            compose.waitForIdle()
            compose.onNodeWithText("Morning").assertExists()
            click("top_back")
            click("checklist_setup_discard_dialog_confirm")
            compose.onNodeWithTag("new_tracker_choices").assertExists()
            click("top_back")
            click("start_restore")
            compose.waitForIdle()
            compose.onNodeWithTag("backup_restore").assertExists()
            click("top_back")
            compose.onNodeWithTag("example_Jonas").assertExists()
        }
    }

    @Test
    fun creatingActivityKeepsASavedCustomNameEvenWhenTheListWasEmpty() =
        assertCreatedActivityName(saved = "Training", expected = "Training")

    @Test
    @Config(qualifiers = "de")
    fun theFormerNameOfTheViewIsNotKeptWhenItIsSetUp() =
        assertCreatedActivityName(saved = "Activity", expected = "Sport")

    private fun assertCreatedActivityName(saved: String, expected: String) {
        val repository = PreferencesTrackerRepository(context)
        val state = repository.load()
        assertTrue(repository.save(state.copy(activity = requireNotNull(state.activity).copy(label = saved))))
        ActivityScenario.launch(MainActivity::class.java).use {
            click("start_scratch")
            scrollAndClick("settings_activity_new")
            scrollAndClick("new_activity_Running")
            click("new_activity_create")
            val created = requireNotNull(repository.load().activity)
            assertEquals(ViewIcon.Running, created.activities.single().icon)
            assertEquals(expected, created.label)
        }
    }

    /** A run can be recorded right after setup: GPS recording is chosen where the activity is, not on a later detour through Settings. */
    @Test
    fun gpsRecordingChosenWhileSettingUpIsSavedWithTheActivity() {
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LOCATION_GPS, true)
        ActivityScenario.launch(MainActivity::class.java).use {
            click("start_scratch")
            scrollAndClick("settings_activity_new")
            compose.onNodeWithTag("new_activity_Running_route").assertDoesNotExist()
            scrollAndClick("new_activity_Running")
            compose.onNodeWithTag("new_activity_Running_route").assertIsOff()
            scrollAndClick("new_activity_Running_route")
            compose.onNodeWithTag("new_activity_Running_route").assertIsOn()
            click("new_activity_create")
            assertTrue(requireNotNull(PreferencesTrackerRepository(context).load().activity).activities.single().recordsRoute)
        }
    }

    @Test
    fun backFromTheSavedSelectionOpensHomeWithTheNewActivity() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            click("start_scratch")
            compose.onNodeWithTag("settings_activity_new").performScrollTo().performClick()
            compose.waitForIdle()
            click("new_activity_Running")
            click("new_activity_create")
            compose.onNodeWithTag("new_activity_create").assertDoesNotExist()
            compose.onNodeWithTag("settings_group_activity").assertExists()
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithTag("home_log_activity").assertExists()
            click("home_settings")
            compose.onNodeWithTag("settings_group_activity").assertExists()
            click("settings_new")
            compose.onNodeWithTag("settings_activity_new").assertDoesNotExist()
        }
    }

    @Test
    fun enterAndTheAddButtonOnlySelectTheTypedActivityUntilExplicitCreation() {
        ActivityScenario.launch(MainActivity::class.java).use {
            click("start_scratch")
            scrollAndClick("settings_activity_new")
            scrollAndClick("new_activity_Dumbbell")
            val field = compose.onNodeWithTag("new_activity_own_0")
            field.performScrollTo().performClick().performTextReplacement("Test")
            field.performImeAction()
            compose.waitForIdle()
            compose.onNodeWithText("Test").assertIsOn()
            compose.onNodeWithTag("new_activity_Dumbbell").assertIsOn()
            compose.onNodeWithTag("new_activity_own_1").assertDoesNotExist()
            field.performTextReplacement("  tESt ")
            compose.onNodeWithTag("new_activity_add").assertIsNotEnabled()
            field.performTextReplacement("Swimming")
            compose.onNodeWithTag("new_activity_create").assertDoesNotExist()
            scrollAndClick("new_activity_own_icon")
            scrollAndClick("new_activity_own_icon_swimming")
            click("new_activity_add")
            compose.onNodeWithText("Swimming").assertIsOn()
            assertTrue(requireNotNull(PreferencesTrackerRepository(context).load().activity).activities.isEmpty())
            click("new_activity_create")
            val activities = requireNotNull(PreferencesTrackerRepository(context).load().activity).activities
            assertEquals(listOf(context.getString(R.string.builtin_gym), "Test", "Swimming"), activities.map { it.label })
            assertEquals(ViewIcon.Swimming, activities.last().icon)
        }
    }

    @Test
    fun aSportAddedInSetupCanBeRemovedAndItsNameUsedAgain() {
        ActivityScenario.launch(MainActivity::class.java).use {
            click("start_scratch")
            scrollAndClick("settings_activity_new")
            scrollAndClick("new_activity_Running")
            compose.onNodeWithTag("new_activity_Running_remove").assertDoesNotExist()
            compose.onNodeWithTag("new_activity_own_0").performTextReplacement("Swimming")
            click("new_activity_add")
            ownSport("_logs_duration").performScrollTo().performClick()
            repeat(2) { ownSport("_remove").performScrollTo().performClick() }
            compose.onNodeWithText("Swimming").assertDoesNotExist()

            compose.onNodeWithTag("new_activity_own_0").performTextReplacement("Swimming")
            click("new_activity_add")
            compose.onNodeWithText("Swimming").assertIsOn()
            ownSport("_logs_duration").assertIsOff()
            click("new_activity_create")
            val activities = requireNotNull(PreferencesTrackerRepository(context).load().activity).activities
            assertEquals(listOf(context.getString(R.string.builtin_jogging), "Swimming"), activities.map { it.label })
        }
    }

    @Test
    fun aSportAddedToAnExampleCanBeRemovedWhenTheExampleIsOpenedAgain() {
        ActivityScenario.launch(MainActivity::class.java).use {
            scrollAndClick("example_Sam")
            scrollAndClick("settings_group_activity")
            compose.onNodeWithTag("new_activity_own_0").performTextReplacement("Swimming")
            click("new_activity_add")
            click("new_activity_create")
            scrollAndClick("settings_group_activity")
            compose.onNodeWithTag("new_activity_Dumbbell_remove").assertDoesNotExist()
            repeat(2) { scrollAndClick("new_activity_${OtherActivityIcon.name}_remove") }
            compose.onNodeWithText("Swimming").assertDoesNotExist()
            click("new_activity_create")
            click("example_create")
            val view = requireNotNull(PreferencesTrackerRepository(context).load().activity)
            assertEquals(ViewIcon.Dumbbell, view.activities.single().icon)
        }
    }

    @Test
    fun aCustomActivityKeepsItsIconInTheShortPickerWhenEditing() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            click("start_scratch")
            scrollAndClick("settings_activity_new")
            compose.onNodeWithTag("new_activity_own_0").performTextReplacement("Doubles")
            scrollAndClick("new_activity_own_icon")
            compose.onNodeWithTag("new_activity_own_icon_bolt").assertIsSelected()
            compose.onNodeWithTag("new_activity_own_icon_tennis").assertDoesNotExist()
            scrollAndClick("new_activity_own_icons_more")
            scrollAndClick("new_activity_own_icon_tennis")
            compose.onNodeWithTag("new_activity_own_icons_more").assertDoesNotExist()
            click("new_activity_add")
            compose.onNode(hasContentDescription(context.getString(R.string.builtin_activity_action, "Doubles", context.getString(R.string.builtin_activity_details)))).performScrollTo().performClick()
            detail("_icon").performScrollTo().performClick()
            scenario.recreate()
            compose.waitForIdle()
            detail("_icon_tennis").assertIsSelected()
            detail("_icon_basketball").assertDoesNotExist()
            detail("_icon_swimming").performScrollTo().performClick()
            detail("_icons_more").assertDoesNotExist()
            click("new_activity_done")
            click("new_activity_create")
            val activity = requireNotNull(PreferencesTrackerRepository(context).load().activity).activities.single()
            assertEquals("Doubles", activity.label)
            assertEquals(ViewIcon.Swimming, activity.icon)
        }
    }

    @Test
    fun aSelectedGymOffersARoutineDirectlyAndAnExampleKeepsItAsADraft() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val repository = PreferencesTrackerRepository(context)
            val before = repository.load()
            click("example_Jonas")
            scrollAndClick("settings_new")
            scrollAndClick("settings_activity_new")
            compose.onNodeWithTag("new_activity_Dumbbell_routine").assertDoesNotExist()
            scrollAndClick("new_activity_Dumbbell")
            compose.onNodeWithTag("new_activity_Running_routine").assertDoesNotExist()
            scrollAndClick("new_activity_Dumbbell_routine")
            compose.onNodeWithText(context.getString(R.string.activity_settings_exercise_name))
                .performTextReplacement("Pull-ups")
            click("new_activity_done")
            click("new_activity_done")
            compose.onNodeWithTag("new_activity_Dumbbell_routine")
                .assert(hasContentDescription(context.getString(R.string.activity_settings_routine), substring = true))
            click("new_activity_create")
            compose.onNodeWithTag("settings_feature_activity").assertIsOn()
            assertEquals(before, repository.load())
            assertEquals(NewInstallationVisibility, PreferencesFeatureVisibilityRepository(context).load())
            click("example_back")
            scrollAndClick("example_Mara")
            compose.onNodeWithTag("settings_feature_activity").assertDoesNotExist()
            click("example_back")
            click("example_Jonas")
            scenario.recreate()
            compose.waitForIdle()
            compose.onNodeWithTag("settings_feature_activity").assertIsOn()
            click("example_create")
            compose.onNodeWithTag("home_log_activity").assertExists()
            val activity = requireNotNull(repository.load().activity).activities.single()
            assertEquals("Pull-ups", activity.routine?.retainedDays?.single()?.retainedExercises?.single()?.label)
        }
    }

    @Test
    fun aRoutineAndIconBelongOnlyToTheChosenActivityAndSurviveRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            click("start_scratch")
            scrollAndClick("settings_activity_new")
            scrollAndClick("new_activity_Dumbbell")
            scrollAndClick("new_activity_Running")
            compose.onNodeWithTag("new_activity_Dumbbell_details")
                .assert(hasContentDescription(context.getString(R.string.builtin_gym), substring = true))
            scrollAndClick("new_activity_Dumbbell_details")
            detail("_icon").performScrollTo().performClick()
            detail("_icon_swimming").performScrollTo().performClick()
            detail("_add_routine").performScrollTo().performClick()
            scenario.recreate()
            compose.waitForIdle()
            click("top_back")
            click("top_back")
            compose.onNodeWithTag("new_activity_create").assertIsNotEnabled()
            scrollAndClick("new_activity_Dumbbell_details")
            detail("_day_", contains = true).performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.activity_settings_exercise_name))
                .performTextReplacement("Pull-ups")
            compose.onNodeWithTag("new_activity_done").assertTextEquals(context.getString(R.string.setup_back_to_activity))
            click("new_activity_done")
            compose.onNodeWithTag("new_activity_done").assertTextEquals(context.getString(R.string.setup_details_done))
            click("new_activity_done")
            click("new_activity_create")
            val activities = requireNotNull(PreferencesTrackerRepository(context).load().activity).activities
            assertEquals(listOf(ViewIcon.Swimming, ViewIcon.Running), activities.map { it.icon })
            assertEquals("Pull-ups", activities.first().routine?.retainedDays?.single()?.retainedExercises?.single()?.label)
            assertTrue(activities.last().routine == null)
        }
    }

    @Test
    fun aRoutineRemovedBeforeCreationLeavesNoDaysOrPlaceholderExercises() {
        ActivityScenario.launch(MainActivity::class.java).use {
            click("start_scratch")
            scrollAndClick("settings_activity_new")
            scrollAndClick("new_activity_Dumbbell")
            scrollAndClick("new_activity_Dumbbell_details")
            repeat(2) {
                detail("_add_routine").performScrollTo().performClick()
                compose.onNodeWithText(context.getString(R.string.activity_settings_day_lettered, "A")).assertExists()
                click("new_activity_done")
                repeat(2) { detail("_remove_routine").performScrollTo().performClick() }
            }
            click("new_activity_done")
            click("new_activity_create")
            val view = requireNotNull(PreferencesTrackerRepository(context).load().activity)
            assertTrue(view.activities.single().routine == null)
        }
    }

    @Test
    fun uncheckingAnUnfinishedRoutineKeepsItForReselectionAndLeavesItOutOfTheSave() {
        ActivityScenario.launch(MainActivity::class.java).use {
            click("start_scratch")
            scrollAndClick("settings_activity_new")
            scrollAndClick("new_activity_Dumbbell")
            scrollAndClick("new_activity_Running")
            scrollAndClick("new_activity_Dumbbell_details")
            detail("_add_routine").performScrollTo().performClick()
            click("top_back")
            click("top_back")
            scrollAndClick("new_activity_Dumbbell")
            scrollAndClick("new_activity_Dumbbell")
            compose.onNodeWithTag("new_activity_create").assertIsNotEnabled()
            scrollAndClick("new_activity_Dumbbell")
            click("new_activity_create")
            val view = requireNotNull(PreferencesTrackerRepository(context).load().activity)
            assertEquals(ViewIcon.Running, view.activities.single().icon)
        }
    }

    @Test
    fun eachFirstStartChoiceHasAnExampleOrAnExplicitReasonToSkipIt() {
        ActivityScenario.launch(MainActivity::class.java).use {
            for (friend in Example.entries) compose.onNodeWithTag("example_${friend.name}").assertExists()
            click("start_scratch")
            val picker = compose.onAllNodes(hasAnyAncestor(hasTestTag("new_tracker_choices")) and hasClickAction())
                .fetchSemanticsNodes().map { it.config[SemanticsProperties.TestTag] }
            val empty = PreferencesTrackerRepository(context).load()
            val covered = Example.entries.flatMap { example ->
                val preview = empty.previewExample(example.views(context::getString))
                buildList {
                    addAll(preview.state.trackerStatisticsContributions(preview.visibility).map { it.ref.type })
                    if (preview.visibility.isVisible(DashboardFeature.Activity) && preview.state.activity?.activities?.isNotEmpty() == true) {
                        add(ViewRef.Feature(DashboardFeature.Activity).trackerRef.type)
                    }
                }
            }.toSet()
            // Substances are a personal choice.
            val expected = covered + SubstancesTrackerRef.type
            // Catch a kind missing from both the examples and the picker.
            val builtIns = buildSet {
                add(ViewRef.Checklist("new").trackerRef.type)
                LoggedViewKind.entries.forEach { add(LoggedViewRef(it, "new").trackerRef.type) }
                (DashboardFeature.entries - DashboardFeature.Statistics).forEach { add(ViewRef.Feature(it).trackerRef.type) }
            }
            assertTrue("Missing from first start and examples: ${builtIns - expected}", expected.containsAll(builtIns))
            assertEquals(
                "Review first start and Mo's examples when adding or removing a tracker. Document intentional omissions here.",
                expected.map { "settings_${it.value}_new" }.sorted(),
                picker.sorted(),
            )
        }
    }

    @Test
    fun onlySelectedActivitiesCanBeInTheSavedWeek() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            click("start_scratch")
            scrollAndClick("settings_activity_new")
            scrollAndClick("new_activity_Dumbbell")
            scrollAndClick("new_activity_Running")
            scrollAndClick("new_activity_details_items")
            scrollAndClick("new_activity_week_plan_1")
            compose.onNodeWithText(context.getString(R.string.builtin_jogging)).performClick()
            scrollAndClick("new_activity_week_plan_3")
            compose.onNodeWithText(context.getString(R.string.builtin_gym)).performClick()
            scenario.recreate()
            compose.waitForIdle()
            click("new_activity_details_done")
            scrollAndClick("new_activity_Dumbbell")
            click("new_activity_create")

            val saved = requireNotNull(PreferencesTrackerRepository(context).load().activity)
            val jog = saved.activities.single()
            assertEquals(ViewIcon.Running, jog.icon)
            assertEquals(listOf(jog.id, null, null), saved.week.on(currentHabitDate()).days.map { it.activityId })
        }
    }

    @Test
    fun activityDetailsApplyToTheTrackerAndLeaveTheSelectionAlone() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            click("start_scratch")
            scrollAndClick("settings_activity_new")
            scrollAndClick("new_activity_Dumbbell")
            scrollAndClick("new_activity_Dumbbell_logs_duration")
            scrollAndClick("new_activity_details")
            compose.onNodeWithTag("new_activity_Dumbbell_logs_duration").assertDoesNotExist()
            scrollAndClick("new_activity_tab_streak")
            scrollAndClick("new_activity_rewards")
            scenario.recreate()
            compose.waitForIdle()
            click("top_back")
            compose.onNodeWithTag("new_activity_Dumbbell").assertIsOn()
            scrollAndClick("new_activity_details_items")
            compose.onNodeWithTag("new_activity_week_note").assertDoesNotExist()
            click("new_activity_details_done")
            click("new_activity_create")

            val saved = requireNotNull(PreferencesTrackerRepository(context).load().activity)
            assertEquals(ViewIcon.Dumbbell, saved.activities.single().icon)
            assertTrue(saved.logsDurationFor(saved.activities.single()))
            assertFalse(saved.logsDuration)
            assertFalse(saved.rewards.takesPartOn(currentHabitDate()))
        }
    }

    @Test
    fun anOwnSubstancesStanceStaysWithTheRowThroughRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            click("start_scratch")
            scrollAndClick("settings_substances_new")
            compose.onNodeWithTag("new_substances_own_0").performTextReplacement("Tea")
            compose.onNodeWithTag("new_substances_own_1").performTextReplacement("Soda")
            scrollAndClick("new_substances_details")
            scrollAndClick("new_substances_tab_streak")
            val stayingAway = SemanticsMatcher("Stay away from an own substance") { node ->
                node.config.getOrElse(SemanticsProperties.TestTag) { "" }.startsWith("substance_settings_goal_sub_")
            }
            val row = compose.onAllNodes(stayingAway)[1]
            val id = row.fetchSemanticsNode().config[SemanticsProperties.TestTag].removePrefix("substance_settings_goal_")
            row.performScrollTo().performClick()
            compose.onNodeWithTag("substance_settings_goal_${id}_content").performScrollTo()
            compose.onNodeWithTag("substance_settings_count_${id}_2").performScrollTo().assertIsDisplayed().performClick()
            compose.onNodeWithTag("substance_settings_count_${id}_2").assertIsSelected()
            scrollAndClick("substance_settings_day_${id}_7")
            compose.onNodeWithTag("substance_settings_day_${id}_7").assertIsSelected()
            scenario.recreate()
            compose.waitForIdle()
            compose.onNodeWithTag("substance_settings_day_${id}_7").assertIsSelected()
            click("new_substances_details_done")
            compose.onNodeWithTag("new_substances_own_0").performTextReplacement("")
            click("new_substances_create")

            val saved = PreferencesTrackerRepository(context).load().substances
            assertEquals("Soda", saved.own.single().label)
            assertEquals(id, saved.own.single().id)
            assertEquals(setOf(saved.own.single().id), saved.stayingAway.current)
            assertEquals(2, saved.stayAwayTarget(id)?.daysPerWeek)
            assertEquals(setOf(java.time.DayOfWeek.SUNDAY), saved.stayAwayTarget(id)?.fixed)
            assertEquals(SubstanceGoal.StayingAway, saved.goalOn(currentHabitDate()))
        }
    }

    @Test
    fun lookingAtTheGymExampleDoesNotChangeStartingFromScratch() {
        ActivityScenario.launch(MainActivity::class.java).use {
            scrollAndClick("example_Sam")
            compose.onNodeWithTag("start_scratch").assertDoesNotExist()
            click("example_back")
            compose.onNodeWithTag("example_Sam").assertExists()
            click("start_scratch")
            scrollAndClick("settings_activity_new")
            compose.onNodeWithTag("new_activity_create").assertIsNotEnabled()
        }
    }

    @Test
    fun theStrengthPlanCanBeEditedWithoutGivingJoggingARoutine() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scrollAndClick("example_Sam")
            compose.onNodeWithTag("settings_feature_activity").assertIsOn()
            scrollAndClick("settings_group_activity")
            compose.onNodeWithTag("new_activity_Dumbbell").assertIsOn()
            compose.onNodeWithTag("new_activity_Running").assertIsOff()
            scrollAndClick("new_activity_Running")
            scrollAndClick("new_activity_Running_logs_duration")
            scrollAndClick("new_activity_Dumbbell_routine")
            compose.onNodeWithText(context.getString(R.string.activity_settings_day_lettered, "B")).assertExists()
            compose.onNodeWithText(context.getString(R.string.activity_settings_day_lettered, "A")).performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.example_bench_press)).performTextReplacement("Bench")
            scenario.recreate()
            compose.waitForIdle()
            compose.onNodeWithText("Bench").assertExists()
            click("new_activity_done")
            click("new_activity_done")
            scrollAndClick("new_activity_details_items")
            scrollAndClick("new_activity_week_plan_1")
            compose.onNodeWithText(context.getString(R.string.builtin_jogging)).performClick()
            click("new_activity_details_done")
            click("new_activity_create")
            scrollAndClick("settings_group_activity")
            compose.onNodeWithTag("new_activity_Running_logs_duration").assertIsOn()
            compose.onNodeWithTag("new_activity_Dumbbell_logs_duration").assertIsOff()
            click("top_back")
            assertTrue(requireNotNull(PreferencesTrackerRepository(context).load().activity).activities.isEmpty())
            click("example_create")
            val view = requireNotNull(PreferencesTrackerRepository(context).load().activity)
            val (gym, jog) = view.activities
            assertEquals("Bench", gym.routine?.days?.first()?.exercises?.first()?.label)
            assertFalse(view.logsDurationFor(gym))
            assertTrue(view.logsDurationFor(jog))
            assertTrue(jog.routine == null)
            assertEquals(listOf(jog.id, gym.id, gym.id), view.week.current.days.map { it.activityId })
            compose.onNodeWithTag("home_log_activity").assertExists()
        }
    }

    @Test
    fun deselectingACustomSportInAnExampleKeepsTheOtherSportAndItsPlan() {
        ActivityScenario.launch(MainActivity::class.java).use {
            scrollAndClick("example_Sam")
            scrollAndClick("settings_group_activity")
            compose.onNodeWithTag("new_activity_own_0").performTextReplacement("Swimming")
            scrollAndClick("new_activity_own_icon")
            scrollAndClick("new_activity_own_icon_swimming")
            click("new_activity_add")
            click("new_activity_create")
            scrollAndClick("settings_group_activity")
            compose.onNodeWithText("Swimming").assertIsOn().performScrollTo().performClick()
            click("new_activity_create")
            click("example_create")
            val view = requireNotNull(PreferencesTrackerRepository(context).load().activity)
            val gym = view.activities.single()
            assertEquals(ViewIcon.Dumbbell, gym.icon)
            assertEquals(listOf(gym.id, gym.id, gym.id), view.week.current.days.map { it.activityId })
        }
    }

    @Test
    fun editingTheEveningExampleStartsWithItsItemsAndReturnsFromDetailsToTheSameOverview() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val repository = PreferencesTrackerRepository(context)
            val before = repository.load()
            click("example_Jonas")
            compose.onNodeWithText(context.getString(R.string.example_evening)).performScrollTo().performClick()
            compose.onNodeWithTag("checklist_setup_item_0_0").assertTextContains(context.getString(R.string.example_brush))
                .performTextReplacement("Feed the cat")
            compose.onNodeWithTag("checklist_setup_create").assertTextEquals(context.getString(R.string.examples_apply))
            scrollAndClick("checklist_setup_details_streak")
            scenario.recreate()
            compose.waitForIdle()
            click("top_back")
            compose.onNodeWithTag("checklist_setup_item_0_0").assertTextContains("Feed the cat")
            click("checklist_setup_create")
            assertEquals(before, repository.load())
            compose.onNodeWithText(context.getString(R.string.example_evening)).performScrollTo().performClick()
            compose.onNodeWithTag("checklist_setup_item_0_0").assertTextContains("Feed the cat")
            click("top_back")
            click("example_create")
            assertEquals(listOf("Feed the cat", context.getString(R.string.example_floss)), repository.load().checklists.single().items.map { it.label })
        }
    }

    @Test
    fun reopeningASplitExampleKeepsTheRuleOnTheItemBeingRenamed() {
        ActivityScenario.launch(MainActivity::class.java).use {
            fun openList() = compose.onNodeWithText(context.getString(R.string.example_evening)).performScrollTo().performClick()
            click("example_Jonas")
            openList()
            scrollAndClick("checklist_setup_split")
            compose.onNodeWithTag("checklist_setup_item_0_0").performTextReplacement("Get dressed")
            scrollAndClick("checklist_setup_details_items")
            compose.onAllNodesWithText(context.getString(R.string.checklist_editor_due))[1].performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.checklist_editor_some_days)).performScrollTo().performClick()
            click("checklist_setup_details_done")
            click("checklist_setup_create")
            openList()
            compose.onNodeWithTag("checklist_setup_item_0_0").assertTextContains("Get dressed")
            compose.onNodeWithTag("checklist_setup_item_1_0").assertTextContains(context.getString(R.string.example_brush))
                .performTextReplacement("Brush")
            click("checklist_setup_create")
            click("example_create")

            val saved = PreferencesTrackerRepository(context).load().checklists.single()
            assertEquals(2, saved.checkpoints.size)
            assertEquals(ViewIcon.Toothbrush, saved.icon)
            val brush = saved.items.single { it.label == "Brush" }
            assertTrue(brush.target is ChecklistTarget.Weekdays)
            assertEquals(saved.checkpoints.last().id, brush.checkpoints?.single())
            assertEquals(saved.checkpoints.first().id, saved.items.single { it.label == "Get dressed" }.checkpoints?.single())
        }
    }

    @Test
    fun anExampleOpensTheEditorsImmediatelyAndKeepsChangesLocalUntilConfirmation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val repository = PreferencesTrackerRepository(context)
            val before = repository.load()
            click("example_Jonas")
            compose.onNodeWithTag("start_scratch").assertDoesNotExist()
            compose.onNodeWithTag("settings_open_reminders").assertDoesNotExist()
            compose.onNodeWithTag("settings_search").assertDoesNotExist()
            compose.onNodeWithText(context.getString(R.string.setup_saved)).assertDoesNotExist()
            exampleSwitch(R.string.example_weight).performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.example_reading)).performScrollTo().performClick()
            compose.onNodeWithTag("time_setup_details").assertExists()
            compose.onNodeWithTag("time_setup_name").performTextReplacement("Books")
            click("time_setup_title_icon")
            compose.onNodeWithTag("time_setup_title_icon_book").assertIsSelected()
            click("top_back")
            compose.onNodeWithTag("time_setup_name").assertTextContains("Books")
            click("time_setup_title_icon")
            scrollAndClick("time_setup_title_icon_music")
            compose.onNodeWithTag("time_setup_title_icon_book").assertDoesNotExist()
            scrollAndClick("time_setup_details")
            compose.onNodeWithTag("time_setup_icon_music").assertIsSelected()
            click("time_setup_title_icon")
            scrollAndClick("time_setup_title_icons_more")
            click("top_back")
            compose.onNodeWithTag("time_setup_icon_music").assertIsSelected()
            click("time_setup_title_icon")
            compose.onNodeWithTag("time_setup_title_icon_music").assertIsSelected()
            compose.onNodeWithTag("time_setup_title_icon_tennis").assertDoesNotExist()
            click("top_back")
            click("time_setup_details_done")
            click("time_setup_create")
            compose.onNodeWithText("Books").assertExists()
            assertEquals(before, repository.load())
            scenario.recreate()
            compose.waitForIdle()
            exampleSwitch(R.string.example_weight).assertIsOff()
            scrollAndClick("settings_new")
            scrollAndClick("settings_measurement_new")
            compose.onNodeWithTag("measurement_setup_name").performTextReplacement("Steps")
            compose.onNodeWithTag("measurement_setup_create").assertTextEquals(context.getString(R.string.examples_add))
            click("measurement_setup_create")
            compose.onNodeWithText("Books").assertExists()
            compose.onNodeWithText("Steps").assertExists()
            assertEquals(before, repository.load())
            click("example_create")
            compose.onNodeWithTag("home_settings").assertExists()
            val saved = repository.load()
            assertEquals("Steps", saved.measurements.single().label)
            assertEquals("Books", saved.time.single().label)
            assertEquals(ViewIcon.Music, saved.time.single().icon)
            assertEquals(1, saved.checklists.size)
        }
    }

    @Test
    fun anExampleKeepsAnswerScalesAndAnOptOutWhenReopened() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scrollAndClick("example_Lena")
            fun openQuestions() = compose.onNodeWithText(context.getString(R.string.example_focus)).performScrollTo().performClick()
            openQuestions()
            compose.onNodeWithTag("questions_setup_question_0").assertTextContains(context.getString(R.string.example_study_day))
            compose.onNodeWithTag("questions_setup_question_1").performTextReplacement("Energy?")
            scrollAndClick("questions_setup_details_items")
            compose.onNodeWithTag("questions_setup_question_1_answer_0").performScrollTo().performTextReplacement("Tired")
            scrollAndClick("questions_setup_tab_streak")
            scrollAndClick("questions_setup_rewards")
            click("questions_setup_details_done")
            click("questions_setup_create")
            openQuestions()
            scenario.recreate()
            compose.waitForIdle()
            compose.onNodeWithTag("questions_setup_question_1").assertTextContains("Energy?")
            compose.onNodeWithTag("questions_setup_question_0").performTextReplacement("")
            click("questions_setup_create")
            click("example_create")
            val view = PreferencesTrackerRepository(context).load().questions.single()
            assertEquals("Energy?", view.questions.single().text)
            assertEquals("Tired", view.questions.single().answers.first().label)
            assertFalse(view.rewards?.takesPartOn(currentHabitDate()) == true)
        }
    }

    @Test
    fun editingAnExcludedMeasurementDoesNotSwitchItBackOnAndDeletionStaysInTheExample() {
        ActivityScenario.launch(MainActivity::class.java).use {
            click("example_Jonas")
            exampleSwitch(R.string.example_weight).performScrollTo().performClick()
            fun openWeight() = compose.onNodeWithText(context.getString(R.string.example_weight)).performScrollTo().performClick()
            openWeight()
            compose.onNodeWithTag("measurement_setup_unit").performTextReplacement("lb")
            click("measurement_setup_create")
            exampleSwitch(R.string.example_weight).assertIsOff()
            openWeight()
            compose.onNodeWithTag("measurement_setup_unit").assertTextContains("lb")
            click("measurement_setup_delete")
            click("measurement_setup_delete_confirm")
            compose.onNodeWithText(context.getString(R.string.example_weight)).assertDoesNotExist()
            click("example_create")
            assertTrue(PreferencesTrackerRepository(context).load().measurements.isEmpty())
        }
    }

    @Test
    fun reopeningAddedSubstancesPreservesThePersonalChoicesAndGoal() {
        ActivityScenario.launch(MainActivity::class.java).use {
            click("example_Jonas")
            scrollAndClick("settings_new")
            scrollAndClick("settings_substances_new")
            scrollAndClick("new_substances_coffee")
            compose.onNodeWithTag("new_substances_own_0").performTextReplacement("Tea")
            scrollAndClick("new_substances_details_streak")
            scrollAndClick("substance_settings_goal_coffee")
            scrollAndClick("substance_settings_count_coffee_2")
            scrollAndClick("substance_settings_day_coffee_7")
            click("new_substances_details_done")
            click("new_substances_create")
            scrollAndClick("settings_group_substances")
            compose.onNodeWithTag("new_substances_own_0").assertTextContains("Tea").performTextReplacement("Green tea")
            click("new_substances_create")
            click("example_create")
            val view = PreferencesTrackerRepository(context).load().substances
            assertEquals("Green tea", view.own.single().label)
            assertTrue(view.isStayingAway("coffee"))
            assertEquals(2, view.stayAwayTarget("coffee")?.daysPerWeek)
            assertEquals(setOf(java.time.DayOfWeek.SUNDAY), view.stayAwayTarget("coffee")?.fixed)
            assertEquals(SubstanceGoal.StayingAway, view.goalOn(currentHabitDate()))
        }
    }

    @Test
    fun removingASubstanceFromAReopenedExamplePreservesTheOtherPausedGoal() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            click("example_Jonas")
            scrollAndClick("settings_new")
            scrollAndClick("settings_substances_new")
            scrollAndClick("new_substances_coffee")
            scrollAndClick("new_substances_alcohol")
            scrollAndClick("new_substances_details_streak")
            scrollAndClick("substance_settings_goal_coffee")
            scrollAndClick("substance_settings_count_coffee_3")
            scrollAndClick("substance_settings_goal_alcohol")
            scrollAndClick("substance_settings_count_alcohol_2")
            scrollAndClick("substance_settings_day_alcohol_7")
            scrollAndClick("substance_settings_rewards")
            click("new_substances_details_done")
            click("new_substances_create")
            scrollAndClick("settings_group_substances")
            scrollAndClick("new_substances_coffee")
            scenario.recreate()
            compose.waitForIdle()
            scrollAndClick("new_substances_details_streak")
            compose.onNodeWithTag("substance_settings_rewards").assertIsOff()
            compose.onNodeWithTag("substance_settings_goal_coffee").assertDoesNotExist()
            click("new_substances_details_done")
            click("new_substances_create")
            click("example_create")
            val view = PreferencesTrackerRepository(context).load().substances
            assertEquals(setOf("alcohol"), view.tracked)
            assertEquals(2, view.stayAwayTarget("alcohol")?.daysPerWeek)
            assertEquals(setOf(java.time.DayOfWeek.SUNDAY), view.stayAwayTarget("alcohol")?.fixed)
            assertFalse(view.countsTowardStreakOn(currentHabitDate()))
        }
    }

    @Test
    fun leavingAnExampleByArrowOrSystemBackDoesNotFinishSetup() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val repository = PreferencesTrackerRepository(context)
            val before = repository.load()
            click("example_Jonas")
            exampleSwitch(R.string.example_weight).performScrollTo().performClick()
            click("example_back")
            scrollAndClick("example_Lena")
            compose.onNodeWithText(context.getString(R.string.example_study)).assertExists()
            compose.onNodeWithText(context.getString(R.string.example_weight)).assertDoesNotExist()
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithTag("example_Jonas").assertExists()
            assertEquals(before, repository.load())
            assertEquals(NewInstallationVisibility, PreferencesFeatureVisibilityRepository(context).load())
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithTag("example_Jonas").assertExists()
        }
    }

    private fun exampleSwitch(label: Int) =
        compose.onNode(hasContentDescription(context.getString(R.string.settings_show_feature_on_home, context.getString(label))))

    @Test
    fun openingSettingsWhileSetupIsLeavingShowsAllSettings() {
        ActivityScenario.launch(MainActivity::class.java).use {
            click("start_scratch")
            scrollAndClick("settings_time_new")
            click("time_setup_create")
            compose.mainClock.autoAdvance = false
            try {
                click("setup_home")
                compose.mainClock.advanceTimeBy(96)
                compose.onNodeWithTag("setup_home").assertExists()
                click("home_settings")
            } finally {
                compose.mainClock.autoAdvance = true
            }
            compose.onNodeWithTag("settings_search").assertExists()
            compose.onNodeWithTag("settings_open_reminders").assertExists()
            compose.onNodeWithTag("setup_home").assertDoesNotExist()
        }
    }

    @Test
    fun closingAfterFirstCreationLeavesSetupFinished() {
        ActivityScenario.launch(MainActivity::class.java).use {
            click("start_scratch")
            scrollAndClick("settings_time_new")
            click("time_setup_create")
            compose.onNodeWithTag("setup_home").assertExists()
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithTag("home_settings").assertExists()
            compose.onNodeWithTag("setup_home").assertDoesNotExist()
            assertEquals(1, PreferencesTrackerRepository(context).load().time.size)
        }
    }

    @Test
    fun examplesCreateOnlyTheChosenViewsAndLandOnHome() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            click("example_Jonas")
            compose.onNodeWithTag("start_restore").assertDoesNotExist()
            listOf(R.string.example_evening, R.string.example_weight, R.string.example_reading).forEach {
                exampleSwitch(it).performScrollTo().performClick()
            }
            compose.onNodeWithTag("example_create").assertIsNotEnabled()
            exampleSwitch(R.string.example_evening).performScrollTo().performClick()
            exampleSwitch(R.string.example_reading).performScrollTo().performClick()
            scenario.recreate()
            compose.waitForIdle()
            exampleSwitch(R.string.example_weight).assertIsOff()
            click("example_create")
            compose.waitForIdle()
            compose.onNodeWithTag("home_settings").assertExists()
            compose.onNodeWithText(context.getString(R.string.example_reading)).assertExists()
            compose.onNodeWithText(context.getString(R.string.example_weight)).assertDoesNotExist()
        }
    }

    @Test
    fun backOnTheFriendsListLeavesTheApp() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.waitForIdle()
            compose.onNodeWithTag("start_scratch").assertExists()
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            scenario.onActivity { assertTrue(it.isFinishing) }
        }
    }

    private fun scrollAndClick(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.waitForIdle()
    }

    /** A sport the person added has a random ID, so its row on the setup page is found by how its tag starts. */
    private fun ownSport(suffix: String) =
        compose.onNode(SemanticsMatcher("Own sport $suffix") { node ->
            val tag = node.config.getOrElse(SemanticsProperties.TestTag) { "" }
            tag.startsWith("new_activity_act_") && tag.endsWith(suffix)
        })

    private fun detail(suffix: String, contains: Boolean = false) =
        compose.onNode(SemanticsMatcher("Activity detail $suffix") { node ->
            val tag = node.config.getOrElse(SemanticsProperties.TestTag) { "" }
            tag.startsWith("new_activity_activity_") && if (contains) suffix in tag && !tag.endsWith("_up") else tag.endsWith(suffix)
        })

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }
}
