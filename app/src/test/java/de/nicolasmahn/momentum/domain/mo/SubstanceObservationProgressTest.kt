package de.nicolasmahn.momentum.domain.mo

import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.DayProgress
import de.nicolasmahn.momentum.domain.SubstancesTrackerRef
import de.nicolasmahn.momentum.domain.checklist.ChecklistRewards
import de.nicolasmahn.momentum.domain.checklist.Dated
import de.nicolasmahn.momentum.domain.checklist.RewardPeriod
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.substance.StayAwayPlan
import de.nicolasmahn.momentum.domain.substance.SubstanceEdit
import de.nicolasmahn.momentum.domain.substance.SubstanceGoal
import de.nicolasmahn.momentum.domain.substance.SubstanceKind
import de.nicolasmahn.momentum.domain.substance.SubstanceLog
import de.nicolasmahn.momentum.domain.substance.SubstanceNoneDay
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.domain.substance.applyEdit
import de.nicolasmahn.momentum.feature.substances.substanceHistoryWindow
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubstanceObservationProgressTest {
    private val today = LocalDate.parse("2026-10-25")

    /** A logging-only check-in asks about yesterday. */
    private val asked = today.minusDays(1)
    private val dayBefore = asked.minusDays(1)
    private val ref = SubstancesTrackerRef
    private val visibility = FeatureVisibilitySettings()
    private val kind = SubstanceKind.CANNABIS
    private val settings = SubstanceSettings(
        tracked = setOf(kind.id), stayingAway = Dated.always(setOf(kind.id)),
        rewards = ChecklistRewards(3, 2, periods = listOf(RewardPeriod(dayBefore))),
        mo = TrackerMoPolicy(true),
    )
    private val use = SubstanceLog("use", kind.id, asked.toString(), 2, 1.5, kind.unit)
    private val useToday = use.copy(dateKey = today.toString())
    private val none = SubstanceNoneDay(asked.toString(), 2)

    private fun state(goal: SubstanceGoal, exceptionsOnly: Boolean = true) = AppState(
        substances = settings.copy(goal = Dated.always(goal), exceptionsOnly = Dated.always(exceptionsOnly)),
        substanceNoneDays = listOf(SubstanceNoneDay(dayBefore.toString(), 1)),
    )

    private fun evaluate(state: AppState) = MoEvaluation(state, visibility, today)
    private fun facts(state: AppState) = substanceHistoryWindow(
        state.substanceLogs, today.toString(), state.substances, state.substanceNoneDays,
    ).let { it.days to it.statuses }

    @Test fun anOffDayUseStaysInTheStatsWithoutProgressOrAMoodChange() {
        for (onlyUses in listOf(true, false)) {
            val daily = state(SubstanceGoal.StayingAway, onlyUses).copy(substanceLogs = listOf(useToday))
            val scheduled = daily.copy(substances = daily.substances.copy(
                stayAwayTargets = Dated.always(mapOf(kind.id to StayAwayPlan(1, setOf(dayBefore.dayOfWeek)))),
            ))
            val evaluation = evaluate(scheduled)
            assertNull(evaluation.todayProgress()[ref])
            val mood = evaluation.moodWithTrackerChoices(emptySet())
            assertFalse(ref in mood.missingTrackersToday)
            assertFalse(ref in mood.keptTrackersToday)
            assertNull(mood.latestTrackerToday)
            assertEquals(facts(daily), facts(scheduled))
        }
    }

    @Test fun aPausedOrClearedGoalCannotGiveHomeAnAssumedDay() {
        val planned = SubstanceSettings(tracked = setOf(kind.id)).applyEdit(
            SubstanceEdit.SetWeeklyGoal(kind.id, StayAwayPlan(1, setOf(today.dayOfWeek))), dayBefore,
        )
        fun progress(choice: SubstanceSettings) = evaluate(AppState(substances = choice)).todayProgress()[ref]
        assertEquals(DayProgress(1, 1, assumed = true), progress(planned))
        assertNull(progress(planned.applyEdit(SubstanceEdit.SetStreak(false), asked)))
        assertNull(progress(planned.applyEdit(SubstanceEdit.SetWeeklyGoal(kind.id, null), today)))
    }

    @Test fun aLoggingUseIsAnActualCompletedPart() {
        val recorded = state(SubstanceGoal.Logging).copy(substanceLogs = listOf(use))
        val before = facts(recorded)
        val evaluation = evaluate(recorded)
        assertEquals(DayProgress(1, 1), evaluation.todayProgress().getValue(ref))
        assertTrue(ref in evaluation.moodWithTrackerChoices(emptySet()).keptTrackersToday)
        assertEquals(before, facts(recorded))
        assertEquals(listOf(use), recorded.substanceLogs)
        assertTrue(recorded.substanceNoneDays.none { it.dateKey == asked.toString() })
    }

    @Test fun anExplicitLoggingNoneIsAnActualCompletedPart() {
        val recorded = state(SubstanceGoal.Logging).let { it.copy(substanceNoneDays = it.substanceNoneDays + none) }
        val evaluation = evaluate(recorded)
        assertEquals(DayProgress(1, 1), evaluation.todayProgress().getValue(ref))
        assertTrue(ref in evaluation.moodWithTrackerChoices(emptySet()).keptTrackersToday)
        assertTrue(facts(recorded).first.single { it.dateKey == asked.toString() }.none)
        assertEquals(none, recorded.substanceNoneDays.last())
    }

    @Test fun aForbiddenUseIsRecordedButNeverACompletedOrKeptPart() {
        val recorded = state(SubstanceGoal.StayingAway).copy(substanceLogs = listOf(useToday))
        val before = facts(recorded)
        val evaluation = evaluate(recorded)
        val mood = evaluation.moodWithTrackerChoices(emptySet())
        assertEquals(DayProgress(0, 1), evaluation.todayProgress().getValue(ref))
        assertFalse(evaluation.todayProgress().getValue(ref).isComplete)
        assertTrue(ref in mood.missingTrackersToday)
        assertFalse(ref in mood.keptTrackersToday)
        val target = evaluation.observations.single { it.ref == ref }.target as ObservationTarget.Daily
        assertFalse(target.keptOn(today))
        assertEquals(MoStatus.Missed, MoLedger.of(recorded, visibility, today, HolidaySchedule()).history(ref)[today])
        assertEquals(before, facts(recorded))
        assertEquals(listOf(useToday), facts(recorded).first.single { it.dateKey == today.toString() }.logs)
        assertTrue(recorded.substanceNoneDays.none { it.dateKey == today.toString() })
    }

    @Test fun anExceptionOnlyDayWithNoRecordIsKeptByAssumptionAndInventsNoNoneRecord() {
        val emptyToday = state(SubstanceGoal.StayingAway)
        val before = facts(emptyToday)
        val evaluation = evaluate(emptyToday)
        val progress = evaluation.todayProgress().getValue(ref)
        assertEquals(DayProgress(1, 1, assumed = true), progress)
        assertTrue(ref in evaluation.moodWithTrackerChoices(emptySet()).keptTrackersToday)
        assertNull(evaluation.moodWithTrackerChoices(emptySet()).latestTrackerToday)
        assertTrue(emptyToday.substanceLogs.isEmpty())
        assertEquals(listOf(SubstanceNoneDay(dayBefore.toString(), 1)), emptyToday.substanceNoneDays)
        val actual = facts(emptyToday).first.single { it.dateKey == today.toString() }
        assertTrue(actual.logs.isEmpty())
        assertFalse(actual.none)
        assertEquals(before, facts(emptyToday))
    }

    @Test fun explicitNoneWhileStayingAwayIsBothFactualAndKeptWithoutAssumption() {
        val recorded = state(SubstanceGoal.StayingAway).let { it.copy(substanceNoneDays = it.substanceNoneDays + none) }
        val before = facts(recorded)
        val evaluation = evaluate(recorded)
        assertEquals(MoStatus.Kept, MoLedger.of(recorded, visibility, today).history(ref)[asked])
        assertFalse(evaluation.observations.single { it.ref == ref }.assumedOn(asked))
        assertEquals(DayProgress(1, 1, assumed = true), evaluation.todayProgress().getValue(ref))
        assertTrue(facts(recorded).first.single { it.dateKey == asked.toString() }.none)
        assertEquals(before, facts(recorded))
        assertEquals(none, recorded.substanceNoneDays.last())
    }

    @Test fun loggingSomethingElseCannotConfirmAnUnfinishedDay() {
        val coffee = SubstanceKind.COFFEE.id
        val state = AppState(
            substances = SubstanceSettings(tracked = setOf(kind.id, coffee))
                .applyEdit(SubstanceEdit.SetWeeklyGoal(kind.id, StayAwayPlan.Daily), today)
                .applyEdit(SubstanceEdit.SetExceptionsOnly(false), today),
            substanceLogs = listOf(SubstanceLog("coffee", coffee, today.toString(), 1L)),
        )
        assertNull(evaluate(state).todayProgress()[ref])
        assertNull(MoLedger.of(state, visibility, today).history(ref)[today])
        assertEquals(MoStatus.Kept, MoLedger.of(state, visibility, today.plusDays(1)).history(ref)[today])
    }

    @Test fun requiringALogLeavesAnUnrecordedStayingAwayDayOpen() {
        val emptyToday = state(SubstanceGoal.StayingAway, exceptionsOnly = false)
        val evaluation = evaluate(emptyToday)
        assertEquals(DayProgress(0, 1), evaluation.todayProgress().getValue(ref))
        assertTrue(ref in evaluation.moodWithTrackerChoices(emptySet()).missingTrackersToday)
        assertFalse(ref in evaluation.moodWithTrackerChoices(emptySet()).keptTrackersToday)
        assertTrue(emptyToday.substanceNoneDays.none { it.dateKey == asked.toString() })
    }

    /** The walk judges a bank from the day it joined, records or none, so an unstarted day is open for Mo too. */
    @Test fun anUnstartedLoggingTrackerInTheStreakIsOpenWithTheFlagOff() {
        val unstarted = AppState(substances = settings.copy(mo = TrackerMoPolicy(false)))
        val evaluation = evaluate(unstarted)
        assertEquals(DayProgress(0, 1), evaluation.todayProgress()[ref])
        assertTrue(ref in evaluation.moodWithTrackerChoices(emptySet()).missingTrackersToday)
        assertFalse(ref in evaluation.moodWithTrackerChoices(emptySet()).keptTrackersToday)
        // Outside the streak nothing is asked, and nothing is shown.
        assertNull(evaluate(AppState(substances = settings.copy(mo = TrackerMoPolicy(false), rewards = null))).todayProgress()[ref])
        assertTrue(unstarted.substanceLogs.isEmpty())
        assertTrue(unstarted.substanceNoneDays.isEmpty())
    }

    @Test fun goalsAndProtectionNeverChangeTheFactualStatisticsOfARecordedUse() {
        val away = state(SubstanceGoal.StayingAway).copy(substanceLogs = listOf(useToday))
        val logging = away.copy(substances = away.substances.copy(goal = Dated.always(SubstanceGoal.Logging)))
        val before = facts(away)
        assertEquals(before, facts(logging))
        val reserved = evaluate(away).moodWithTrackerChoices(setOf(ref))
        assertTrue(ref in reserved.chosenTrackersToday)
        assertFalse(ref in reserved.keptTrackersToday)
        assertEquals(before, facts(away))
        assertEquals(away.substanceLogs, logging.substanceLogs)
        assertEquals(away.substanceNoneDays, logging.substanceNoneDays)
        assertEquals(listOf(useToday), away.substanceLogs)
        assertTrue(away.substanceNoneDays.none { it.dateKey == today.toString() })
    }
}
