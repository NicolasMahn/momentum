package de.nicolasmahn.momentum.feature.mo

import de.nicolasmahn.momentum.core.ui.DayCover
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.SubstancesTrackerRef
import de.nicolasmahn.momentum.domain.mo.MoEvaluation
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.substance.StayAwayPlan
import de.nicolasmahn.momentum.domain.substance.SubstanceEdit
import de.nicolasmahn.momentum.domain.substance.SubstanceKind
import de.nicolasmahn.momentum.domain.substance.SubstanceLog
import de.nicolasmahn.momentum.domain.substance.SubstanceNoneDay
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.domain.substance.applyEdit
import de.nicolasmahn.momentum.domain.substance.recordDayForStreak
import de.nicolasmahn.momentum.domain.mo.MoDayMark
import de.nicolasmahn.momentum.domain.mo.MoDayRecord
import de.nicolasmahn.momentum.domain.mo.MoMood
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.domain.mo.MoStreakStanding
import de.nicolasmahn.momentum.domain.compatibility.MoNeed
import de.nicolasmahn.momentum.domain.mo.MoStreak
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.TrackerTypeId
import de.nicolasmahn.momentum.domain.questions.testEatingQuestions
import de.nicolasmahn.momentum.domain.ref
import de.nicolasmahn.momentum.domain.trackerRef
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoDayCoversTest {
    private val tuesday = LocalDate.parse("2026-09-29")

    @Test
    fun eachCalendarGetsItsOwnTokensAndFreezesButNoRestDays() {
        val weight = MoNeed.Weight.view.trackerRef
        val eating = testEatingQuestions().ref.trackerRef
        val care = MoNeed.Care.view.trackerRef
        val activity = MoNeed.Activity.view.trackerRef
        val configuredRest = TrackerRef(TrackerTypeId("measurement"), "hydration")
        val reading = MoNeed.Reading.view.trackerRef
        val streak = streakOf(
            MoDayRecord(tuesday, MoDayMark.Protected, coveredTrackers = setOf(weight, eating)),
            MoDayRecord(tuesday.plusDays(1), MoDayMark.Frozen, coveredTrackers = setOf(care)),
            MoDayRecord(tuesday.plusDays(2), MoDayMark.Perfect, restedTrackers = setOf(activity, configuredRest)),
        )
        val recordDateForJudgmentDay: (TrackerRef, LocalDate) -> LocalDate? = { ref, day ->
            if (ref == eating) day.minusDays(1) else day
        }

        val covers = moDayCovers(
            streak,
            // The ledger counts Activity's rest as a free day as well; the rest keeps it plain.
            freeDayKeys = mapOf(reading to setOf("2026-09-28"), activity to setOf("2026-10-01")),
            recordDateForJudgmentDay = recordDateForJudgmentDay,
        )

        assertEquals(mapOf("2026-09-29" to DayCover.Token), covers[weight])
        // Eating reflects on the day before, so the token sits on the day the reflection is about.
        assertEquals(mapOf("2026-09-28" to DayCover.Token), covers[eating])
        assertEquals(mapOf("2026-09-30" to DayCover.Freeze), covers[care])
        // A planned rest day is most days of a plan, so a calendar leaves it plain.
        assertEquals(emptyMap<String, DayCover>(), covers[activity].orEmpty())
        assertNull(covers[configuredRest])
        assertEquals(mapOf("2026-09-28" to DayCover.Free), covers[reading])
    }

    @Test
    fun whatWasSaidForTodayIsCoveredOnTheDayItsRecordWouldHave() {
        val eating = testEatingQuestions().ref.trackerRef
        val covers = moDayCovers(
            streakOf(),
            freeDayKeys = emptyMap(),
            recordDateForJudgmentDay = { ref, day -> if (ref == eating) day.minusDays(1) else day },
            today = tuesday,
            saidToday = mapOf(eating to DayCover.Token),
        )

        assertEquals(mapOf("2026-09-28" to DayCover.Token), covers[eating])
    }

    @Test
    fun aTokenReservedForSundaysPendingAnswerStaysOnSundayWhenSpent() {
        val sunday = LocalDate.parse("2026-12-20")
        val cannabis = SubstanceKind.CANNABIS.id
        val settings = SubstanceSettings(tracked = setOf(cannabis))
            .applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, StayAwayPlan(1, setOf(sunday.dayOfWeek))), sunday)
            .applyEdit(SubstanceEdit.SetExceptionsOnly(false), sunday)
        val state = AppState(substances = settings)
        val ref = SubstancesTrackerRef
        for (day in listOf(sunday.plusDays(1), sunday.plusDays(2))) {
            val mood = MoEvaluation(state, FeatureVisibilitySettings(), day).moodWithTrackerChoices(setOf(ref))
            val covers = moDayCovers(
                mood.streak, emptyMap(), { _, due -> settings.recordDayForStreak(due) },
                today = day, saidToday = mood.saidTodayCovers(),
            )
            assertEquals(mapOf(sunday.toString() to DayCover.Token), covers[ref])
        }
    }

    @Test
    fun reservingForOneOpenDayDoesNotCoverTheOther() {
        val monday = tuesday.minusDays(1)
        val other = MoNeed.Weight.view.trackerRef
        val open = MoStreakStanding(1, 3, null, openToday = true, keptToday = false)
        val streak = streakOf(MoDayRecord(monday, MoDayMark.Open), MoDayRecord(tuesday, MoDayMark.Open)).copy(
            week = listOf(MoDayMark.Open, MoDayMark.Open) + List(5) { MoDayMark.Upcoming },
            standings = mapOf(SubstancesTrackerRef to open.copy(openToday = false, awaitingCheckIn = monday), other to open),
        )
        fun marks(vararg chosen: TrackerRef) =
            MoMood(MoState.Steady, 2, 0, streak, selectedTrackerChoices = chosen.toSet()).weekWithReservations().take(2)

        assertEquals(listOf(MoDayMark.Open, MoDayMark.Protected), marks(other))
        assertEquals(listOf(MoDayMark.Protected, MoDayMark.Open), marks(SubstancesTrackerRef))
        assertEquals(listOf(MoDayMark.Protected, MoDayMark.Protected), marks(SubstancesTrackerRef, other))
    }

    @Test
    fun twoOpenRecordDaysNeedTwoTokensAndBothCalendarMarks() {
        val saturday = LocalDate.parse("2026-12-19")
        val monday = LocalDate.parse("2026-12-21")
        val cannabis = SubstanceKind.CANNABIS.id
        val settings = SubstanceSettings(tracked = setOf(cannabis))
            .applyEdit(SubstanceEdit.SetWeeklyGoal(cannabis, StayAwayPlan.Daily), saturday)
            .applyEdit(SubstanceEdit.SetExceptionsOnly(false), saturday)
            .applyEdit(SubstanceEdit.SetRewardRules(3, 1), saturday)
        val state = AppState(
            substances = settings,
            substanceNoneDays = listOf(SubstanceNoneDay(saturday.toString(), 1L)),
            substanceLogs = listOf(SubstanceLog("use", cannabis, monday.toString(), 2L)),
        )
        val ref = SubstancesTrackerRef
        val mood = MoEvaluation(state, FeatureVisibilitySettings(), monday).moodWithTrackerChoices(setOf(ref))
        assertEquals(2, mood.tokensSetAside(ref))
        assertEquals(0, mood.tokensLeft(ref))
        val covers = moDayCovers(
            mood.streak, emptyMap(), { _, due -> settings.recordDayForStreak(due) },
            today = monday, saidToday = mood.saidTodayCovers(),
        )
        assertEquals(mapOf("2026-12-20" to DayCover.Token, "2026-12-21" to DayCover.Token), covers[ref])
    }

    @Test
    fun genericCounterKeepsItsIdentityAndUsesTheSuppliedDateProjection() {
        val eating = testEatingQuestions().ref.trackerRef
        val counter = TrackerRef(TrackerTypeId("counter"), "water")
        val projectedCalls = mutableListOf<Pair<TrackerRef, LocalDate>>()
        val recordDateForJudgmentDay: (TrackerRef, LocalDate) -> LocalDate? = { ref, day ->
            projectedCalls += ref to day
            if (ref == eating) day.minusDays(1) else day
        }

        val freeDays = moFreeDayKeys(
            mapOf(eating to setOf(tuesday), counter to setOf(tuesday)),
            recordDateForJudgmentDay = recordDateForJudgmentDay,
        )

        assertEquals(setOf(eating, counter), freeDays.keys)
        assertEquals(setOf("2026-09-28"), freeDays[eating])
        assertEquals(setOf("2026-09-29"), freeDays[counter])
        assertEquals(setOf(eating, counter), projectedCalls.map { it.first }.toSet())
        assertEquals(
            setOf("2026-09-29"),
            moFreeDayKeys(mapOf(counter to setOf(tuesday)))[counter],
        )

        projectedCalls.clear()
        val covers = moDayCovers(
            streak = streakOf(
                MoDayRecord(
                    tuesday,
                    MoDayMark.Protected,
                    coveredTrackers = setOf(eating, counter),
                ),
            ),
            freeDayKeys = emptyMap(),
            recordDateForJudgmentDay = recordDateForJudgmentDay,
        )

        assertEquals(setOf(eating, counter), covers.keys)
        assertEquals(mapOf("2026-09-28" to DayCover.Token), covers[eating])
        assertEquals(mapOf("2026-09-29" to DayCover.Token), covers[counter])
        assertEquals(setOf(eating, counter), projectedCalls.map { it.first }.toSet())
    }

    private fun streakOf(vararg history: MoDayRecord) = MoStreak(
        days = 0,
        freezes = 0,
        freezeCapacity = 2,
        week = List(7) { MoDayMark.Upcoming },
        weekCanEarnFreeze = false,
        history = history.toList(),
    )
}
