package de.nicolasmahn.momentum.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextRange
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.time.currentDateKey
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.Checkpoint
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.Dated
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.checklist.WhenAway
import de.nicolasmahn.momentum.domain.measurement.MeasurementConfiguration
import de.nicolasmahn.momentum.domain.measurement.MeasurementLog
import de.nicolasmahn.momentum.domain.measurement.MeasurementStep
import de.nicolasmahn.momentum.domain.compatibility.WeightMeasurementId
import de.nicolasmahn.momentum.domain.measurement.applyingMeasurementEdits
import de.nicolasmahn.momentum.domain.compatibility.madeMeasurements
import de.nicolasmahn.momentum.domain.measurement.testMadeMeasurement
import de.nicolasmahn.momentum.domain.measurement.testWeightMeasurement
import de.nicolasmahn.momentum.domain.measurement.withWeight
import de.nicolasmahn.momentum.feature.settings.ViewWrite
import de.nicolasmahn.momentum.feature.weight.transcript
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Settings makes a measurement, changes it and deletes it, through the app as a person meets it:
 * the setup and the page keep what was typed, valid or not, across process death, hold Create and
 * Save back while it cannot be stored, and ask before it is lost.
 */
@RunWith(RobolectricTestRunner::class)
class MadeMeasurementSettingsTest {
    @get:Rule
    val compose = createComposeRule()

    private val weights = listOf(MeasurementLog(WeightMeasurementId, "2026-10-13", 1L, 81.4))
    private var state by mutableStateOf(AppState(measurementLogs = weights).withWeight())
    private val tooLong = "kilometres per hour"

    @Composable
    private fun App() {
        WorkoutTrackerTheme { MomentumApp(state = state, onStateChange = { state = it; true }, onActivitySave = ActivitySaveNotExpected) }
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    /** From the Settings list: the one button asks what kind, and the measurement's card opens its setup. */
    private fun openSetup() {
        click("settings_new")
        click("settings_measurement_new")
    }

    private fun type(tag: String, text: String) {
        compose.onNodeWithTag(tag).performTextReplacement(text)
        compose.waitForIdle()
    }

    /** What a field shows, without its style: an empty unit field shows its greyed placeholder. */
    private fun holds(text: String) = SemanticsMatcher("shows \"$text\"") { it.config.getOrNull(SemanticsProperties.EditableText)?.text == text }

    private val refused = SemanticsMatcher.keyIsDefined(SemanticsProperties.Error)

    /**
     * A Save that is stored without the alarm it asked for keeps the page open on what is stored,
     * with nothing left to save, and says so; one that stored nothing says that instead and keeps
     * the edits. Neither is said to be the other.
     */
    @Test
    fun aSaveStoredWithoutItsAlarmShowsWhatIsStoredAndSaysSo() {
        val waist = testMadeMeasurement()
        state = state.copy(measurements = state.measurements + waist)
        var outcome = ViewWrite.StoredWithoutAlarm
        compose.setContent {
            WorkoutTrackerTheme {
                MomentumApp(
                    state = state,
                    onStateChange = { state = it; true },
                    onActivitySave = ActivitySaveNotExpected,
                    onMeasurementSave = { measurementId, edits ->
                        if (outcome != ViewWrite.NotStored) state = state.applyingMeasurementEdits(measurementId, edits, LocalDate.parse(currentDateKey()))
                        outcome
                    },
                )
            }
        }
        click("home_settings")
        click("settings_group_measurement_${waist.id}")
        type("measurement_settings_name", "Hips")
        click("measurement_settings_save")

        compose.onNodeWithTag("measurement_settings").assertExists()
        assertEquals("Hips", state.madeMeasurements.single().label)
        assertTrue(compose.transcript().toString(), "[measurement_settings_error] text=\"${string(R.string.measurement_settings_alarm_not_set)}\"" in compose.transcript())
        compose.onNodeWithTag("measurement_settings_save").assertIsNotEnabled()
        // Nothing is left that leaving would lose.
        click("top_back")
        compose.onNodeWithTag("measurement_settings_discard_dialog").assertDoesNotExist()
        compose.onNodeWithTag("settings_group_measurement_${waist.id}").assertExists()

        outcome = ViewWrite.NotStored
        click("settings_group_measurement_${waist.id}")
        type("measurement_settings_name", "Waistline")
        click("measurement_settings_save")
        assertEquals("Hips", state.madeMeasurements.single().label)
        assertTrue(compose.transcript().toString(), "[measurement_settings_error] text=\"${string(R.string.settings_error_view)}\"" in compose.transcript())
        compose.onNodeWithTag("measurement_settings_save").assertIsEnabled()
    }

    private fun string(id: Int): String = ApplicationProvider.getApplicationContext<Context>().getString(id)

    @Test
    fun theUnitIsOneDraftOnTheFirstPageAndInDetails() {
        compose.setContent { App() }
        click("home_settings")
        openSetup()
        type("measurement_setup_unit", "cm")
        click("measurement_setup_details_items")
        compose.onNodeWithTag("measurement_setup_unit").assert(holds("cm"))
        compose.onNodeWithTag("measurement_setup_unit_note").assertDoesNotExist()
        click("measurement_setup_trend_14")
        type("measurement_setup_unit", tooLong)
        click("measurement_setup_details_done")
        compose.onNodeWithTag("measurement_setup_unit").assert(holds(tooLong)).assert(refused)
        compose.onNodeWithTag("measurement_setup_create").assertIsNotEnabled()
        click("measurement_setup_details_items")
        click("measurement_setup_unit_menu")
        click("measurement_setup_unit_menu_kg")
        click("top_back")
        compose.onNodeWithTag("measurement_setup_unit").assert(holds("kg"))
        assertTrue(state.madeMeasurements.isEmpty())
        click("measurement_setup_create")
        assertEquals("kg", state.madeMeasurements.single().unit)
        assertEquals(14, state.madeMeasurements.single().trendDays)
        assertEquals(string(R.string.measurement_new_label), state.madeMeasurements.single().label)
    }

    @Test
    fun aSuggestedTitleCanBeExtendedAfterMovingTheCursor() {
        compose.setContent { App() }
        click("home_settings")
        openSetup()
        val title = string(R.string.measurement_new_label)
        val field = compose.onNodeWithTag("measurement_setup_name").performClick()
        field.performTextInputSelection(TextRange(title.length))
        field.performTextInput(" A")
        click("measurement_setup_create")
        assertEquals("$title A", state.madeMeasurements.single().label)
    }

    @Test
    fun aMeasurementIsCreatedChangedAndDeletedWithItsRecords() {
        compose.setContent { App() }
        click("home_settings")
        openSetup()

        compose.onNodeWithTag("measurement_setup").assertExists()
        compose.onNodeWithTag("measurement_setup_delete").assertDoesNotExist()
        compose.onNodeWithTag("measurement_setup_create").assertIsEnabled()
        compose.onNodeWithTag("measurement_setup_name").assert(holds(string(R.string.measurement_new_label))).assert(!refused)
        compose.onNodeWithTag("measurement_setup_name").performClick().performTextInput("Waist")
        compose.onNodeWithTag("measurement_setup_name").assert(holds("Waist"))
        compose.onNodeWithTag("measurement_setup_unit").assert(holds(string(R.string.measurement_settings_no_unit)))
        compose.onNodeWithTag("measurement_setup_step").assertDoesNotExist()
        // A common unit is chosen from the field's list rather than typed.
        click("measurement_setup_unit_menu")
        click("measurement_setup_unit_menu_cm")
        compose.onNodeWithTag("measurement_setup_unit").assert(holds("cm"))
        assertEquals(emptyList<MeasurementConfiguration>(), state.madeMeasurements)
        compose.onNodeWithTag("measurement_setup_create").assertIsEnabled()
        click("measurement_setup_create")

        click("top_back")
        click("home_settings")
        val made = state.madeMeasurements.single()
        assertTrue(made.id, made.id.matches(Regex("msr_[a-z2-9]{4}")))
        val asMade = MeasurementConfiguration(
            made.id,
            "Waist",
            ViewIcon.Ruler,
            made.hue,
            unit = "cm",
            step = MeasurementStep("0.5"),
            rewards = made.rewards,
            whenAway = Dated.always(WhenAway.Due),
            checkpoint = Checkpoint("day", CheckpointTime.Fixed(LocalTime.of(9, 0)), remind = false),
        )
        assertTrue(made.rewards != null)
        assertEquals(asMade, made)
        assertEquals(AppState(measurements = listOf(testWeightMeasurement(), made), measurementLogs = weights), state)
        compose.onNodeWithTag("measurement_setup").assertDoesNotExist()
        compose.onNodeWithTag("settings_group_measurement_${made.id}").assertExists()
        compose.onNodeWithTag("settings_feature_measurement_${made.id}").assertIsOn()
        compose.onNodeWithTag("settings_feature_measurement_weight").assertExists()

        // Its page, under its name, holds what was set up; Save waits for a change and returns to the list.
        val waists = listOf(
            MeasurementLog(made.id, "2026-10-13", 2L, 92.0),
            MeasurementLog(made.id, "2026-10-13", 3L, 92.5),
            MeasurementLog(made.id, "2026-10-12", 4L, 93.0),
        )
        state = state.copy(measurementLogs = waists + weights)
        click("settings_group_measurement_${made.id}")
        compose.onNodeWithTag("measurement_settings").assertExists()
        assertTrue(compose.transcript().toString(), "text=\"Waist\"" in compose.transcript())
        compose.onNodeWithTag("measurement_settings_name").assert(holds("Waist"))
        compose.onNodeWithTag("measurement_settings_unit").assertDoesNotExist()
        compose.onNodeWithTag("measurement_settings_save").assertIsNotEnabled()
        type("measurement_settings_name", "Hips")
        click("measurement_settings_hue_pink")
        // Unit is its second part, between Look and Reminders, over the same draft and the same Save.
        compose.onNodeWithTag("measurement_settings_tab_unit").assertTextEquals("Unit")
        click("measurement_settings_tab_unit")
        compose.onNodeWithTag("measurement_settings_unit").assert(holds("cm"))
        compose.onNodeWithTag("measurement_settings_step").assertDoesNotExist()
        compose.onNodeWithTag("measurement_settings_unit_note").assertTextEquals(string(R.string.measurement_settings_unit_note))
        type("measurement_settings_unit", "in")
        click("measurement_settings_save")
        // The step was still cm's own, so it becomes the inch's.
        val changed = made.copy(label = "Hips", unit = "in", step = MeasurementStep("0.25"), hue = ViewHue.Pink)
        assertEquals(listOf(changed), state.madeMeasurements)
        assertEquals(waists + weights, state.measurementLogs)
        compose.onNodeWithTag("measurement_settings").assertDoesNotExist()

        // Delete asks first, naming it and its days, two records of one day being one day.
        click("settings_group_measurement_${made.id}")
        click("measurement_settings_delete")
        compose.onNodeWithTag("measurement_settings_delete_dialog").assertExists()
        val question = compose.transcript().toString()
        assertTrue(question, "Delete Hips?" in question)
        assertTrue(question, "Its settings and 2 recorded days are deleted. This cannot be undone." in question)
        click("measurement_settings_delete_cancel")
        assertEquals(listOf(changed), state.madeMeasurements)

        click("measurement_settings_delete")
        click("measurement_settings_delete_confirm")
        assertEquals(AppState(measurementLogs = weights).withWeight(), state)
        compose.onNodeWithTag("measurement_settings").assertDoesNotExist()
        compose.onNodeWithTag("settings_group_measurement_${made.id}").assertDoesNotExist()
        compose.onNodeWithTag("settings_new").assertExists()
    }

    @Test
    fun onlyATouchedSetupAsksBeforeItIsLeftAndADiscardedOneStoresNothing() {
        compose.setContent { App() }
        click("home_settings")
        openSetup()
        click("top_back")
        compose.onNodeWithTag("measurement_setup_discard_dialog").assertDoesNotExist()
        compose.onNodeWithTag("measurement_setup").assertDoesNotExist()
        click("settings_measurement_new")
        type("measurement_setup_name", "Waist")
        click("top_back")
        compose.onNodeWithTag("measurement_setup_discard_dialog").assertExists()
        click("measurement_setup_discard_dialog_stay")
        compose.onNodeWithTag("measurement_setup").assertExists()

        click("top_back")
        click("measurement_setup_discard_dialog_confirm")
        compose.onNodeWithTag("measurement_setup").assertDoesNotExist()
        assertEquals(AppState(measurementLogs = weights).withWeight(), state)

        // The next setup starts afresh.
        click("settings_measurement_new")
        compose.onNodeWithTag("measurement_setup_name").assert(holds(string(R.string.measurement_new_label)))
        click("top_back")
        compose.onNodeWithTag("measurement_setup_discard_dialog").assertDoesNotExist()
    }

    @Test
    fun theSetupKeepsWhatWasTypedValidOrNotAcrossProcessDeath() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { App() }
        click("home_settings")
        openSetup()
        type("measurement_setup_name", "Speed")
        type("measurement_setup_unit", tooLong)
        compose.onNodeWithTag("measurement_setup_create").assertIsNotEnabled()
        type("measurement_setup_name", "")
        compose.onNodeWithTag("measurement_setup_create").assertIsNotEnabled()

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        compose.onNodeWithTag("measurement_setup").assertExists()
        compose.onNodeWithTag("measurement_setup_name").assert(holds("")).assert(refused)
        compose.onNodeWithTag("measurement_setup_create").assertIsNotEnabled()
        // Still guarded: what cannot be stored is not thrown away on the way out either.
        click("top_back")
        compose.onNodeWithTag("measurement_setup_discard_dialog").assertExists()
        click("measurement_setup_discard_dialog_stay")

        type("measurement_setup_name", "Speed")
        compose.onNodeWithTag("measurement_setup_unit").assert(holds(tooLong)).assert(refused)
        compose.onNodeWithTag("measurement_setup_create").assertIsNotEnabled()
        type("measurement_setup_unit", "km/h")
        compose.onNodeWithTag("measurement_setup_unit").assert(!refused)
        click("measurement_setup_create")

        val made = state.madeMeasurements.single()
        assertEquals("Speed" to "km/h", made.label to made.unit)
        assertEquals(MeasurementStep("0.1"), made.step)
    }

    /**
     * A unit pasted with a line break or a tab at its edge is not cut down to what is left of it:
     * on the setup and on the page the field keeps what was pasted and says it cannot be stored,
     * Create and Save wait, and nothing is stored until the person has changed it.
     */
    @Test
    fun aUnitPastedWithALineBreakOrATabAtItsEdgeIsRefusedOnTheSetupAndOnThePage() {
        compose.setContent { App() }
        click("home_settings")
        openSetup()
        type("measurement_setup_name", "Waist")
        listOf("cm\n", "\ncm", "\tcm", "cm\t", "cm\u0007").forEach { pasted ->
            type("measurement_setup_unit", pasted)
            compose.onNodeWithTag("measurement_setup_unit").assert(holds(pasted)).assert(refused)
            compose.onNodeWithTag("measurement_setup_create").assertIsNotEnabled()
        }
        assertEquals(emptyList<MeasurementConfiguration>(), state.madeMeasurements)
        type("measurement_setup_unit", " cm ")
        compose.onNodeWithTag("measurement_setup_unit").assert(!refused)
        click("measurement_setup_create")
        val made = state.madeMeasurements.single()
        assertEquals("cm", made.unit)
        click("top_back")
        click("home_settings")
        click("settings_group_measurement_${made.id}")
        click("measurement_settings_tab_unit")
        listOf("in\n", "\nin", "\tin", "in\t", "in\u0007").forEach { pasted ->
            type("measurement_settings_unit", pasted)
            compose.onNodeWithTag("measurement_settings_unit").assert(holds(pasted)).assert(refused)
            compose.onNodeWithTag("measurement_settings_save").assertIsNotEnabled()
        }
        assertEquals(listOf(made), state.madeMeasurements)
        // Leaving asks, as what was pasted would be lost; changed to a unit, it is saved as typed.
        click("top_back")
        compose.onNodeWithTag("measurement_settings_discard_dialog").assertExists()
        click("measurement_settings_discard_dialog_stay")
        type("measurement_settings_unit", "in")
        click("measurement_settings_save")
        assertEquals(listOf(made.copy(unit = "in", step = MeasurementStep("0.25"))), state.madeMeasurements)
    }

    @Test
    fun aMeasurementsPageKeepsWhatWasTypedValidOrNotAcrossProcessDeathAndHoldsSaveBack() {
        val waist = testMadeMeasurement()
        state = state.copy(measurements = state.measurements + waist)
        val restoration = StateRestorationTester(compose)
        restoration.setContent { App() }
        click("home_settings")
        click("settings_group_measurement_${waist.id}")
        type("measurement_settings_name", " ")
        click("measurement_settings_tab_unit")
        type("measurement_settings_unit", tooLong)
        compose.onNodeWithTag("measurement_settings_save").assertIsNotEnabled()

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        compose.onNodeWithTag("measurement_settings").assertExists()
        compose.onNodeWithTag("measurement_settings_tab_unit").assertIsSelected()
        compose.onNodeWithTag("measurement_settings_unit").assert(holds(tooLong)).assert(refused)
        compose.onNodeWithTag("measurement_settings_save").assertIsNotEnabled()
        assertEquals(listOf(waist), state.madeMeasurements)

        // Leaving asks; staying, the name alone does not free Save while the unit is refused.
        click("top_back")
        compose.onNodeWithTag("measurement_settings_discard_dialog").assertExists()
        click("measurement_settings_discard_dialog_stay")
        click("measurement_settings_tab_look")
        compose.onNodeWithTag("measurement_settings_name").assert(holds(" ")).assert(refused)
        type("measurement_settings_name", "Waist")
        compose.onNodeWithTag("measurement_settings_save").assertIsNotEnabled()

        // With a unit that can be stored, Save is free again.
        click("measurement_settings_tab_unit")
        type("measurement_settings_unit", "mm")
        click("measurement_settings_save")
        assertEquals(listOf(waist.copy(unit = "mm")), state.madeMeasurements)
        compose.onNodeWithTag("measurement_settings").assertDoesNotExist()
    }
}
