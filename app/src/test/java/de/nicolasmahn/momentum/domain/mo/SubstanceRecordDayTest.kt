package de.nicolasmahn.momentum.domain.mo

import de.nicolasmahn.momentum.core.time.habitDate
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.DayProgress
import de.nicolasmahn.momentum.domain.SubstancesTrackerRef
import de.nicolasmahn.momentum.domain.checklist.WhenAway
import de.nicolasmahn.momentum.domain.holiday.DayRange
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.substance.StayAwayPlan
import de.nicolasmahn.momentum.domain.substance.SubstanceEdit
import de.nicolasmahn.momentum.domain.substance.SubstanceGoal
import de.nicolasmahn.momentum.domain.substance.SubstanceKind
import de.nicolasmahn.momentum.domain.substance.SubstanceLog
import de.nicolasmahn.momentum.domain.substance.SubstanceNoneDay
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.domain.substance.applyEdit
import de.nicolasmahn.momentum.domain.substance.deleteSubstanceLog
import de.nicolasmahn.momentum.domain.substance.recordDayForStreak
import de.nicolasmahn.momentum.domain.substance.streakDayForRecord
import de.nicolasmahn.momentum.domain.substance.saveSubstanceLog
import de.nicolasmahn.momentum.domain.substance.saveSubstanceNoneDay
import de.nicolasmahn.momentum.domain.substance.substanceAskedDay
import de.nicolasmahn.momentum.persistence.json.AppStateJsonCodec
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubstanceRecordDayTest {
    private val sunday = LocalDate.parse("2026-12-20")
    private val monday = LocalDate.parse("2026-12-21")
    private val cannabis = SubstanceKind.CANNABIS.id
    private val visibility = FeatureVisibilitySettings()
    private val ref = SubstancesTrackerRef
    private val tracking = SubstanceSettings(tracked = SubstanceSettings.Legacy.tracked)
    private val sundayOnly = StayAwayPlan(1, setOf(DayOfWeek.SUNDAY))
    private val weekly = tracking.applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, sundayOnly), sunday.minusDays(6))
    private val use = SubstanceLog("sunday", cannabis, "2026-12-20", 1L)

    @Test fun reportingSundayOnMondayProtectsSundayOnceAndAnUndoReturnsTheToken() {
        val atClose = habitDate(monday.atTime(4, 0))
        assertEquals(sunday, habitDate(monday.atTime(3, 59)))
        assertEquals(sunday, substanceAskedDay(atClose))
        val before = AppState(substances = weekly)
        val reported = saveSubstanceLog(before, use)
        val mood = moMood(reported, visibility, atClose)
        val streak = mood.streak
        assertEquals(MoDayRecord(sunday, MoDayMark.Protected, setOf(ref)), streak.history.single { it.date == sunday })
        assertEquals(0, streak.standings.getValue(ref).passes)
        assertEquals(listOf(ref), streak.protectedTrackersYesterday)
        assertEquals(MoDayMark.NothingDue, streak.week.first())
        assertFalse(ref in mood.missingTrackersToday)
        assertFalse(mood.tokensCover(ref))
        assertEquals(0, mood.trackerWeekProgress.getValue(ref).done)
        assertEquals(listOf(use), reported.substanceLogs)
        assertTrue(reported.substanceNoneDays.isEmpty())
        val tuesday = habitStreak(reported, visibility, monday.plusDays(1))
        assertEquals(listOf(sunday), tuesday.history.filter { ref in it.coveredTrackers }.map { it.date })
        assertEquals(streak.freezes, tuesday.freezes)
        val undone = deleteSubstanceLog(reported, use.id)
        assertEquals(habitStreak(before, visibility, monday), habitStreak(undone, visibility, monday))
        assertEquals(1, habitStreak(undone, visibility, monday).standings.getValue(ref).passes)
    }

    @Test fun aSavedSundayAlongsideLoggingSpendsOneOfThreeTokensAndKeepsEarlierLogging() {
        val joined = tracking.applyEdit(SubstanceEdit.SetStreak(true), sunday.minusWeeks(3))
        // Earlier versions stored a weekday selection independently of the logging switch.
        val existing = joined.copy(
            stayingAway = joined.stayingAway.changedFrom(sunday.minusDays(6), tracking.tracked),
            stayAwayTargets = joined.stayAwayTargets.changedFrom(sunday.minusDays(6), mapOf(cannabis to sundayOnly)),
        )
        val saved = AppStateJsonCodec.encodeSubstances(existing)
        val restored = AppStateJsonCodec.decodeSubstances(saved)
        assertEquals(existing, restored)
        val state = AppState(
            substances = restored,
            substanceLogs = listOf(use),
            substanceNoneDays = (1L..22L).map { SubstanceNoneDay(sunday.minusDays(it).toString(), it) },
        )
        assertEquals(SubstanceGoal.Logging, restored.goalOn(sunday.minusWeeks(1)))
        assertEquals(SubstanceGoal.StayingAway, restored.goalOn(monday))
        val streak = habitStreak(state, visibility, monday)
        assertEquals(2, streak.standings.getValue(ref).passes)
        assertEquals(listOf(sunday), streak.history.filter { ref in it.coveredTrackers }.map { it.date })
        assertEquals(MoDayMark.NothingDue, streak.week.first())
        assertEquals(saved, AppStateJsonCodec.encodeSubstances(restored))
        val daily = restored.applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, StayAwayPlan.Daily), monday)
        val reopened = AppStateJsonCodec.decodeSubstances(AppStateJsonCodec.encodeSubstances(daily))
        assertEquals(daily, reopened)
        assertEquals(setOf(cannabis), reopened.stayingAwayOn(monday))
        assertTrue(reopened.isStayingAway(SubstanceKind.ALCOHOL.id))
    }

    @Test fun everyValidWeekdayAndCountCombinationChargesExactlyItsOwnDaysAcrossNewYear() {
        val first = LocalDate.parse("2026-12-28")
        val nextWeek = LocalDate.parse("2027-01-04")
        val week = (0L..6L).map(first::plusDays)
        val uses = week.map { SubstanceLog("use-$it", cannabis, it.toString(), 1L) }
        for (mask in 0 until (1 shl week.size)) {
            val required = week.filterIndexed { index, _ -> mask and (1 shl index) != 0 }
            for (count in maxOf(1, required.size)..week.size) {
                val plan = StayAwayPlan(count, required.mapTo(mutableSetOf()) { it.dayOfWeek })
                val settings = tracking.applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, plan), first)
                val state = AppState(substances = settings, substanceLogs = uses)
                // With use every day, flexible misses must fall on the last available days.
                val expected = (required + (week - required.toSet()).takeLast(count - required.size)).sorted()
                val ledger = MoLedger.of(state, visibility, nextWeek)
                assertEquals("$plan", expected.associateWith { MoStatus.Missed }, ledger.history(ref).filterKeys { it < nextWeek })
                val streak = habitStreak(ledger, HolidaySchedule())
                val charged = streak.history.filter { ref in it.coveredTrackers || ref in it.missedTrackers }
                assertEquals("$plan", expected, charged.map { it.date })
                assertEquals("$plan", MoDayMark.Protected, charged.first().mark)
                assertEquals("$plan", 0, streak.standings.getValue(ref).passes)
            }
        }
    }

    @Test fun changingToLoggingCannotJudgeSundayTwice() {
        val logging = weekly.applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, null), monday)
            .applyEdit(SubstanceEdit.SetStreak(true), monday)
        assertEquals(SubstanceGoal.Logging, logging.goalOn(monday))
        assertEquals(sunday, logging.streakDayForRecord(sunday))
        assertNull(logging.recordDayForStreak(monday))
        assertEquals(monday.plusDays(1), logging.streakDayForRecord(monday))
        val state = AppState(substances = logging, substanceLogs = listOf(use))
        val streak = habitStreak(state, visibility, monday.plusDays(1))
        assertEquals(MoDayMark.NothingDue, streak.week.first())
        assertEquals(listOf(sunday), streak.history.filter { ref in it.coveredTrackers }.map { it.date })
        assertTrue(streak.standings.getValue(ref).openToday)
    }

    @Test fun aMondayPauseHolidaySicknessOrHideCannotExcuseSunday() {
        val plan = weekly.applyEdit(SubstanceEdit.SetWhenAway(WhenAway.Excused), sunday.minusDays(6))
        val state = AppState(substances = plan, substanceLogs = listOf(use))
        val after = DayRange(monday, monday)
        val onDay = DayRange(sunday, sunday)
        val mondayChanges = listOf(
            habitStreak(state, visibility, monday, HolidaySchedule().withHoliday(after)),
            habitStreak(state, visibility, monday, HolidaySchedule().withSickDays(after)),
            habitStreak(state, visibility.withVisibility(DashboardFeature.Substances, false, monday), monday),
            habitStreak(state.copy(substances = plan.applyEdit(SubstanceEdit.SetStreak(false), monday)), visibility, monday),
            habitStreak(state.copy(substances = plan.applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, null), monday)), visibility, monday),
        )
        for (streak in mondayChanges) {
            assertEquals(MoDayRecord(sunday, MoDayMark.Protected, setOf(ref)), streak.history.single { it.date == sunday })
        }
        for (off in listOf(HolidaySchedule().withSickDays(onDay), HolidaySchedule().withHoliday(onDay))) {
            val streak = habitStreak(state, visibility, monday, off)
            assertEquals(1, streak.standings.getValue(ref).passes)
            assertTrue(streak.history.none { ref in it.coveredTrackers })
        }
    }

    @Test fun aPendingCheckInAndANewUseAreTwoSeparateDays() {
        val daily = tracking.applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, StayAwayPlan.Daily), sunday)
            .applyEdit(SubstanceEdit.SetExceptionsOnly(false), sunday)
        val state = AppState(substances = daily, substanceLogs = listOf(use.copy(dateKey = monday.toString())))
        val now = moMood(state, visibility, monday)
        assertEquals(1, now.streak.standings.getValue(ref).passes)
        assertTrue(ref in now.missingTrackersToday)
        assertFalse(now.tokensCover(ref))
        assertEquals(2, now.trackerTokenRequirements[ref])

        val after = habitStreak(state, visibility, monday.plusDays(1))
        assertEquals(MoDayMark.Protected, after.history.single { it.date == sunday }.mark)
        assertEquals(MoDayMark.Frozen, after.history.single { it.date == monday }.mark)
        val confirmed = saveSubstanceNoneDay(state, sunday.toString(), 1L)
        val answered = moMood(confirmed, visibility, monday)
        assertEquals(DayProgress(0, 1), answered.trackerProgress[ref])
        assertTrue(ref in answered.missingTrackersToday)
        assertFalse(ref in answered.keptTrackersToday)
        assertTrue(answered.tokensCover(ref))
        assertEquals(1, answered.trackerTokenRequirements[ref])
        assertTrue(answered.trackerStillOwed(ref).isEmpty())
    }

    @Test fun aRequiredConfirmationCanWaitUntilMondayButItsResultStillBelongsToSunday() {
        val checking = weekly.applyEdit(SubstanceEdit.SetExceptionsOnly(false), sunday.minusDays(6))
        val state = AppState(substances = checking)
        val waiting = moMood(state, visibility, monday)
        assertEquals(1, waiting.streak.standings.getValue(ref).passes)
        assertEquals(MoDayMark.Open, waiting.streak.history.single { it.date == sunday }.mark)
        assertTrue(ref in waiting.missingTrackersToday)
        assertNull(MoLedger.of(state, visibility, monday).history(ref)[sunday])
        val confirmed = saveSubstanceNoneDay(state, "2026-12-20", 1L)
        val kept = moMood(confirmed, visibility, monday)
        assertEquals(MoDayMark.Perfect, kept.streak.history.single { it.date == sunday }.mark)
        assertFalse(ref in kept.missingTrackersToday)
        assertEquals(DayProgress(1, 1), kept.trackerProgress[ref])
        assertTrue(ref in kept.keptTrackersToday)
        assertEquals(ref, kept.latestTrackerToday)
        assertEquals(0, kept.trackerWeekProgress.getValue(ref).done)
        assertEquals(MoDayMark.NothingDue, kept.streak.week.first())
        for ((reported, now) in listOf(saveSubstanceLog(state, use) to monday, state to monday.plusDays(1))) {
            val streak = habitStreak(reported, visibility, now)
            assertEquals(0, streak.standings.getValue(ref).passes)
            assertEquals(listOf(sunday), streak.history.filter { ref in it.coveredTrackers }.map { it.date })
        }
    }
}
