package de.nicolasmahn.momentum.app

import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.time.currentHabitDate
import de.nicolasmahn.momentum.domain.LoggedViewKind
import de.nicolasmahn.momentum.domain.LoggedViewRef
import de.nicolasmahn.momentum.domain.SubstancesTrackerRef
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.domain.settings.NewInstallationVisibility
import de.nicolasmahn.momentum.domain.settings.ViewRef
import de.nicolasmahn.momentum.domain.substance.SubstanceGoal
import de.nicolasmahn.momentum.domain.trackerRef
import de.nicolasmahn.momentum.domain.trackerStatisticsContributions
import de.nicolasmahn.momentum.feature.settings.Example
import de.nicolasmahn.momentum.persistence.FeatureVisibilitySettingsCodec
import de.nicolasmahn.momentum.persistence.PreferencesFeatureVisibilityRepository
import de.nicolasmahn.momentum.persistence.PreferencesTrackerRepository
import de.nicolasmahn.momentum.reminder.ReminderRescheduleReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
    fun anUntouchedActivityNameFollowsTheLanguageOfSetup() =
        assertCreatedActivityName(saved = "Activity", expected = "Aktivität")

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
            scrollAndClick("new_activity_details")
            scrollAndClick("new_activity_logs_duration")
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
            assertTrue(saved.logsDuration)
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
                node.config.getOrElse(SemanticsProperties.TestTag) { "" }.startsWith("substance_settings_staying_away_sub_")
            }
            compose.onAllNodes(stayingAway)[1].performScrollTo().performClick()
            scrollAndClick("substance_settings_goal_staying_away")
            scenario.recreate()
            compose.waitForIdle()
            click("new_substances_details_done")
            compose.onNodeWithTag("new_substances_own_0").performTextReplacement("")
            click("new_substances_create")

            val saved = PreferencesTrackerRepository(context).load().substances
            assertEquals("Soda", saved.own.single().label)
            assertEquals(setOf(saved.own.single().id), saved.stayingAway.current)
            assertEquals(SubstanceGoal.StayingAway, saved.goalOn(currentHabitDate()))
        }
    }

    @Test
    fun lookingAtTheRunningExampleDoesNotChangeStartingFromScratch() {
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
    fun theRunningExampleCanBeEditedBeforeConfirmation() {
        ActivityScenario.launch(MainActivity::class.java).use {
            scrollAndClick("example_Sam")
            compose.onNodeWithTag("settings_feature_activity").assertIsOn()
            scrollAndClick("settings_group_activity")
            compose.onNodeWithTag("feature_settings_tab_activities").assertIsSelected()
            compose.onNodeWithText(context.getString(R.string.activity_settings_add_routine)).assertExists()
            click("top_back")
            assertTrue(requireNotNull(PreferencesTrackerRepository(context).load().activity).activities.isEmpty())
            click("example_create")
            val view = requireNotNull(PreferencesTrackerRepository(context).load().activity)
            assertEquals(ViewIcon.Running, view.activities.single().icon)
            assertEquals(3, view.week.current.chosen.size)
            compose.onNodeWithTag("home_log_activity").assertExists()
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
            compose.onNodeWithTag("time_settings_tab_goal").assertIsSelected()
            click("time_settings_tab_look")
            compose.onNodeWithTag("time_settings_name").performTextReplacement("Books")
            click("time_settings_save")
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
            assertEquals(1, saved.checklists.size)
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
