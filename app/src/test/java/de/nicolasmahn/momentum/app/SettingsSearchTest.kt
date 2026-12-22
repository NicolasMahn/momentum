package de.nicolasmahn.momentum.app

import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.newInstallationActivity
import de.nicolasmahn.momentum.domain.care.testCareChecklist
import de.nicolasmahn.momentum.domain.checklist.ChecklistTarget
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.measurement.testMadeMeasurement
import de.nicolasmahn.momentum.domain.questions.testMadeQuestions
import de.nicolasmahn.momentum.domain.questions.testQuestion
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.substance.StayAwayPlan
import de.nicolasmahn.momentum.domain.substance.SubstanceEdit
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.domain.substance.applyEdit
import de.nicolasmahn.momentum.domain.time.testMadeTime
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class SettingsSearchTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val query get() = compose.onNodeWithTag("settings_query")
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val mood = testMadeMeasurement(label = "Mood", unit = "", step = "1")
    private val care = testCareChecklist()
    private val sleep = testMadeQuestions()
    private val piano = testMadeTime()
    private val state = AppState(
        checklists = listOf(care),
        questions = listOf(sleep),
        time = listOf(piano),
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

    private fun openSearch(
        app: AppState = state,
        visibility: FeatureVisibilitySettings = FeatureVisibilitySettings(),
    ): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            WorkoutTrackerTheme {
                MomentumApp(state = app, featureVisibility = visibility, onStateChange = { true }, onActivitySave = ActivitySaveNotExpected)
            }
        }
        click("home_settings")
        click("settings_search")
        return restoration
    }

    @Test
    fun openingAMatchKeepsTheFilterAndBackClosesItBeforeLeavingSettings() {
        val restoration = openSearch()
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

    @Test
    fun colorListsAllSixTrackersAndOpensThePickerEvenWhereTheDefaultTabIsDifferent() {
        openSearch(
            app = state.copy(substances = SubstanceSettings(), checklists = listOf(care.copy(items = emptyList()))),
            visibility = FeatureVisibilitySettings(hiddenTime = setOf(piano.id)),
        )
        val colour = context.getString(R.string.checklist_editor_hue)
        query.performTextReplacement("color")
        compose.onAllNodesWithText(colour, useUnmergedTree = true).assertCountEquals(6)
        compose.onNodeWithTag("settings_no_results").assertDoesNotExist()
        compose.onNodeWithTag("settings_new").assertDoesNotExist()
        compose.onNodeWithTag("settings_feature_activity").assertDoesNotExist()
        query.performTextReplacement("icon color")
        compose.onAllNodesWithText(colour, useUnmergedTree = true).assertCountEquals(6)
        click("settings_group_activity")
        compose.onNodeWithTag("feature_settings_tab_look").assertIsSelected()
        compose.onNodeWithTag("feature_settings_hue_green").assertIsDisplayed()
        click("top_back")
        query.assertTextContains("icon color")
        click("settings_group_checklist_${care.id}")
        compose.onNodeWithTag("checklist_editor_tab_look").assertIsSelected()
        click("top_back")
        click("settings_group_substances")
        compose.onNodeWithTag("substance_settings_tab_look").assertIsSelected()
        click("top_back")
        query.performTextReplacement("timer color")
        compose.onNodeWithTag("settings_group_time_${piano.id}").assertTextContains(colour)
        query.performTextReplacement("piano colro")
        compose.onNodeWithTag("settings_group_activity").assertDoesNotExist()
        click("settings_group_time_${piano.id}")
        compose.onNodeWithTag("time_settings_tab_look").assertIsSelected()
        click("top_back")
        query.performTextReplacement("navy")
        click("settings_group_questions_${sleep.id}")
        compose.onNodeWithTag("questions_settings_hue_navy").assertIsSelected().assertIsDisplayed()
    }

    @Test
    fun moreColorExpandsThePalette() {
        openSearch()
        query.performTextReplacement("more color")
        compose.onNodeWithTag("settings_group_activity").assertTextContains("More colours")
        click("settings_group_activity")
        compose.onNodeWithTag("feature_settings_hue_berry").assertExists()
    }

    @Test
    fun daysAWeekOpensTheRegularWeekUnlessTheQueryAsksAboutHolidays() {
        openSearch()
        query.performTextReplacement("days a week")
        click("settings_group_activity")
        compose.onNodeWithTag("feature_settings_tab_week").assertIsSelected()
        click("top_back")
        query.performTextReplacement("days a week on holiday")
        click("settings_group_activity")
        compose.onNodeWithTag("feature_settings_tab_streak").assertIsSelected()
    }

    @Test
    fun weeklyOnlyChecklistsHaveNoOnlyLogMissesControl() {
        val weekly = care.copy(items = care.items.map { it.copy(target = ChecklistTarget.PerWeek(2)) })
        openSearch(state.copy(checklists = listOf(weekly)))
        for (text in listOf("advanced", "only log misses")) {
            query.performTextReplacement(text)
            compose.onNodeWithTag("settings_group_checklist_${care.id}").assertDoesNotExist()
        }
    }

    @Test
    fun anActiveLoggingSwitchStaysFindableAfterUntrackingTheLastSubstance() {
        val day = LocalDate.parse("2026-12-20")
        val logging = state.substances.applyEdit(SubstanceEdit.SetStreak(true), day)
            .applyEdit(SubstanceEdit.Track("coffee", false), day)
        openSearch(state.copy(substances = logging))
        query.performTextReplacement(context.getString(R.string.substance_settings_only_uses))
        compose.onNodeWithTag("settings_group_substances").assertDoesNotExist()
        val label = context.getString(R.string.substance_count_logging)
        query.performTextReplacement(label)
        click("settings_group_substances")
        compose.onNodeWithText(label).assertIsDisplayed()
    }

    @Test
    fun aWeeklySubstanceGoalOnlyOffersTheWeeklyStreakSwitchEvenWhilePaused() {
        val day = LocalDate.parse("2026-12-20")
        val weekly = state.substances.applyEdit(SubstanceEdit.SetWeeklyGoal("coffee", StayAwayPlan(1)), day)
            .applyEdit(SubstanceEdit.SetStreak(false), day)
        openSearch(state.copy(substances = weekly))
        query.performTextReplacement("daily logging")
        compose.onNodeWithTag("settings_group_substances").assertDoesNotExist()
        query.performTextReplacement(context.getString(R.string.substance_settings_only_uses))
        compose.onNodeWithTag("settings_group_substances").assertDoesNotExist()

        val label = context.getString(R.string.substance_count_goals)
        query.performTextReplacement(label)
        compose.onNodeWithTag("settings_feature_substances_note", useUnmergedTree = true).assertTextEquals(label)
        click("settings_group_substances")
        compose.onNodeWithTag("substance_settings_tab_streak").assertIsSelected()
        compose.onNodeWithText(label).assertIsDisplayed()
    }

    @Test
    fun iconsListsTheEditableControlsBeforeTheLibraryLicenceAndBothCanOpen() {
        openSearch()
        query.performTextReplacement("icons")
        val icon = context.getString(R.string.checklist_editor_icon)
        val licenses = context.getString(R.string.about_licenses_title)
        compose.onAllNodes(hasText(icon) or hasText(licenses)).onFirst().assertTextContains(icon)
        compose.onNodeWithText(licenses).performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("license_component").assertExists()
        click("top_back")
        query.assertTextContains("icons")
        click("settings_group_time_${piano.id}")
        compose.onNodeWithTag("time_settings_tab_look").assertIsSelected()
    }

    @Test
    fun matchesOpenTheirTabAndRespectTheDraftAndTheRestoredSelection() {
        val restore = openSearch()
        query.performTextReplacement("trned mood")
        click("settings_group_measurement_${mood.id}")
        compose.onNodeWithTag("measurement_settings_tab_unit").assertIsSelected()
        compose.onNodeWithTag("measurement_settings_unit").performTextReplacement("pts")
        click("measurement_settings_tab_streak")
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("measurement_settings_tab_streak").assertIsSelected()
        click("top_back")
        click("measurement_settings_discard_dialog_stay")
        click("measurement_settings_tab_unit")
        compose.onNodeWithTag("measurement_settings_unit").assertTextContains("pts")
        click("top_back")
        click("measurement_settings_discard_dialog_confirm")
        query.assertTextContains("trned mood")
        query.performTextReplacement("tokens mood")
        click("settings_group_measurement_${mood.id}")
        compose.onNodeWithTag("measurement_settings_tab_streak").assertIsSelected()
        click("top_back")
        query.performTextReplacement("piano weekly goal")
        click("settings_group_time_${piano.id}")
        compose.onNodeWithTag("time_settings_tab_goal").assertIsSelected()
    }

    @Test
    fun userEnteredNamesLeadToTheSectionThatOwnsThem() {
        openSearch()
        query.performTextReplacement("brush teeth")
        click("settings_group_checklist_${care.id}")
        compose.onNodeWithTag("checklist_editor_tab_items").assertIsSelected()
        click("top_back")
        query.performTextReplacement("rested")
        click("settings_group_questions_${sleep.id}")
        compose.onNodeWithTag("questions_settings_tab_questions").assertIsSelected()
        click("top_back")
        query.performTextReplacement("coffee")
        click("settings_group_substances")
        compose.onNodeWithTag("substance_settings_tab_substances").assertIsSelected()
        click("top_back")
        query.performTextReplacement("running club")
        click("settings_group_activity")
        compose.onNodeWithTag("feature_settings_activity_club_name").assertTextContains("Running club")
    }

    @Test
    fun sportResultsOpenOnlyTheChosenSportAndSkipRemovedOnes() {
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LOCATION_GPS, true)
        val activity = requireNotNull(state.activity)
        val restoration = openSearch(state.copy(activity = activity.copy(
            activities = activity.activities + ListedActivity("bike", "Cycling", ViewIcon.Bicycle),
        )))
        query.performTextReplacement("gps")
        val gps = context.getString(R.string.activity_settings_route)
        compose.onNodeWithText("Running club · $gps").assertExists()
        compose.onNodeWithText("Swimming · $gps").assertDoesNotExist()
        compose.onNodeWithText("Cycling · $gps").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("feature_settings_activity_bike_route").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        query.assertTextContains("gps")
        query.performTextReplacement("cycling icon")
        click("settings_group_activity")
        compose.onNodeWithTag("feature_settings_activity_bike_icons_more").assertExists()
        click("feature_settings_up")
        click("feature_settings_activity_club")
        compose.onNodeWithTag("feature_settings_activity_club_name").assertExists()
        compose.onNodeWithTag("feature_settings_activity_club_icons_more").assertDoesNotExist()
    }

    @Test
    fun namedContentRevealsTheCorrectDisclosureWithoutOpeningTheKeyboard() {
        val sleepWithHelp = testMadeQuestions(questions = listOf(
            testQuestion(),
            testQuestion(id = "qn_energy", text = "How is your energy?", help = "Think about the afternoon"),
        ))
        openSearch(state.copy(questions = listOf(sleepWithHelp)))
        query.performTextReplacement("afternoon")
        click("settings_group_questions_${sleepWithHelp.id}")
        compose.onNodeWithTag("questions_settings_question_qn_energy_help").assertIsDisplayed().assertIsNotFocused()
        compose.onNodeWithTag("questions_settings_question_qn_rest_help").assertDoesNotExist()
        click("top_back")
        query.performTextReplacement("only log misses")
        click("settings_group_checklist_${care.id}")
        compose.onNodeWithTag("checklist_editor_exceptions_only_note").assertIsDisplayed()
    }

    @Test
    fun appControlsAndNestedLinksCanBeFoundWithoutPerformingTheAction() {
        val restore = openSearch()
        query.performTextReplacement("tidy up")
        compose.onNodeWithTag("settings_open_backups").assertDoesNotExist()
        query.performTextReplacement("back up now")
        compose.onNodeWithTag("settings_open_backups").assertDoesNotExist()
        query.performTextReplacement("choose backup folder")
        compose.onNodeWithTag("settings_open_backups").assertTextContains("Choose backup folder")
        query.performTextReplacement("restroe")
        click("settings_open_backups")
        compose.onNodeWithTag("backup_restore").assertExists()
        compose.onNodeWithTag("backup_confirm_restore").assertDoesNotExist()
        click("top_back")
        query.performTextReplacement("bedtme")
        click("settings_open_sleep")
        compose.onNodeWithTag("settings_bedtime_fixed").assertExists()
        click("top_back")
        query.performTextReplacement("nudges")
        click("settings_open_reminders")
        compose.onNodeWithTag("settings_mo_check_in").assertExists()
        click("top_back")
        query.performTextReplacement("Deutsch")
        compose.onNodeWithTag("settings_language").assertExists()
        query.performTextReplacement("privacy")
        click("about_privacy")
        compose.onNodeWithTag("legal_paragraph_0").assertExists()
        restore.emulateSavedInstanceStateRestore()
        click("top_back")
        query.assertTextContains("privacy")
        query.performTextReplacement("add timer")
        click("settings_time_new")
        compose.onNodeWithTag("time_setup_goal").assertExists()
        click("top_back")
        query.assertTextContains("add timer")
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun aGermanTypoFindsTheGermanControlAndKeepsThePersonalTitle() {
        openSearch()
        query.performTextReplacement("Frabe Mood")
        compose.onNodeWithTag("settings_group_measurement_${mood.id}").assertTextContains("Mood").assertTextContains("Farbe")
        compose.onNodeWithTag("settings_group_activity").assertDoesNotExist()
        query.performTextReplacement("weckziet")
        compose.onNodeWithTag("settings_open_sleep").assertTextContains("Weckzeit")
        query.performTextReplacement("Woche")
        click("settings_group_activity")
        compose.onNodeWithTag("feature_settings_tab_week").assertIsSelected()
    }
}
