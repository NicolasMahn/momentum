package de.nicolasmahn.momentum.app

import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.AboutDay
import de.nicolasmahn.momentum.domain.checklist.Dated
import de.nicolasmahn.momentum.domain.checklist.WhenAway
import de.nicolasmahn.momentum.domain.holiday.DayRange
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.measurement.MeasurementConfiguration
import de.nicolasmahn.momentum.domain.measurement.MeasurementEdit
import de.nicolasmahn.momentum.domain.measurement.MeasurementLog
import de.nicolasmahn.momentum.domain.measurement.applyingEdits
import de.nicolasmahn.momentum.domain.measurement.testMadeMeasurement
import de.nicolasmahn.momentum.domain.mo.MoChoices
import de.nicolasmahn.momentum.domain.mo.MoEvaluation
import de.nicolasmahn.momentum.domain.mo.canQuiet
import de.nicolasmahn.momentum.domain.mo.moOverdueTrackers
import de.nicolasmahn.momentum.domain.mo.isQuiet
import de.nicolasmahn.momentum.domain.mo.trackerDueMinutes
import de.nicolasmahn.momentum.domain.questions.QuestionEntry
import de.nicolasmahn.momentum.domain.questions.QuestionsEdit
import de.nicolasmahn.momentum.domain.questions.applyingEdits
import de.nicolasmahn.momentum.domain.questions.testMadeQuestions
import de.nicolasmahn.momentum.domain.ref
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.trackerRef
import de.nicolasmahn.momentum.feature.tracker.TrackerHomeStatus
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import de.nicolasmahn.momentum.domain.mo.FreeReason
import org.junit.Test

/**
 * A measurement that is optional on holiday: every day away still asks and can be quieted, a day
 * without a record costs nothing, and a day with one counts as on any other day.
 */
class OptionalOnHolidayTest {
    private val start = LocalDate.parse("2026-12-01")
    private val holiday = DayRange(LocalDate.parse("2026-12-21"), LocalDate.parse("2026-12-31"))
    private val today = LocalDate.parse("2026-12-26")
    private val joined = testMadeMeasurement().applyingEdits(listOf(MeasurementEdit.JoinRewards), start)
    private val waist = joined.ref.trackerRef
    private val reminders = EverydayViews.reminders

    /** Logged every day up to the holiday, and on [away] days of it. */
    private fun evaluation(rule: WhenAway, vararg away: LocalDate): MoEvaluation {
        val days = generateSequence(start) { it.plusDays(1) }.takeWhile { it < holiday.start } + away
        val state = AppState(
            measurements = listOf(joined.copy(whenAway = Dated.always(rule))),
            measurementLogs = days.map { MeasurementLog(joined.id, it.toString(), 1, 80.0) }.toList(),
        )
        return MoEvaluation(state, FeatureVisibilitySettings(), today, HolidaySchedule(listOf(holiday)), rewardStart = start)
    }

    private fun MoEvaluation.home(choices: MoChoices = MoChoices()) = moodWith(choices).homeStatuses(started = setOf(waist))[waist]

    @Test fun itStillAsksAndTheZzQuietsTheDayWithoutTouchingTheStreak() {
        val evaluation = evaluation(WhenAway.Optional)
        val asked = evaluation.moodWith(MoChoices())
        assertTrue(asked.canQuiet(waist))
        assertEquals(TrackerHomeStatus.Open(0, 1, free = FreeReason.OptionalDay), evaluation.home())
        assertEquals(1, asked.trackerDueMinutes(waist, reminders).size)
        // It is an offer, so it is never late.
        assertFalse(waist in moOverdueTrackers(asked, reminders, LocalTime.of(23, 0)))

        val zz = MoChoices(tasks = setOf(waist))
        val quiet = evaluation.moodWith(zz)
        assertEquals(TrackerHomeStatus.Free(FreeReason.OptionalDay), evaluation.home(zz))
        assertEquals(emptyList<Int>(), quiet.trackerDueMinutes(waist, reminders))
        assertTrue(quiet.isQuiet(waist))
        assertTrue(quiet.canQuiet(waist))
        assertEquals(asked.streak, quiet.streak)
        assertEquals(asked.keptTrackersToday, quiet.keptTrackersToday)
    }

    @Test fun skippedDaysCostWhatDaysNotDueCostAndADayNotDueIsAskedForUntilTheZz() {
        val optional = evaluation(WhenAway.Optional).moodWith(MoChoices())
        val excused = evaluation(WhenAway.Excused).moodWith(MoChoices())
        assertEquals(excused.streak, optional.streak)
        assertEquals(excused.state, optional.state)
        // The Zz never starts on by itself, and pressing it changes nothing but the asking.
        assertEquals(TrackerHomeStatus.Open(0, 1, free = FreeReason.NothingDue), evaluation(WhenAway.Excused).home())
        val zz = MoChoices(tasks = setOf(waist))
        assertEquals(TrackerHomeStatus.Free(FreeReason.NothingDue), evaluation(WhenAway.Excused).home(zz))
        assertEquals(excused.streak, evaluation(WhenAway.Excused).moodWith(zz).streak)

        val due = evaluation(WhenAway.Due).moodWith(MoChoices())
        assertFalse(due.canQuiet(waist))
        assertTrue(due.streak.standings.getValue(waist).passes < optional.streak.standings.getValue(waist).passes)
    }

    @Test fun aRecordOnAHolidayCountsAsOnAnyDayAndEndsTheAsking() {
        val yesterday = today.minusDays(1)
        val logged = evaluation(WhenAway.Optional, yesterday, today)
        val mood = logged.moodWith(MoChoices(tasks = setOf(waist)))
        assertEquals(TrackerHomeStatus.Done, logged.home())
        assertTrue(waist in mood.keptTrackersToday)
        assertFalse(mood.canQuiet(waist))
        assertTrue(mood.quietedTrackersToday.isEmpty())
        assertTrue(mood.streak.days > evaluation(WhenAway.Optional).moodWith(MoChoices()).streak.days)
    }

    @Test fun aViewIsAskedFromTheDayItJoinedTheStreakAndNotAtAllOutsideIt() {
        fun mood(configured: MeasurementConfiguration, vararg logs: MeasurementLog) = MoEvaluation(
            AppState(measurements = listOf(configured.copy(whenAway = Dated.always(WhenAway.Optional))), measurementLogs = logs.toList()),
            FeatureVisibilitySettings(), today, HolidaySchedule(listOf(holiday)), rewardStart = start,
        ).moodWith(MoChoices())

        val unlogged = mood(joined)
        assertTrue(unlogged.canQuiet(waist))
        assertEquals(TrackerHomeStatus.Open(0, 1, free = FreeReason.OptionalDay), unlogged.homeStatuses(started = emptySet())[waist])

        val outside = mood(testMadeMeasurement(), MeasurementLog(joined.id, start.toString(), 1, 80.0))
        assertFalse(outside.canQuiet(waist))
        assertEquals(null, outside.homeStatuses(started = setOf(waist))[waist])
    }

    @Test fun questionsAboutYesterdayAreOptionalOnTheDayAfterAHolidayUnlessItIsASickDay() {
        val sleep = testMadeQuestions(about = AboutDay.Yesterday, madeOn = start).applyingEdits(listOf(QuestionsEdit.JoinRewards), start)
            .copy(whenAway = Dated.always(WhenAway.Optional))
        val ref = sleep.ref.trackerRef
        val dayAfter = holiday.end.plusDays(1)
        fun mood(sick: List<DayRange> = emptyList(), vararg logged: LocalDate) = MoEvaluation(
            AppState(questions = listOf(sleep), questionEntries = logged.map { QuestionEntry("$it", sleep.id, "$it", 1) }),
            FeatureVisibilitySettings(), dayAfter, HolidaySchedule(listOf(holiday), sick), rewardStart = start,
        ).moodWith(MoChoices())

        assertTrue(mood().canQuiet(ref))
        assertFalse(ref in mood().missingTrackersToday)
        assertTrue(ref in mood(logged = arrayOf(holiday.end)).keptTrackersToday)
        assertFalse(mood(logged = arrayOf(holiday.end)).canQuiet(ref))
        assertFalse(mood(sick = listOf(DayRange(dayAfter, dayAfter))).canQuiet(ref))
    }
}
