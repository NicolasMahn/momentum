package de.nicolasmahn.momentum.gallery

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.app.ExampleDraftScreen
import de.nicolasmahn.momentum.app.MomentumApp
import de.nicolasmahn.momentum.core.ui.MomentumWindow
import de.nicolasmahn.momentum.core.ui.WindowFold
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.mo.TrackerMoPolicy
import de.nicolasmahn.momentum.domain.reminder.ReminderSettings
import de.nicolasmahn.momentum.domain.reminder.ReminderTime
import de.nicolasmahn.momentum.feature.checklist.ChecklistScreen
import de.nicolasmahn.momentum.feature.questions.QuestionHelpDialog
import de.nicolasmahn.momentum.feature.settings.Example
import de.nicolasmahn.momentum.feature.settings.ViewWrite
import de.nicolasmahn.momentum.feature.time.TimeScreen
import de.nicolasmahn.momentum.feature.time.TimeSessionScreen
import de.nicolasmahn.momentum.feature.time.sessionAppearance
import de.nicolasmahn.momentum.feature.time.words
import de.nicolasmahn.momentum.feature.tracker.CheckpointTokens
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** At mdpi the simulated hardware's pixel bounds and the window's dp match. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1192dp-h1350dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AdaptiveLayoutTest {
    @get:Rule val compose = createComposeRule()

    private var size by mutableStateOf(DpSize(466.dp, 678.dp))
    private var fold by mutableStateOf<WindowFold?>(null)

    private fun show(app: Boolean = false, content: @Composable () -> Unit) = StateRestorationTester(compose).also { tester ->
        tester.setContent {
            WorkoutTrackerTheme {
                Box(Modifier.size(size)) {
                    if (app) content() else MomentumWindow(fold, content = content)
                }
            }
        }
    }

    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun bounds(tag: String) = node(tag).fetchSemanticsNode().boundsInRoot

    @Test fun oneChecklistSurvivesFolding() = editChecklist(DemoSecondChecklist, "status_itm_levo")

    @Test fun separateCheckpointsSurviveFolding() = editChecklist(DemoCareChecklist, "morning_toothbrushing")

    private fun showChecklist(current: () -> ChecklistConfiguration) = show {
        val list = current()
        ChecklistScreen(
            state = AppState(checklists = listOf(list)),
            checklist = list,
            todayKey = "2026-12-10",
            daysOff = HolidaySchedule(),
            testTagPrefix = "probe",
            onStateChange = { error("Resizing or restoring a draft must not store it") },
        )
    }

    @Test
    fun restoringAChecklistIgnoresADraftForAnItemThatHasGone() {
        var list = DemoSecondChecklist
        val tester = showChecklist { list }
        node("probe_status_itm_levo").performClick().assertIsOn()
        // The next instance reads the updated configuration from storage.
        list = list.copy(items = list.items.filterNot { it.id == "itm_levo" })
        tester.emulateSavedInstanceStateRestore()
        node("probe_status_itm_levo").assertDoesNotExist()
        node("probe_status_itm_iron").assertIsOff()
    }

    @Test
    fun aCheckpointThatEndedWhileAwayNoLongerGuardsTheDay() {
        var list = DemoCareChecklist
        val tester = showChecklist { list }
        val tick = node("probe_morning_toothbrushing")
        tick.performScrollTo().performClick().assertIsOn()
        list = list.copy(checkpoints = list.checkpoints.map {
            if (it.id == "morning") it.copy(until = LocalDate.parse("2026-12-09")) else it
        })
        tester.emulateSavedInstanceStateRestore()
        tick.assertDoesNotExist()
        node("probe_history_2026-12-09").performScrollTo().performClick().assertIsSelected()
        tick.assertIsOff()
    }

    @Test
    fun checkpointsFitOnTheCoverAndAllFourWeeksStayAboveTheTabletopHinge() {
        // The 626 dp display leaves 514 dp below the bars and screen header.
        size = DpSize(890.dp, 514.dp)
        show {
            ChecklistScreen(
                state = AppState(checklists = listOf(DemoCareChecklist)),
                checklist = DemoCareChecklist,
                todayKey = "2026-12-12",
                daysOff = HolidaySchedule(),
                checkpointTokens = CheckpointTokens(0, emptySet(), emptySet()) { _, _ -> },
                testTagPrefix = "probe",
                onStateChange = { error("Looking at a day cannot store it") },
            )
        }
        assertTrue(bounds("probe_morning_toothbrushing").height >= 48)
        assertTrue(bounds("probe_evening_clean_between_teeth").height >= 48)
        assertTrue(bounds("probe_evening_save").height >= 48)

        size = DpSize(466.dp, 566.dp)
        assertTrue(bounds("probe_evening_save").height >= 48)
        size = DpSize(744.dp, 968.dp)
        assertTrue(bounds("probe_history_2026-12-12").height >= 48)

        size = DpSize(728.dp, 660.dp)
        fold = WindowFold(vertical = false, start = 298, end = 298, separating = true)
        val first = bounds("probe_history_2026-11-16")
        val last = bounds("probe_history_2026-12-12")
        assertTrue(first.top >= 0 && first.height >= 48)
        assertTrue(last.bottom < 298 && last.height >= 48)
        assertTrue(bounds("probe_morning_toothbrushing").top > 298)
    }

    private fun editChecklist(list: ChecklistConfiguration, item: String) {
        val tester = showChecklist { list }
        val day = node("probe_history_2026-12-09")
        val mark = node("probe_$item")
        day.performScrollTo().performClick().assertIsSelected()
        mark.performScrollTo().performClick().assertIsOn()

        size = DpSize(890.dp, 626.dp)
        assertTrue(bounds("probe_history").right < bounds("probe_$item").left)
        fold = WindowFold(vertical = true, start = 390, end = 414, separating = true)
        assertTrue(bounds("probe_history").right < 390)
        assertTrue(bounds("probe_$item").left > 414)
        mark.assertIsOn()

        size = DpSize(744.dp, 1080.dp)
        fold = WindowFold(vertical = false, start = 508, end = 530, separating = true)
        assertTrue(bounds("probe_history").bottom < 508)
        assertTrue(bounds("probe_$item").top > 530)
        fold = null
        tester.emulateSavedInstanceStateRestore()
        mark.performScrollTo().assertIsOn()
        day.assertIsSelected()
        node("probe_history_2026-12-08").performScrollTo().performClick()
        node("probe_discard_stay").performClick()
        day.assertIsSelected()
        mark.assertIsOn()
    }

    private fun showApp(
        state: AppState = AppState(measurements = listOf(DemoWeightMeasurement), time = listOf(DemoReadingTime)),
        onReminderSettingsChange: (ReminderSettings) -> Boolean = { true },
    ): StateRestorationTester {
        return show(app = true) {
            MomentumApp(
                windowFold = fold,
                state = state,
                onReminderSettingsChange = onReminderSettingsChange,
                onStateChange = { error("A change of layout must not store the field") },
                onActivitySave = { ViewWrite.NotStored },
                timeSessions = remember { galleryTimeSessions() },
            )
        }
    }

    private fun checkLabels(text: String, count: Int = 1) {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().forEach {
            it.config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
        }
        assertEquals(text, count, layouts.size)
        layouts.forEach { layout ->
            // The semantics paragraph can span the entire cell. Measure the drawn line itself.
            val lineWidth = layout.getLineRight(0) - layout.getLineLeft(0)
            assertEquals(text, 1, layout.lineCount)
            assertEquals(text, text.length, layout.getLineEnd(0, visibleEnd = true))
            assertTrue(text, lineWidth <= layout.size.width + 1 && !layout.didOverflowHeight && !layout.isLineEllipsized(0))
        }
    }

    @Test
    @Config(qualifiers = "de-w1192dp-h1350dp-mdpi")
    fun aNarrowPageKeepsDatesAndSavedLabelsWholeAtDoubleTextSize() {
        size = DpSize(576.dp, 742.dp)
        fold = WindowFold(vertical = true, start = 288, end = 288, separating = true)
        val today = "2026-12-16"
        val state = demoHistory(today)
        show {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                ChecklistScreen(
                    state = state,
                    checklist = DemoCareChecklist,
                    todayKey = today,
                    daysOff = HolidaySchedule(),
                    testTagPrefix = "probe",
                    onStateChange = { error("Reading a calendar must not change the record") },
                )
            }
        }
        checkLabels("23")
        checkLabels("16")
        checkLabels("20")
        checkLabels("Gespeichert", count = 2)
        fun weekdayHeight(name: String) = compose.onNodeWithContentDescription(name).fetchSemanticsNode().boundsInRoot.height
        assertEquals(weekdayHeight("Freitag"), weekdayHeight("Montag"), 1f)
        assertTrue(bounds("probe_history_2026-12-16").height >= 48)
    }

    @Test
    @Config(qualifiers = "de-w1192dp-h1350dp-mdpi")
    fun aNarrowBookKeepsHomeLabelsAndThePinnedTitleReadable() {
        size = DpSize(580.dp, 742.dp)
        show(app = true) {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1.3f)) {
                AdaptiveSpecimen(AdaptiveExample.Book)
            }
        }
        node("top_back").performClick()
        val pin = bounds("pin_home")
        assertEquals(bounds("home_settings").center.y, pin.center.y, 1f)
        assertEquals(bounds("home_statistics").center.y, pin.center.y, 1f)
        assertTrue(pin.width >= 48 && pin.height >= 48)
        checkLabels("Statistik")
        checkLabels("Einstellungen")
        checkLabels("Substanzen")
        checkLabels("Supplements")
        node("pin_home").assertContentDescriptionEquals("Startseite anheften").performClick()
        node("pin_home").assertContentDescriptionEquals("Startseite lösen")
        assertEquals(pin, bounds("pin_home"))
        node("home_log_activity").performScrollTo().performClick()
        checkLabels("Activity", count = 2)
    }

    @Test
    fun pinningAndClosingTheBookKeepTheSameEditorAndGuard() {
        size = DpSize(890.dp, 626.dp)
        val tester = showApp()
        val weight = node("home_measurement_${DemoWeightMeasurement.id}")
        val field = node("measurement_value")
        fun checkValue() = assertEquals("82,4", field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        weight.performScrollTo().performClick()
        node("pin_home").assertDoesNotExist()
        node("top_back").performClick()
        val pin = node("pin_home").assertContentDescriptionEquals("Pin Home").assertIsNotSelected()
        assertTrue(SemanticsProperties.Text !in pin.fetchSemanticsNode().config)
        pin.performClick()
        weight.performScrollTo().performClick().assertIsSelected()
        pin.assertContentDescriptionEquals("Unpin Home").assertIsSelected()
        field.performScrollTo().performTextReplacement("82,4")
        checkValue()
        size = DpSize(466.dp, 678.dp)
        node("pin_home").assertDoesNotExist()
        weight.assertDoesNotExist()
        checkValue()
        size = DpSize(1080.dp, 744.dp)
        tester.emulateSavedInstanceStateRestore()
        weight.assertIsSelected()
        checkValue()
        node("home_time_${DemoReadingTime.id}").performScrollTo().performClick()
        node("measurement_discard_stay").performClick()
        node("pin_home").performClick()
        node("pin_home").assertDoesNotExist()
        weight.assertDoesNotExist()
        checkValue()
    }

    @Test
    fun stayingWithADraftLeavesThePinnedBackupOfferAvailable() {
        size = DpSize(890.dp, 626.dp)
        val tester = showApp(AppState(
            measurements = listOf(DemoWeightMeasurement.copy(rewards = null, mo = TrackerMoPolicy())),
            measurementLogs = fixtureRecentStartState.measurementLogs.takeLast(3),
        ))
        node("pin_home").performClick()
        node("home_measurement_${DemoWeightMeasurement.id}").performScrollTo().performClick().assertIsSelected()
        node("measurement_value").performScrollTo().performTextReplacement("82,4")
        val setup = node("backup_prompt_setup")
        setup.performScrollTo().performClick()
        node("measurement_discard_stay").performClick()
        node("measurement_value").assertTextContains("82,4")
        setup.performScrollTo().performClick()
        tester.emulateSavedInstanceStateRestore()
        node("measurement_discard_confirm").performClick()
        node("backup_choose_folder").assertExists()
        node("top_back").performClick()
        node("top_back").performClick()
        node("pin_home").assertExists()
        setup.assertDoesNotExist()
    }

    @Test
    fun theExampleDraftFollowsTheFoldWithoutOpeningTheSettingsSidebar() {
        size = DpSize(890.dp, 626.dp)
        fold = WindowFold(vertical = true, start = 412, end = 434, separating = true)
        var saved: AppState? = null
        show(app = true) {
            ExampleDraftScreen(
                windowFold = fold,
                example = Example.Jonas,
                initial = AppState(),
                reminders = ReminderSettings(),
                onBack = { error("Editing should keep the selected example") },
                onConfirm = { saved = it.state; true },
            )
        }
        node("settings_sidebar").assertDoesNotExist()
        assertTrue(bounds("example_create").left > 434)
        compose.onNodeWithText("Weight").performScrollTo().performClick()
        node("measurement_setup_unit").performScrollTo().performTextReplacement("lb")
        fold = null
        size = DpSize(360.dp, 700.dp)
        node("measurement_setup_unit").assertTextContains("lb")
        node("measurement_setup_create").performClick()
        size = DpSize(890.dp, 626.dp)
        node("example_create").assertIsDisplayed()
        assertEquals(null, saved)
        node("example_create").performClick()
        assertEquals("lb", saved?.measurements?.single()?.unit)
    }

    @Test
    fun choosingNewAgainInTheSidebarKeepsBackPointingToHome() {
        size = DpSize(890.dp, 626.dp)
        showApp()
        node("home_new").performScrollTo().performClick()
        node("settings_new").assertIsSelected().performClick()
        compose.onNodeWithText("Settings").assertIsDisplayed()
        val sidebar = bounds("settings_sidebar")
        node("settings_measurement_new").performScrollTo().performClick()
        node("measurement_setup_unit").assertExists()
        assertEquals(sidebar, bounds("settings_sidebar"))
        node("top_back").performClick()
        node("settings_new").assertIsSelected()
        node("top_back").performClick()
        node("home_settings").assertIsDisplayed()
    }

    @Test
    fun sidebarSearchKeepsFocusWhileResultsAndWidthChange() {
        size = DpSize(890.dp, 626.dp)
        showApp()
        node("home_settings").performClick()
        node("settings_search").performClick()
        val field = node("settings_query")
        field.assertIsFocused().performTextInput("red")
        field.performTextInputSelection(TextRange(2))
        size = DpSize(466.dp, 678.dp)
        field.assertIsFocused().performTextInput("a")
        size = DpSize(890.dp, 626.dp)
        field.assertIsFocused().assertTextContains("read")
        field.performTextInputSelection(TextRange(4))
        field.performTextInput("ing")
        node("settings_group_time_${DemoReadingTime.id}").assertIsDisplayed()
        node("settings_group_measurement_${DemoWeightMeasurement.id}").assertDoesNotExist()
        field.performImeAction()
        field.assertIsNotFocused()
        size = DpSize(466.dp, 678.dp)
        field.assertIsNotFocused()
        node("settings_group_time_${DemoReadingTime.id}").performClick()
        node("top_back").performClick()
        field.assertTextContains("reading").assertIsNotFocused()
        node("top_back").performClick()
        node("settings_group_measurement_${DemoWeightMeasurement.id}").assertIsDisplayed()
    }

    @Test
    fun theSettingsIndexBesideADraftOnlyNavigatesAndAsksBeforeLeaving() {
        size = DpSize(1080.dp, 744.dp)
        showApp()
        node("home_settings").performClick()
        val reading = node("settings_group_time_${DemoReadingTime.id}")
        val homeSwitch = node("settings_feature_time_${DemoReadingTime.id}")
        homeSwitch.assertExists()
        reading.performScrollTo().performClick()
        reading.assertIsSelected()
        homeSwitch.assertDoesNotExist()
        assertTrue(bounds("time_settings").top < bounds("top_back").bottom)
        val save = bounds("time_settings_save")
        val trash = bounds("time_settings_delete")
        assertTrue(trash.width in 48f..64f && save.height >= 48)
        assertEquals(trash.right + 12, save.left, 1f)
        assertEquals(bounds("time_settings").right - 16, save.right, 1f)
        node("time_settings_delete").assertContentDescriptionEquals("Delete").performClick()
        node("time_settings_delete_cancel").performClick()
        val name = node("time_settings_name")
        name.performScrollTo().performTextReplacement("Evening reading")
        assertEquals(save, bounds("time_settings_save"))
        size = DpSize(466.dp, 678.dp)
        reading.assertDoesNotExist()
        size = DpSize(890.dp, 626.dp)
        reading.assertIsSelected()
        val editor = bounds("time_settings")
        assertTrue(editor.left in 280f..290f)
        fold = WindowFold(vertical = true, start = 425, end = 445, separating = true)
        assertEquals(editor, bounds("time_settings"))
        size = DpSize(890.dp, 460.dp)
        val before = bounds("time_settings_name")
        val rowTop = reading.fetchSemanticsNode().boundsInRoot.top
        node("settings_sidebar").performMouseInput {
            moveTo(center)
            scroll(1f)
        }
        assertTrue(reading.fetchSemanticsNode().boundsInRoot.top < rowTop)
        node("settings_open_about").performScrollTo().assertIsDisplayed()
        assertEquals(before, bounds("time_settings_name"))
        size = DpSize(744.dp, 1080.dp)
        fold = WindowFold(vertical = false, start = 512, end = 532, separating = true)
        assertEquals(264f, bounds("settings_sidebar").right, 1f)
        assertTrue(bounds("time_settings").top < 48)
        node("settings_group_measurement_${DemoWeightMeasurement.id}").performScrollTo().performClick()
        node("time_settings_discard_dialog_stay").performClick()
        assertEquals("Evening reading", name.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    @Test
    fun enteredMinutesStayWithTheirDayWhenTheCalendarMovesBesideTheForm() {
        size = DpSize(320.dp, 678.dp)
        val tester = show {
            TimeScreen(
                state = AppState(time = listOf(DemoReadingTime)),
                view = DemoReadingTime,
                words = DemoReadingTime.words(),
                todayKey = "2026-12-12",
                testTagPrefix = "reading",
                onDayChange = { error("Looking at a day cannot store it") },
            )
        }
        node("reading_type_minutes").performClick()
        val input = node("reading_minutes_input")
        input.performClick().performTextInput("35")
        input.performTextInputSelection(TextRange(1))
        assertTrue(bounds("reading_minutes_input").bottom <= bounds("reading_log_today").top)
        size = DpSize(890.dp, 626.dp)
        assertTrue(bounds("reading_minutes_input").right < bounds("reading_log_today").left)
        input.assertIsFocused().performTextInput("2")
        val previous = node("reading_history_2026-12-11")
        previous.performClick()
        tester.emulateSavedInstanceStateRestore()
        node("reading_discard_stay").performClick()
        node("reading_history_2026-12-12").assertIsSelected()
        assertEquals("325", input.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        previous.performClick()
        node("reading_discard_confirm").performClick()
        previous.assertIsSelected()
        assertEquals("", input.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    @Test
    fun longHelpScrollsAboveTheCloseButtonInTabletopMode() {
        size = DpSize(728.dp, 580.dp)
        fold = WindowFold(vertical = false, start = 288, end = 300, separating = true)
        var closed = false
        show { QuestionHelpDialog("Help with this question.\n".repeat(32), "help") { closed = true } }
        val close = bounds("help_close")
        val message = compose.onNode(hasScrollAction())
        message.performTouchInput { swipeUp() }
        assertTrue(message.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value() > 0)
        assertEquals(close, bounds("help_close"))
        node("help_close").assertIsDisplayed().performClick()
        assertTrue(closed)
    }

    @Test
    fun unfoldingWhileTypingTheWakeTimeKeepsTheFieldAndItsValue() {
        size = DpSize(580.dp, 742.dp)
        fold = WindowFold(vertical = true, start = 290, end = 290, separating = true)
        var saved: ReminderTime? = null
        val tester = showApp { saved = it.fallbackAlarmTime; true }
        node("home_settings").performClick()
        node("settings_open_sleep").performScrollTo().performClick()
        node("settings_fallback_alarm_time").performScrollTo().performClick()
        val ok = compose.onNodeWithText("OK")
        node("clock_hour").assertIsFocused().performTextInput("24")
        ok.assertIsNotEnabled()
        node("clock_hour").performTextReplacement("12")
        node("clock_minute").performClick().performTextInput("60")
        node("clock_minute").assertTextContains("60")
        ok.assertIsNotEnabled()
        node("clock_minute").performTextReplacement("3")
        fold = null
        size = DpSize(1080.dp, 744.dp)
        tester.emulateSavedInstanceStateRestore()
        node("clock_hour").assertTextContains("12")
        node("clock_minute").assertIsFocused().performTextInput("5")
        ok.performClick()
        assertEquals(ReminderTime(12, 35), saved)
    }

    @Test
    fun timerActionStaysAtTheFootWithTheCountClearOfTheFold() {
        var done = 0
        var failed by mutableStateOf(false)
        val session = "time_${DemoReadingTime.id}_session"
        show {
            TimeSessionScreen(18, saveFailed = failed, appearance = DemoReadingTime.sessionAppearance(), onDone = { done++ })
        }
        fun checkBottom() {
            val screen = bounds(session)
            val button = bounds("${session}_done")
            assertTrue(button.top > bounds("${session}_minutes").bottom)
            assertTrue(screen.bottom - button.bottom in 0f..24f)
        }
        checkBottom()
        size = DpSize(890.dp, 626.dp)
        checkBottom()
        assertEquals(bounds(session).center.y, bounds("${session}_minutes").center.y, 1f)
        assertTrue(bounds("${session}_done").left > 445)
        fold = WindowFold(vertical = true, start = 464, end = 484, separating = true)
        assertTrue(bounds("${session}_minutes").left > 484)
        assertTrue(bounds("${session}_done").left > 484)
        val before = bounds("${session}_done")
        failed = true
        node("${session}_error").assertIsDisplayed()
        assertEquals(before, bounds("${session}_done"))

        size = DpSize(744.dp, 1080.dp)
        fold = WindowFold(vertical = false, start = 502, end = 532, separating = true)
        assertTrue(bounds("${session}_minutes").bottom < 502)
        checkBottom()
        fold = null
        size = DpSize(1080.dp, 744.dp)
        checkBottom()
        assertEquals(540f, bounds("${session}_done").center.x, 1f)
        node("${session}_done").performClick()
        assertEquals(1, done)
    }
}
