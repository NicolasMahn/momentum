package de.nicolasmahn.momentum.domain.substance

import de.nicolasmahn.momentum.domain.checklist.MoMotif
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.Dated
import de.nicolasmahn.momentum.domain.checklist.RewardPeriod
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Substances page's edits, applied on a day: dated once an earlier day was judged, plain before, and never reaching an earlier day. */
class SubstanceEditsTest {
    private val today = LocalDate.parse("2026-10-06")
    private val yesterday = today.minusDays(1)
    private val cannabis = SubstanceKind.CANNABIS.id
    private val alcohol = SubstanceKind.ALCOHOL.id
    private val tobacco = SubstanceKind.TOBACCO.id
    private val coffee = SubstanceKind.COFFEE.id

    /** Logging has counted for ten days, so every earlier day was judged by these settings. */
    private val judged = SubstanceSettings.Legacy.joiningStreak(today.minusDays(10))

    private val changes = listOf(
        SubstanceEdit.SetWeeklyGoal(alcohol, StayAwayPlan.Daily),
        SubstanceEdit.SetWeeklyGoal(tobacco, StayAwayPlan.Daily),
        SubstanceEdit.SetExceptionsOnly(false),
        SubstanceEdit.SetRewardRules(5, 7),
    )

    @Test
    fun weeklyGoalsAreOptInAndDoNotRestartAPausedStreak() {
        val tracked = SubstanceSettings(tracked = setOf(cannabis, alcohol))
        val sunday = StayAwayPlan(2, setOf(DayOfWeek.SUNDAY))
        val first = tracked.applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, sunday), today)
        assertEquals(SubstanceGoal.StayingAway, first.goalOn(today))
        assertEquals(sunday, first.stayAwayTarget(cannabis))
        assertEquals(tracked, first.applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, null), today))

        val paused = first.applyEdit(SubstanceEdit.SetStreak(false), today)
            .applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, StayAwayPlan(3)), today)
            .applyEdit(SubstanceEdit.SetWeeklyGoal(alcohol, StayAwayPlan.Daily), today)
        assertNull(paused.goalOn(today))
        assertEquals(StayAwayPlan(3), paused.stayAwayTarget(cannabis))
        assertEquals(StayAwayPlan.Daily, paused.stayAwayTarget(alcohol))
    }

    @Test
    fun legacyCountersCannotBecomeSevenDayGoalsByEditingOrResumingASchedule() {
        val old = judged.copy(stayAwayTargets = judged.stayAwayTargets.changedFrom(yesterday, mapOf(cannabis to StayAwayPlan(1, setOf(DayOfWeek.SUNDAY)))))
        assertEquals(SubstanceGoal.Logging, old.goalOn(yesterday.minusDays(1)))
        assertEquals(SubstanceGoal.StayingAway, old.goalOn(yesterday))
        assertEquals(setOf(cannabis), old.weeklyGoalIds)
        assertNull(old.stayAwayTarget(alcohol))
        assertTrue(old.isStayingAway(alcohol))
        for (count in 1..7) {
            val changed = old.applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, StayAwayPlan(count)), today)
            assertTrue("lost counter at $count days", changed.isStayingAway(alcohol))
            assertEquals(setOf(cannabis), changed.weeklyGoalIds)
            assertEquals(old, changed.applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, old.stayAwayTarget(cannabis)), today))
        }
        val paused = old.applyEdit(SubstanceEdit.SetStreak(false), today)
        assertEquals(old, paused.applyEdit(SubstanceEdit.SetStreak(true), today))
        for (edit in listOf(SubstanceEdit.SetWeeklyGoal(cannabis, null), SubstanceEdit.Track(cannabis, false))) {
            val cleared = old.applyEdit(edit, today)
            assertNull(cleared.goalOn(today))
            assertTrue(cleared.weeklyGoalIds.isEmpty())
            assertEquals(SubstanceGoal.StayingAway, cleared.goalOn(yesterday))
        }

        val daily = paused.applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, StayAwayPlan.Daily), today)
        assertNull(daily.goalOn(today))
        assertEquals(StayAwayPlan.Daily, daily.stayAwayTarget(cannabis))
        val resumed = daily.applyEdit(SubstanceEdit.SetStreak(true), today.plusDays(1))
        assertEquals(setOf(cannabis), resumed.weeklyGoalIds)
        assertEquals(SubstanceGoal.StayingAway, resumed.goalOn(today.plusDays(1)))
        assertTrue(resumed.isStayingAway(alcohol))
        assertEquals(setOf(cannabis), resumed.stayingAwayOn(today.plusDays(1)))
    }

    @Test
    fun addingPausingAndClearingAGoalLeavesOnlyThePause() {
        val logging = SubstanceSettings(tracked = setOf(cannabis)).joiningStreak(yesterday)
        val paused = logging.applyEdit(SubstanceEdit.SetStreak(false), today)
        val cleared = logging.applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, StayAwayPlan.Daily), today)
            .applyEdit(SubstanceEdit.SetStreak(false), today)
            .applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, null), today)
        assertEquals(paused, cleared)
    }

    @Test
    fun settingAWeeklyGoalEndsDailyLoggingWithoutChangingEarlierDays() {
        val logging = SubstanceSettings(tracked = setOf(cannabis)).joiningStreak(today.minusWeeks(1))
        val planned = logging.applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, StayAwayPlan(2)), today)
        assertEquals(SubstanceGoal.Logging, planned.goalOn(yesterday))
        assertEquals(SubstanceGoal.StayingAway, planned.goalOn(today))
        val cleared = planned.applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, null), today.plusWeeks(1))
        assertEquals(SubstanceGoal.StayingAway, cleared.goalOn(today))
        assertNull(cleared.goalOn(today.plusWeeks(1)))
        assertTrue(cleared.isTracked(cannabis))
    }

    @Test
    fun untrackingTheLastWeeklyGoalClosesTheStreakAndKeepsEarlierRules() {
        val settings = SubstanceSettings(tracked = setOf(cannabis))
            .applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, StayAwayPlan(3)), today.minusWeeks(1))
        val empty = settings.applyEdit(SubstanceEdit.Track(cannabis, false), today)
        assertNull(empty.goalOn(today))
        assertEquals(SubstanceGoal.StayingAway, empty.goalOn(yesterday))
        assertEquals(settings.stayAwayTargets.on(yesterday), empty.stayAwayTargets.on(yesterday))
    }

    @Test
    fun reselectingOrReplacingTheOnlySubstanceKeepsDailyLogging() {
        val logging = SubstanceSettings(tracked = setOf(coffee)).joiningStreak(today.minusWeeks(1))
        for (id in listOf(coffee, alcohol)) {
            val edits = listOf(SubstanceEdit.Track(coffee, false), SubstanceEdit.Track(id, true))
            val expected = logging.copy(tracked = setOf(id))
            assertEquals(expected, logging.applyingEdits(edits, today))
            assertEquals(expected, AppState(substances = logging).applyingSubstanceEdits(edits, today).substances)
        }
    }

    @Test
    fun weekdaysChangeFromSaveDayAndEndWithTheStance() {
        val daily = SubstanceSettings.Legacy.applyEdit(SubstanceEdit.SetStreak(true), yesterday)
        val sundays = daily.applyEdit(SubstanceEdit.SetWeeklyGoal(alcohol, StayAwayPlan(1, setOf(DayOfWeek.SUNDAY))), today)
        assertTrue(alcohol in sundays.stayingAwayOn(yesterday))
        assertFalse(alcohol in sundays.stayingAwayOn(today))
        assertTrue(alcohol in sundays.stayingAwayOn(today.plusDays(5)))
        assertEquals(SubstanceGoal.StayingAway, sundays.goalOn(today))
        assertEquals(daily, sundays.applyEdit(SubstanceEdit.SetWeeklyGoal(alcohol, StayAwayPlan.Daily), today))
        assertThrows(IllegalArgumentException::class.java) { StayAwayPlan(0) }

        val later = today.plusWeeks(1)
        val untracked = sundays.applyEdit(SubstanceEdit.Track(alcohol, false), later)
        assertFalse(alcohol in untracked.stayingAwayOn(today))
        assertTrue(alcohol in untracked.stayingAwayOn(today.plusDays(5)))
        assertTrue(untracked.stayAwayTargets.current.isEmpty())
        assertTrue(sundays.applyEdit(SubstanceEdit.SetWeeklyGoal(alcohol, null), later).stayAwayTargets.current.isEmpty())
    }

    /** The look judges no day: it applies at once, dates nothing, and a name taken back leaves the app's own word. */
    @Test
    fun theLookAppliesAtOnceAndDatesNothing() {
        val looked = judged.applyingEdits(
            listOf(SubstanceEdit.Rename("Evenings"), SubstanceEdit.SetIcon(ViewIcon.Drink), SubstanceEdit.SetHue(ViewHue.Berry), SubstanceEdit.SetMotif(MoMotif.Food)),
            today,
        )

        assertEquals(judged.copy(label = "Evenings", icon = ViewIcon.Drink, hue = ViewHue.Berry, mo = judged.mo.copy(motif = MoMotif.Food)), looked)
        assertEquals(judged.mo.enabled, looked.mo.enabled)
        assertNull(looked.applyEdit(SubstanceEdit.Rename(null), today).label)
        assertNull(looked.applyEdit(SubstanceEdit.SetMotif(null), today).mo.motif)
        // A blank name is none, and is refused as every view's is.
        assertTrue(runCatching { judged.applyEdit(SubstanceEdit.Rename(" "), today) }.isFailure)
        assertEquals(judged, judged.applyingEdits(listOf(SubstanceEdit.Rename("")), today))
    }

    @Test
    fun aChangeIsDatedOnlyOnceAnEarlierDayWasJudged() {
        val fresh = SubstanceSettings(tracked = judged.tracked).applyingEdits(changes, today)
        assertEquals(Dated.always(SubstanceGoal.StayingAway), fresh.goal)
        assertEquals(Dated.always(setOf(alcohol, tobacco)), fresh.stayingAway)
        assertEquals(Dated.always(false), fresh.exceptionsOnly)
        assertEquals(Dated.always(5), fresh.rewards?.maxPasses)
        assertEquals(listOf(RewardPeriod(today)), fresh.rewards?.periods)

        val dated = judged.applyingEdits(changes, today)
        assertEquals(SubstanceGoal.Logging to SubstanceGoal.StayingAway, dated.goalOn(yesterday) to dated.goalOn(today))
        assertEquals(emptySet<String>() to setOf(alcohol, tobacco), dated.stayingAwayOn(yesterday) to dated.stayingAwayOn(today))
        assertEquals(judged.stayingAway, dated.stayingAway)
        assertEquals(true to false, dated.exceptionsOnly.on(yesterday) to dated.exceptionsOnly.on(today))
        assertEquals(3 to 5, dated.rewards?.maxPasses?.on(yesterday) to dated.rewards?.maxPasses?.on(today))
        assertEquals(listOf(RewardPeriod(today.minusDays(10))), dated.rewards?.periods)
    }

    /** Untracking takes a substance out of the stance from today on; earlier days keep it, and tracked again it starts just tracked. */
    @Test
    fun untrackingLeavesTheStanceFromTodayOn() {
        val untracked = judged.applyEdit(SubstanceEdit.Track(cannabis, false), today)
        assertFalse(untracked.isTracked(cannabis))
        assertEquals(SubstanceSettings.Legacy.tracked, untracked.stayingAway.on(yesterday))
        assertEquals(setOf(alcohol, tobacco), untracked.stayingAway.on(today))

        val back = untracked.applyEdit(SubstanceEdit.Track(cannabis, true), today)
        assertTrue(back.isTracked(cannabis))
        assertFalse(back.isStayingAway(cannabis))
        assertEquals(SubstanceSettings.Legacy.tracked, back.stayingAway.on(yesterday))
    }

    @Test
    fun aChangeMadeAndTakenBackTheSameDayLeavesNoRevision() {
        val back = judged
            .applyEdit(SubstanceEdit.SetStreak(false), today).applyEdit(SubstanceEdit.SetStreak(true), today)
            .applyEdit(SubstanceEdit.SetExceptionsOnly(false), today).applyEdit(SubstanceEdit.SetExceptionsOnly(true), today)
            .applyEdit(SubstanceEdit.SetRewardRules(5, 7), today).applyEdit(SubstanceEdit.SetRewardRules(3, 7), today)
        assertEquals(judged, back)
    }

    /** Off leaves after yesterday, keeping the days judged; a bank that never held a day is not kept at all. */
    @Test
    fun offLeavesAfterYesterdayAndABankThatNeverHeldADayIsNotKept() {
        val left = judged.applyEdit(SubstanceEdit.SetStreak(false), today)
        assertEquals(listOf(RewardPeriod(today.minusDays(10), yesterday)), left.rewards?.periods)
        assertNull(left.goalOn(today))
        assertEquals(SubstanceGoal.Logging, left.goalOn(yesterday))

        val joinedToday = SubstanceSettings.Legacy.applyEdit(SubstanceEdit.SetStreak(true), today)
        assertNull(joinedToday.applyEdit(SubstanceEdit.SetStreak(false), today).rewards)
        assertNull(joinedToday.applyEdit(SubstanceEdit.SetRewardRules(5, 7), today).applyEdit(SubstanceEdit.SetStreak(false), today).rewards)
    }

    /** What the settings cannot take is refused, and the edits applied over them leave such an edit out and keep the rest. */
    @Test
    fun aRefusedEditIsLeftOutOfAppliedEdits() {
        assertThrows(IllegalArgumentException::class.java) { SubstanceSettings.Legacy.applyEdit(SubstanceEdit.SetWeeklyGoal(coffee, StayAwayPlan.Daily), today) }
        assertThrows(IllegalArgumentException::class.java) { SubstanceSettings.Legacy.applyEdit(SubstanceEdit.SetRewardRules(5, 7), today) }
        assertThrows(IllegalArgumentException::class.java) { SubstanceSettings.Legacy.applyEdit(SubstanceEdit.Track("sub_zzzz", true), today) }
        assertThrows(IllegalArgumentException::class.java) { SubstanceSettings.Legacy.applyEdit(SubstanceEdit.RenameOwn("sub_zzzz", "Kratom"), today) }
        assertThrows(IllegalArgumentException::class.java) { SubstanceSettings.Legacy.applyEdit(SubstanceEdit.AddOwn(coffee, "Coffee", SubstanceAmountUnit.CUPS), today) }

        val applied = SubstanceSettings.Legacy.applyingEdits(
            listOf(SubstanceEdit.SetWeeklyGoal(coffee, StayAwayPlan.Daily), SubstanceEdit.Track(coffee, true), SubstanceEdit.SetWeeklyGoal(coffee, StayAwayPlan.Daily)),
            today,
        )
        assertEquals(SubstanceSettings.Legacy.tracked + coffee, applied.stayingAway.current)
    }

    /** An own substance a stance before today names cannot be removed, nor one with records; the state leaves such an edit out and keeps the rest. */
    @Test
    fun anOwnSubstanceAnEarlierStanceNamesOrWithRecordsStays() {
        val own = OwnSubstance("sub_k2p9", "Kratom", SubstanceAmountUnit.GRAMS)
        val stayed = SubstanceSettings(tracked = setOf(own.id), own = listOf(own), stayingAway = Dated.always(setOf(own.id))).joiningStreak(yesterday)
        assertThrows(IllegalArgumentException::class.java) { stayed.applyEdit(SubstanceEdit.RemoveOwn(own.id), today) }
        val untracked = stayed.applyEdit(SubstanceEdit.Track(own.id, false), today)
        assertEquals(setOf(own.id), untracked.stayingAway.on(yesterday))
        assertEquals(emptySet<String>(), untracked.stayingAway.on(today))

        val withRecord = AppState(
            substances = SubstanceSettings(tracked = setOf(own.id), own = listOf(own)),
            substanceLogs = listOf(SubstanceLog("k1", own.id, "2026-10-06", 1L)),
        )
        val applied = withRecord.applyingSubstanceEdits(listOf(SubstanceEdit.RemoveOwn(own.id), SubstanceEdit.Track(coffee, true)), today)
        assertEquals(setOf(own.id, coffee), applied.substances.tracked)
        assertEquals(listOf(own), applied.substances.own)
    }

    @Test
    fun afterTheLastGoalIsClearedLoggingRequiresOptIn() {
        val daily = SubstanceSettings(tracked = setOf(cannabis))
            .applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, StayAwayPlan.Daily), yesterday)
        val cleared = daily.applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, null), today)
        assertNull(cleared.goalOn(today))
        val logging = cleared.applyEdit(SubstanceEdit.SetStreak(true), today)
        assertEquals(SubstanceGoal.Logging, logging.goalOn(today))
        assertEquals(SubstanceGoal.StayingAway, logging.goalOn(yesterday))
    }
}
