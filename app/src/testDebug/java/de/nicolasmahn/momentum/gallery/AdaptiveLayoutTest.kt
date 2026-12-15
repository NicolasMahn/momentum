package de.nicolasmahn.momentum.gallery

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.app.MomentumApp
import de.nicolasmahn.momentum.core.ui.MomentumWindow
import de.nicolasmahn.momentum.core.ui.WindowFold
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.reminder.ReminderTime
import de.nicolasmahn.momentum.feature.checklist.ChecklistScreen
import de.nicolasmahn.momentum.feature.settings.SettingsTimePickerDialog
import de.nicolasmahn.momentum.feature.settings.ViewWrite
import de.nicolasmahn.momentum.feature.time.TimeScreen
import de.nicolasmahn.momentum.feature.time.TimeSessionScreen
import de.nicolasmahn.momentum.feature.time.sessionAppearance
import de.nicolasmahn.momentum.feature.time.words
import de.nicolasmahn.momentum.feature.tracker.CheckpointTokens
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
        val state = AppState(checklists = listOf(list))
        val tester = show {
            ChecklistScreen(
                state = state,
                checklist = list,
                onStateChange = { error("Resizing must never save a day") },
                todayKey = "2026-12-10",
                daysOff = HolidaySchedule(),
                testTagPrefix = "probe",
            )
        }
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

    private fun showApp(): StateRestorationTester {
        val state = AppState(measurements = listOf(DemoWeightMeasurement), time = listOf(DemoReadingTime))
        return show(app = true) {
            MomentumApp(
                windowFold = fold,
                state = state,
                onStateChange = { error("A change of layout must not store the field") },
                onActivitySave = { ViewWrite.NotStored },
                timeSessions = remember { galleryTimeSessions() },
            )
        }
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
        node("pin_home").assertTextContains("Pin Home").performClick()
        weight.performScrollTo().performClick().assertIsSelected()
        node("pin_home").assertTextContains("Unpin Home")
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
    fun sidebarSearchKeepsFocusWhileResultsChange() {
        size = DpSize(890.dp, 626.dp)
        showApp()
        node("home_settings").performClick()
        node("settings_search").performClick()
        val field = node("settings_query")
        field.assertIsFocused().performTextInput("rea")
        field.assertIsFocused().performTextInput("ding")
        node("settings_group_time_${DemoReadingTime.id}").assertIsDisplayed()
        node("settings_group_measurement_${DemoWeightMeasurement.id}").assertDoesNotExist()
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
        assertTrue(bounds("time_settings_save").width < 160)
        assertTrue(bounds("time_settings_save").height >= 48)
        val name = node("time_settings_name")
        name.performScrollTo().performTextReplacement("Evening reading")
        size = DpSize(466.dp, 678.dp)
        reading.assertDoesNotExist()
        size = DpSize(890.dp, 626.dp)
        reading.assertIsSelected()
        val editor = bounds("time_settings")
        assertTrue(editor.left in 280f..290f)
        fold = WindowFold(vertical = true, start = 425, end = 445, separating = true)
        assertEquals(editor, bounds("time_settings"))
        val before = bounds("time_settings_name")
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
        input.performTextReplacement("35")
        size = DpSize(890.dp, 626.dp)
        val previous = node("reading_history_2026-12-11")
        previous.performClick()
        tester.emulateSavedInstanceStateRestore()
        node("reading_discard_stay").performClick()
        node("reading_history_2026-12-12").assertIsSelected()
        assertEquals("35", input.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        previous.performClick()
        node("reading_discard_confirm").performClick()
        previous.assertIsSelected()
        assertEquals("", input.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    @Test
    fun unfoldingWhileTypingTheWakeTimeKeepsTheFieldAndItsValue() {
        size = DpSize(728.dp, 784.dp)
        fold = WindowFold(vertical = false, start = 392, end = 392, separating = true)
        var saved: ReminderTime? = null
        val tester = show {
            SettingsTimePickerDialog(
                initialTime = ReminderTime(8, 25),
                onDismiss = { error("Unfolding must not dismiss the picker") },
                onConfirm = { saved = it },
            )
        }
        val ok = compose.onNodeWithText("OK")
        node("clock_hour").assertIsFocused().performTextInput("24")
        ok.assertIsNotEnabled()
        node("clock_hour").performTextReplacement("12")
        node("clock_minute").performClick().performTextInput("60")
        node("clock_minute").assertTextContains("60")
        ok.assertIsNotEnabled()
        node("clock_minute").performTextReplacement("")
        fold = null
        size = DpSize(1080.dp, 744.dp)
        tester.emulateSavedInstanceStateRestore()
        node("clock_hour").assertTextContains("12")
        node("clock_minute").assertIsFocused()
        ok.assertIsNotEnabled()
        node("clock_minute").performTextReplacement("35")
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
