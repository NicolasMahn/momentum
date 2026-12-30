package de.nicolasmahn.momentum.feature.settings

import de.nicolasmahn.momentum.domain.activity.ListedActivity
import de.nicolasmahn.momentum.domain.activity.NamedActivityIds
import de.nicolasmahn.momentum.domain.activity.SeededGym
import de.nicolasmahn.momentum.domain.activity.newInstallationActivity
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.domain.settings.canCreateActivity
import de.nicolasmahn.momentum.domain.settings.canCreateSubstances
import de.nicolasmahn.momentum.domain.settings.NewInstallationVisibility
import de.nicolasmahn.momentum.domain.substance.StayAwayPlan
import de.nicolasmahn.momentum.domain.substance.SubstanceAmountUnit
import de.nicolasmahn.momentum.domain.substance.SubstanceEdit
import de.nicolasmahn.momentum.domain.substance.SubstanceKind
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.domain.substance.applyingEdits
import de.nicolasmahn.momentum.domain.reminder.WorkoutReminderSettings
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInSetupTest {
    private val today = LocalDate.parse("2026-12-11")

    @Test
    fun translatingSuggestionsKeepsASelectedActivityEvenIfItsEarlierNameWasTheTranslation() {
        val gym = ListedActivity("studio", "Fitnessstudio", ViewIcon.Dumbbell)
        val running = ListedActivity("jog", "Joggen", ViewIcon.Running)
        val draft = ActivitySettingsDraft(newInstallationActivity("Sport").copy(activities = listOf(gym, running)), today)
        val own = requireNotNull(draft.addActivity("Gym", NamedActivityIds()))
        draft.nameActivity(own, "Yoga")

        draft.translateSuggestions(mapOf(ViewIcon.Dumbbell to "Gym", ViewIcon.Running to "Jogging"), today)
        assertEquals("Yoga", draft.edited.activity(own)?.label)
        assertEquals("Jogging", draft.edited.activity(running.id)?.label)
    }

    @Test
    fun aDiscardedSportLeavesItsPlannedDayAndHoldsNothingBack() {
        val gym = ListedActivity("studio", "Gym", ViewIcon.Dumbbell)
        val swim = ListedActivity("swim", "Swimming", ViewIcon.Swimming)
        val fresh = newInstallationActivity("Sport").copy(activities = listOf(gym, swim))
        val day = fresh.week.current.days.first().day
        val draft = ActivitySettingsDraft(fresh.copy(week = fresh.week.map { it.planning(day, swim.id) }), today)
        draft.nameActivity(swim.id, null)

        draft.discardActivity(swim.id)
        assertEquals(listOf(gym), draft.edited.activities)
        assertNull(draft.edited.week.current.plannedOn(day))
        assertFalse(draft.heldBack)
    }

    @Test
    fun aSportWaitingForTheNameOfADiscardedOneTakesIt() {
        val draft = ActivitySettingsDraft(newInstallationActivity("Sport"), today)
        val swimming = requireNotNull(draft.addActivity("Swimming", NamedActivityIds()))
        val swim = requireNotNull(draft.addActivity("Swim", NamedActivityIds()))
        draft.keepText(ActivitySettingsDraft.activityKey(swim), "Swimming ")
        draft.nameActivity(swim, "Swimming")
        assertTrue(draft.nameTaken(swim))

        draft.discardActivity(swimming)
        assertFalse(draft.nameTaken(swim))
        assertEquals("Swimming", draft.edited.activity(swim)?.label)
    }

    @Test
    fun onlyTheDaysAndExercisesKeptInSetupAreCreated() {
        val gym = SeededGym
        val days = requireNotNull(gym.routine).days
        val draft = ActivitySettingsDraft(newInstallationActivity("Sport").copy(activities = listOf(gym)), today)
        assertTrue(draft.removeRoutineDay(days.last().id))
        assertTrue(draft.removeExercise(days.first().exercises.last().id))

        val created = draft.edited.selectedForCreation(listOf(gym.id)).single()
        val saved = requireNotNull(created.routine).days
        assertEquals(days.dropLast(1).map { it.id }, saved.map { it.id })
        assertEquals(days.first().exercises.dropLast(1), saved.first().exercises)
    }

    @Test
    fun onlyUntouchedHiddenViewsAreOfferedForCreation() {
        val workout = WorkoutReminderSettings()
        val fresh = NewInstallationVisibility
        val activity = newInstallationActivity("Sport")
        val substances = SubstanceSettings()
        assertTrue(fresh.canCreateActivity(activity, workout))
        assertTrue(fresh.canCreateSubstances(substances))
        assertFalse(fresh.canCreateActivity(null, workout))
        assertFalse(fresh.canCreateActivity(activity, workout.copy(enabled = true)))
        assertFalse(fresh.canCreateActivity(activity.copy(logsDuration = true), workout))
        assertFalse(fresh.canCreateSubstances(substances.copy(tracked = setOf(SubstanceKind.COFFEE.id))))

        val hiddenAgain = fresh.withVisibility(DashboardFeature.Activity, true, today)
            .withVisibility(DashboardFeature.Activity, false, today.plusDays(1))
        assertFalse(hiddenAgain.canCreateActivity(activity, workout))
    }

    @Test
    fun removingSetupRowsCannotRestartAPauseOrLeaveAnEmptyBank() {
        val coffee = SubstanceKind.COFFEE.id
        val alcohol = SubstanceKind.ALCOHOL.id
        val both = SubstanceSettings(tracked = setOf(coffee, alcohol))
        val draft = SubstanceSettingsDraft(both, today)
        draft.edit(SubstanceEdit.SetWeeklyGoal(coffee, StayAwayPlan(2)))
        draft.edit(SubstanceEdit.SetExceptionsOnly(false))
        draft.edit(SubstanceEdit.SetRewardRules(1, 3))
        draft.edit(SubstanceEdit.SetStreak(false))
        draft.edit(SubstanceEdit.SetWeeklyGoal(alcohol, StayAwayPlan(4)))
        draft.followSetup(both.copy(tracked = setOf(alcohol)), today)
        assertEquals(StayAwayPlan(4), draft.edited.stayAwayTarget(alcohol))
        assertNull(draft.edited.rewards)

        draft.edit(SubstanceEdit.SetStreak(true))
        assertFalse(draft.edited.exceptionsOnly.current)
        assertEquals(1, draft.edited.rewards?.maxPasses?.current)
        draft.followSetup(both.copy(tracked = setOf(coffee)), today)
        assertNull(draft.edited.rewards)
    }

    @Test
    fun clearingAnEarlierRowKeepsTheNextUnitAndTrackingAloneHasNoStreak() {
        val coffee = SubstanceKind.COFFEE.id
        val edits = newSubstanceEdits(
            ownIds = mapOf(1 to "tea", 2 to "soda"),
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
        assertNull(saved.goalOn(today))
        assertFalse(saved.checkIn.remind)
    }
}
