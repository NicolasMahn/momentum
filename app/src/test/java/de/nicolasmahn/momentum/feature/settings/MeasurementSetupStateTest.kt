package de.nicolasmahn.momentum.feature.settings

import androidx.compose.runtime.saveable.SaverScope
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.Dated
import de.nicolasmahn.momentum.domain.checklist.RewardPeriod
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.checklist.WhenAway
import de.nicolasmahn.momentum.domain.measurement.DefaultMeasurementCheckpoint
import de.nicolasmahn.momentum.domain.measurement.MeasurementConfiguration
import de.nicolasmahn.momentum.domain.measurement.MeasurementEdit
import de.nicolasmahn.momentum.domain.measurement.MeasurementStep
import de.nicolasmahn.momentum.domain.measurement.addMeasurement
import de.nicolasmahn.momentum.domain.measurement.applyingMeasurementEdits
import de.nicolasmahn.momentum.domain.compatibility.madeMeasurements
import de.nicolasmahn.momentum.domain.measurement.starterMeasurement
import de.nicolasmahn.momentum.domain.measurement.withWeight
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The setup of a new measurement keeps what was typed, valid or not, with the ID the measurement
 * will have; Create waits for a name and a unit that can be stored, and creates once.
 */
class MeasurementSetupStateTest {
    private val today = LocalDate.parse("2026-10-14")
    private val records = AppState().withWeight()
    private val tooLong = "kilometres per hour"

    private fun setup() = MeasurementSetupState(records.starterMeasurement("Measurement"), today)

    private fun MeasurementSetupState.restored(): MeasurementSetupState {
        val saved = requireNotNull(with(MeasurementSetupState.Saver) { SaverScope { true }.save(this@restored) })
        return requireNotNull(MeasurementSetupState.Saver.restore(saved))
    }

    private fun created(starter: MeasurementConfiguration, edits: List<MeasurementEdit>): MeasurementConfiguration =
        records.addMeasurement(starter).applyingMeasurementEdits(starter.id, edits, today).madeMeasurements.single()

    @Test
    fun createWaitsForANameAndHandsOverTheStarterWithItsEdits() {
        val state = setup()
        assertEquals("Measurement", state.name)
        assertTrue(state.canCreate)
        assertFalse(state.touched)
        assertFalse(state.showsMissingName)
        state.rename(null)
        assertFalse(state.canCreate)
        assertEquals(ViewWrite.NotStored, state.create { _, _ -> error("Nothing is created without a name.") })

        state.rename("Waist")
        state.form.typeUnit("cm")
        state.form.edit(MeasurementEdit.SetStep(MeasurementStep("1")))
        state.form.edit(MeasurementEdit.SetIcon(ViewIcon.Heart))
        state.form.edit(MeasurementEdit.SetHue(ViewHue.Teal))
        assertTrue(state.canCreate)

        val creations = mutableListOf<MeasurementConfiguration>()
        assertEquals(ViewWrite.Stored, state.create { starter, edits -> creations += created(starter, edits); ViewWrite.Stored })
        assertEquals(state.starter.copy(label = "Waist", unit = "cm", step = MeasurementStep("1"), icon = ViewIcon.Heart, hue = ViewHue.Teal), creations.single().copy(rewards = null))
        assertEquals(state.form.edited, creations.single())
        assertEquals(listOf(RewardPeriod(today)), creations.single().standardRewards?.periods)
        assertEquals(Dated.always(WhenAway.Due), creations.single().whenAway)
        assertEquals(DefaultMeasurementCheckpoint, creations.single().checkpoint)
    }

    /** A second press after the first succeeded creates nothing more. */
    @Test
    fun twoPressesCreateOne() {
        val state = setup()
        state.rename("Waist")
        var creations = 0
        repeat(2) { assertEquals(ViewWrite.Stored, state.create { _, _ -> creations++; ViewWrite.Stored }) }
        assertEquals(1, creations)
    }

    /** A store that refused leaves the setup as it was, under the ID it opened with, for the next press. */
    @Test
    fun aRefusedCreateLeavesTheDraftWithItsIdToTryAgain() {
        val state = setup()
        val id = state.starter.id
        state.rename("Waist")
        state.form.typeUnit("cm")
        val edits = state.form.edits

        assertEquals(ViewWrite.NotStored, state.create { _, _ -> ViewWrite.NotStored })
        assertEquals(id, state.starter.id)
        assertEquals(edits, state.form.edits)
        assertTrue(state.canCreate)

        val handedOver = mutableListOf<String>()
        assertEquals(ViewWrite.Stored, state.create { starter, _ -> handedOver += starter.id; ViewWrite.Stored })
        assertEquals(listOf(id), handedOver)
    }

    /**
     * A creation stored without the alarm it asked for is made all the same: the setup knows it
     * created, has nothing left that leaving would lose, and never creates it a second time.
     */
    @Test
    fun aCreationStoredWithoutItsAlarmIsMadeAndNeverCreatedAgain() {
        val state = setup()
        state.rename("Waist")
        assertTrue(state.touched)
        assertFalse(state.created)

        assertEquals(ViewWrite.StoredWithoutAlarm, state.create { _, _ -> ViewWrite.StoredWithoutAlarm })

        assertTrue(state.created)
        assertFalse(state.touched)
        assertEquals(ViewWrite.Stored, state.create { _, _ -> error("It is made already.") })
    }

    /**
     * Text that cannot be a unit is not taken into the measurement and not thrown away either:
     * the setup knows its field is refused, Create waits, and leaving asks first.
     */
    @Test
    fun aUnitThatCannotBeStoredHoldsCreateBackAndIsGuarded() {
        val state = setup()
        state.rename("Speed")
        state.form.typeUnit("km/h")
        assertTrue(state.canCreate)

        listOf(tooLong, "k\nm", "km‏").forEach { refused ->
            state.form.typeUnit(refused)
            assertTrue(refused, state.form.unitRefused)
            assertFalse(refused, state.canCreate)
            assertTrue(refused, state.touched)
            assertEquals(ViewWrite.NotStored, state.create { _, _ -> error("Nothing is created while the unit is refused.") })
            // No edit carries the refused text, and none was made up in its place.
            assertEquals("km/h", state.form.edited.unit)
        }

        // Spaces around a unit are left out, as around a name; those inside it are kept.
        state.form.typeUnit("  beats / min ")
        assertFalse(state.form.unitRefused)
        assertEquals("beats / min", state.form.edited.unit)
        assertTrue(state.canCreate)
    }

    /**
     * Only the spaces of the space bar are left out around a unit. A line break, a tab or another
     * control character at its edge is refused like one inside it: it is not cut off to make what
     * is left a unit, which would create something other than what was typed or pasted.
     */
    @Test
    fun aForbiddenCharacterAtTheEdgeOfAUnitIsRefusedNotCutOff() {
        listOf("cm\n", "\ncm", "cm\r\n", "\tcm", "cm\t", "\u0000cm", "cm\u0007", "\u2028cm", "cm\u2029", " cm\n ", "\n").forEach { typed ->
            val state = setup()
            state.rename("Waist")
            state.form.typeUnit(typed)

            val escaped = typed.map { it.code }.toString()
            assertTrue(escaped, state.form.unitRefused)
            assertFalse(escaped, state.canCreate)
            assertTrue(escaped, state.touched)
            assertEquals(escaped, "", state.form.edited.unit)
            assertTrue(escaped, state.form.edits.none { it is MeasurementEdit.SetUnit })
            assertEquals(escaped, ViewWrite.NotStored, state.create { _, _ -> error("Nothing is created while the unit is refused.") })
        }
    }

    @Test
    fun aClearedNameHoldsCreateBackAndIsGuarded() {
        val state = setup()
        state.rename("Waist")
        state.rename(null)

        assertTrue(state.showsMissingName)
        assertFalse(state.canCreate)
        assertTrue(state.touched)
        // The draft keeps the last name, so the look stays what was chosen for it.
        assertEquals("Waist", state.form.edited.label)
    }

    @Test
    fun onlyATouchedSetupAsksOnLeaving() {
        assertFalse(setup().touched)
        assertTrue(setup().apply { rename("Waist") }.touched)
        assertTrue(setup().apply { form.typeUnit("cm") }.touched)
        assertTrue(setup().apply { form.typeUnit(tooLong) }.touched)
        assertTrue(setup().apply { form.edit(MeasurementEdit.SetStep(MeasurementStep("0.01"))) }.touched)
        assertTrue(setup().apply { form.edit(MeasurementEdit.SetHue(ViewHue.Teal)) }.touched)
    }

    /** Across process death the setup keeps its ID, what was chosen, and what was typed, also where that cannot be stored. */
    @Test
    fun theSetupSurvivesProcessDeathWithItsIdAndWhatWasTypedValidOrNot() {
        val state = setup()
        state.rename("Speed")
        state.form.typeUnit("km/h")
        state.form.typeUnit("min")
        state.form.typeUnit(tooLong)
        state.rename(null)

        val restored = state.restored()

        assertEquals(state.starter, restored.starter)
        assertEquals(state.form.edits, restored.form.edits)
        assertEquals(state.form.edited, restored.form.edited)
        assertTrue(restored.form.unitRefused)
        assertNull(restored.name)
        assertTrue(restored.showsMissingName)
        assertFalse(restored.canCreate)
        assertTrue(restored.touched)

        // Completed after the restore, it is created under the ID it had before.
        restored.rename("Speed")
        restored.form.typeUnit("km/h")
        val creations = mutableListOf<MeasurementConfiguration>()
        assertEquals(ViewWrite.Stored, restored.create { starter, edits -> creations += created(starter, edits); ViewWrite.Stored })
        assertEquals(state.starter.copy(label = "Speed", unit = "km/h"), creations.single().copy(rewards = null))

        // An untouched setup is restored untouched.
        assertFalse(setup().restored().touched)
    }
}
