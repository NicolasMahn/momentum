package de.nicolasmahn.momentum.persistence

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.newInstallationActivity
import de.nicolasmahn.momentum.domain.substance.SubstanceEdit
import de.nicolasmahn.momentum.domain.substance.SubstanceGoal
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.domain.substance.applyEdit
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.domain.settings.NewInstallationVisibility
import de.nicolasmahn.momentum.domain.substance.SubstanceNoneDay
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import de.nicolasmahn.momentum.domain.reminder.WorkoutReminderSettings
import java.time.LocalDate

/** When the first start comes, and what ends it. */
@RunWith(RobolectricTestRunner::class)
class FirstStartLocalTest {
    private val local = FirstStartLocal(ApplicationProvider.getApplicationContext<Context>())
    private val workout = WorkoutReminderSettings()
    private val fresh = AppState(activity = newInstallationActivity("Activity"))
    private val today = LocalDate.of(2026, 11, 8)

    @Test
    fun anEnabledViewEndsFirstStartEvenBeforeARecord() {
        assertTrue(local.waitsFor(fresh, NewInstallationVisibility, workout))
        val shown = NewInstallationVisibility.withVisibility(DashboardFeature.Substances, true, today)
        assertFalse(local.waitsFor(fresh, shown, workout))
    }

    @Test
    fun aBackupRestoredInTheFirstStartEndsIt() {
        assertTrue(local.waitsFor(fresh, NewInstallationVisibility, workout))
        val restored = AppState(substanceNoneDays = listOf(SubstanceNoneDay(today.toString(), timestampMillis = 1L)))
        assertFalse(local.waitsFor(restored, NewInstallationVisibility, workout))
        assertFalse(local.waitsFor(fresh, NewInstallationVisibility, workout))
    }

    @Test
    fun anInstallationWithRecordsNeverMeetsIt() {
        assertFalse(local.waitsFor(AppState(substanceNoneDays = listOf(SubstanceNoneDay(today.toString(), timestampMillis = 1L))), NewInstallationVisibility, workout))
    }

    @Test
    fun aRestoredGoalIsConfigurationEvenWithoutTrackedSubstances() {
        val goal = SubstanceSettings().applyEdit(SubstanceEdit.SetGoal(SubstanceGoal.StayingAway), today)
        assertFalse(local.waitsFor(fresh.copy(substances = goal), NewInstallationVisibility, workout))
    }

    @Test
    fun aSavedWorkoutReminderBelongsToTheExistingActivityPage() {
        assertFalse(local.waitsFor(fresh, NewInstallationVisibility, workout.copy(enabled = true)))
    }
}
