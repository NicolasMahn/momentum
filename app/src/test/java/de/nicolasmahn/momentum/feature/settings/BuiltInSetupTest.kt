package de.nicolasmahn.momentum.feature.settings

import de.nicolasmahn.momentum.domain.activity.newInstallationActivity
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.domain.settings.NewInstallationVisibility
import de.nicolasmahn.momentum.domain.substance.SubstanceAmountUnit
import de.nicolasmahn.momentum.domain.substance.SubstanceGoal
import de.nicolasmahn.momentum.domain.substance.SubstanceKind
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.domain.substance.applyingEdits
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInSetupTest {
    private val today = LocalDate.parse("2026-12-11")

    @Test
    fun onlyUntouchedHiddenViewsAreOfferedForCreation() {
        val fresh = NewInstallationVisibility
        val activity = newInstallationActivity("Activity")
        val substances = SubstanceSettings()
        assertTrue(fresh.canCreateActivity(activity))
        assertTrue(fresh.canCreateSubstances(substances))
        assertFalse(fresh.canCreateActivity(activity.copy(logsDuration = true)))
        assertFalse(fresh.canCreateSubstances(substances.copy(tracked = setOf(SubstanceKind.COFFEE.id))))

        val hiddenAgain = fresh.withVisibility(DashboardFeature.Activity, true, today)
            .withVisibility(DashboardFeature.Activity, false, today.plusDays(1))
        assertFalse(hiddenAgain.canCreateActivity(activity))
    }

    @Test
    fun clearingAnEarlierRowKeepsTheNextUnitAndTheStreakStartsOnSave() {
        val coffee = SubstanceKind.COFFEE.id
        val edits = newSubstanceEdits(
            name = null,
            selected = listOf(coffee),
            own = listOf("", " Tea ", "Soda", " "),
            units = mapOf(0 to SubstanceAmountUnit.GRAMS, 1 to SubstanceAmountUnit.CUPS),
        )
        val saved = SubstanceSettings().applyingEdits(edits, today)
        assertNull(saved.label)
        assertEquals(listOf("Tea", "Soda"), saved.own.map { it.label })
        assertEquals(listOf(SubstanceAmountUnit.CUPS, SubstanceAmountUnit.USES), saved.own.map { it.unit })
        assertEquals(setOf(coffee) + saved.own.map { it.id }, saved.tracked)
        assertNull(saved.goalOn(today.minusDays(1)))
        assertEquals(SubstanceGoal.Logging, saved.goalOn(today))
        assertFalse(saved.checkIn.remind)
    }
}
