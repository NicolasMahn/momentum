package de.nicolasmahn.momentum.domain.mo

import de.nicolasmahn.momentum.app.homeStatuses
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.CheckpointPart
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.checklist.ChecklistDay
import de.nicolasmahn.momentum.domain.checklist.ChecklistItem
import de.nicolasmahn.momentum.domain.checklist.ChecklistRewards
import de.nicolasmahn.momentum.domain.checklist.ChecklistTarget
import de.nicolasmahn.momentum.domain.checklist.Checkpoint
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.RewardPeriod
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.checklist.progressOf
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.reminder.ReminderSettings
import de.nicolasmahn.momentum.domain.settings.ViewRef
import de.nicolasmahn.momentum.domain.settings.showingOnly
import de.nicolasmahn.momentum.domain.trackerRef
import de.nicolasmahn.momentum.feature.mo.todayIsSetAside
import de.nicolasmahn.momentum.feature.statistics.StatisticsRange
import de.nicolasmahn.momentum.feature.statistics.statisticsSummary
import de.nicolasmahn.momentum.feature.tracker.TrackerHomeStatus
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecklistTokenTest {
    private val monday = LocalDate.parse("2026-12-14")
    private val friday = monday.plusDays(4)
    private val saturday = monday.plusDays(5)
    private val sunday = monday.plusDays(6)
    private val nextMonday = monday.plusWeeks(1)
    private val visible = showingOnly()
    private val brush = ChecklistItem("brush", "Brush teeth")
    private val floss = ChecklistItem("floss", "Floss", checkpoints = listOf("evening"), target = ChecklistTarget.PerWeek(2))
    private val care = ChecklistConfiguration(
        id = "chk_care_week",
        label = "Care",
        icon = ViewIcon.Toothbrush,
        hue = ViewHue.Teal,
        checkpoints = listOf(
            Checkpoint("morning", CheckpointTime.Fixed(LocalTime.of(8, 0)), remind = true),
            Checkpoint("evening", CheckpointTime.Fixed(LocalTime.of(21, 0)), remind = true),
        ),
        items = listOf(brush, floss),
        rewards = ChecklistRewards(maxPasses = 3, everyKeptDays = 2, periods = listOf(RewardPeriod(monday))),
    )
    private val oneToken = care.copy(rewards = ChecklistRewards(1, 2, listOf(RewardPeriod(monday))))
    private val ref = ViewRef.Checklist(care.id).trackerRef

    private fun week(
        skipEvening: LocalDate? = friday,
        skipMorning: LocalDate? = null,
        flossOn: LocalDate? = null,
        list: ChecklistConfiguration = care,
    ) = AppState(
        checklists = listOf(list),
        checklistDays = (0L..6L).mapNotNull { offset ->
            val day = monday.plusDays(offset)
            val ticks = buildSet {
                if (day != skipMorning) add("morning/brush")
                if (day != skipEvening) add("evening/brush")
                if (day == flossOn) add("evening/floss")
            }
            if (ticks.isEmpty()) null else ChecklistDay(list.id, day.toString(), offset, ticks)
        },
    )

    private fun AppState.close(day: LocalDate) = habitStreak(this, visible, day.plusDays(1))
    private fun AppState.mark(day: LocalDate) = close(day).history.single { it.date == day }.mark
    private fun AppState.balanceAfter(day: LocalDate) = close(day).standings.getValue(ref).passes

    @Test fun fridaysEveningTokenLeavesSaturdayFreeAndSundayStillDue() {
        val state = week()
        assertEquals(listOf(MoDayMark.Protected, MoDayMark.Perfect, MoDayMark.Protected), listOf(friday, saturday, sunday).map { state.mark(it) })
        assertEquals(listOf(2, 2, 1), listOf(friday, saturday, sunday).map { state.balanceAfter(it) })
        val saturdayMood = moMood(state, visible, saturday, chosenCheckpoints = mapOf(ref to setOf("evening")))
        assertFalse(saturdayMood.tokensCover(ref))
        assertTrue(saturdayMood.checkpointsToSetAside(ref).isEmpty())
        assertTrue(saturdayMood.checkpointsSetAside.isEmpty())
        assertTrue(moMood(state, visible, sunday).tokensCover(ref))
        assertEquals(MoDayMark.Perfect, week(flossOn = sunday).mark(sunday))
    }

    @Test fun protectionChangesNeitherTicksNorConsistency() {
        val state = week()
        val progress = state.progressOf(care, sunday.toString(), HolidaySchedule()).weekItems.single()
        assertEquals(0 to 2, progress.done to progress.asked)
        fun consistencyOf(input: AppState) =
            statisticsSummary(input, nextMonday.toString(), StatisticsRange.FourWeeks, visible, input.close(sunday).history)
                .consistency.single { it.ref == ref }
        val measured = consistencyOf(state)
        assertEquals(4 to 7, measured.kept to measured.counted)
        assertEquals(consistencyOf(state.copy(checklists = listOf(care.copy(rewards = null)))), measured)
    }

    @Test fun oneTokenReservedForADueEveningPaysForAllOfItWithoutUsingAFreeze() {
        val state = week(skipEvening = saturday, list = oneToken)
        val mood = moMood(state, visible, saturday, chosenCheckpoints = mapOf(ref to setOf("evening")))
        assertEquals(setOf("evening"), mood.checkpointsSetAside[ref])
        assertEquals(1, mood.trackerTokenRequirements[ref])
        assertEquals(MoDayMark.Protected, state.mark(saturday))
        assertEquals(0, state.balanceAfter(saturday))
        assertEquals(mood.streak.freezes, state.close(saturday).freezes)
    }

    @Test fun twoWeeklyItemsAtTheSameCheckpointShareOneReservationAndOneCharge() {
        val either = floss.copy(id = "either", checkpoints = null)
        val state = week(skipEvening = null, list = care.copy(items = listOf(brush, either, floss)))
        val mood = moMood(state, visible, saturday, chosenTrackers = setOf(ref))
        assertEquals(setOf("evening"), mood.checkpointsSetAside[ref])
        assertEquals(1, mood.trackerTokenRequirements[ref])
        assertEquals(2, state.balanceAfter(saturday))
    }

    @Test fun aFreeDayWithNothingElseDueDoesNotEarnAnything() {
        val throughFriday = care.copy(items = listOf(brush.copy(until = friday), floss))
        val state = week(list = throughFriday).let { it.copy(checklistDays = it.checklistDays.take(5)) }
        assertEquals(MoDayMark.NothingDue, state.mark(saturday))
        assertEquals(state.close(friday).days, state.close(saturday).days)
        assertEquals(MoDayMark.Protected, state.mark(sunday))
    }

    @Test fun aMorningTokenCannotCoverEveningFlossAndATickedEveningCannotCountTwice() {
        val morning = week(skipMorning = friday, skipEvening = null)
        assertEquals(MoDayMark.Protected, morning.mark(saturday))
        val ticked = week(flossOn = friday)
        assertEquals(MoDayMark.Perfect, ticked.mark(saturday))
        assertEquals(MoDayMark.Protected, ticked.mark(sunday))
    }

    @Test fun aFreezeSpendsNoTokenAndLeavesNoPaidCheckpoint() {
        val state = week(skipMorning = friday, list = oneToken)
        assertEquals(MoDayMark.Frozen, state.mark(friday))
        assertEquals(MoDayMark.Protected, state.mark(saturday))
    }

    @Test fun anAlreadyCoveredWeekItemDoesNotBlockAnotherTrackersReservation() {
        val other = care.copy(
            id = "chk_other",
            checkpoints = care.checkpoints.take(1),
            items = listOf(brush),
            rewards = ChecklistRewards(1, 2, listOf(RewardPeriod(saturday))),
        )
        val otherRef = ViewRef.Checklist(other.id).trackerRef
        val state = week().copy(checklists = listOf(care, other))
        val mood = moMood(state, visible, saturday, chosenTrackers = setOf(otherRef))
        assertEquals(setOf(otherRef), mood.chosenTrackersToday)
        assertEquals(setOf(otherRef), state.close(saturday).protectedTrackersYesterday.toSet())
        assertTrue(mood.todayIsSetAside)
    }

    @Test fun reservingAMorningDoesNotSilenceAnEveningThatNeedsNoToken() {
        val state = week(skipMorning = saturday)
        val mood = moMood(state, visible, saturday, chosenCheckpoints = mapOf(ref to setOf("morning")))
        assertEquals(setOf("morning"), mood.checkpointsSetAside[ref])
        assertTrue(mood.todayIsSetAside)
        assertFalse(ref in mood.settledByChoice)
        assertTrue(mood.homeStatuses(setOf(ref))[ref] is TrackerHomeStatus.Open)
        assertEquals(listOf(CheckpointPart("evening")), mood.trackerObligations(ReminderSettings())[ref]?.map { it.part })
        val whole = moMood(state, visible, saturday, chosenTrackers = setOf(ref))
        assertTrue(ref in whole.settledByChoice)
        assertEquals(TrackerHomeStatus.Covered, whole.homeStatuses(setOf(ref))[ref])
        assertTrue(whole.trackerObligations(ReminderSettings())[ref].isNullOrEmpty())
    }
}
