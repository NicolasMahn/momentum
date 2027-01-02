package de.nicolasmahn.momentum.app

import de.nicolasmahn.momentum.domain.reminder.WorkoutReminderSettings
import de.nicolasmahn.momentum.domain.reminder.ReminderTime
import de.nicolasmahn.momentum.domain.checklist.AboutDay
import de.nicolasmahn.momentum.domain.ActivityTrackerRef
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.SubstancesTrackerRef
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.activity.activityRules
import de.nicolasmahn.momentum.domain.checklist.ChecklistItem
import de.nicolasmahn.momentum.domain.checklist.ChecklistTarget
import de.nicolasmahn.momentum.domain.checklist.Dated
import de.nicolasmahn.momentum.domain.checklist.RewardPeriod
import de.nicolasmahn.momentum.domain.checklist.WhenAway
import de.nicolasmahn.momentum.domain.checklist.obligations
import de.nicolasmahn.momentum.domain.checklist.offeredAt
import de.nicolasmahn.momentum.domain.checklist.progressOf
import de.nicolasmahn.momentum.domain.checklist.recordDayFor
import de.nicolasmahn.momentum.domain.holiday.DayRange
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.loggedViews
import de.nicolasmahn.momentum.domain.mo.FreeReason
import de.nicolasmahn.momentum.domain.mo.MoChoices
import de.nicolasmahn.momentum.domain.mo.MoEvaluation
import de.nicolasmahn.momentum.domain.mo.canQuiet
import de.nicolasmahn.momentum.domain.mo.freeToday
import de.nicolasmahn.momentum.domain.mo.isQuiet
import de.nicolasmahn.momentum.domain.mo.trackerDueMinutes
import de.nicolasmahn.momentum.domain.ref
import de.nicolasmahn.momentum.domain.reminder.timing
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.settings.ViewRef
import de.nicolasmahn.momentum.domain.trackerRef
import de.nicolasmahn.momentum.feature.mo.restDaysLeft
import de.nicolasmahn.momentum.feature.tracker.TrackerHomeStatus
import de.nicolasmahn.momentum.reminder.offers
import de.nicolasmahn.momentum.reminder.owes
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What can stay open at no cost is decided once, so on every day of every kind of view Home, the
 * due times, the reminders and the tokens tell the same story, whatever a person asked Mo to leave alone.
 */
class FreeTodayTest {
    private val start = LocalDate.parse("2026-11-09")
    private val sick = LocalDate.parse("2026-11-13")
    private val holidays = HolidaySchedule(
        holidays = listOf(DayRange(LocalDate.parse("2026-11-18"), LocalDate.parse("2026-12-01"))),
        sickDays = listOf(DayRange(sick, sick)),
    )

    private fun state(away: WhenAway, readingSince: LocalDate?) = EverydayViews.state().let { state ->
        state.copy(
            measurements = state.measurements.map { it.copy(whenAway = Dated.always(away)) },
            questions = state.questions.map { it.copy(whenAway = Dated.always(away)) },
            time = state.time.map { time ->
                time.copy(
                    whenAway = Dated.always(if (away == WhenAway.Excused) away else WhenAway.Due),
                    rewards = time.rewards?.copy(periods = readingSince?.let { listOf(RewardPeriod(it)) }),
                )
            },
            checklists = state.checklists.map { checklist ->
                if (checklist.id != "supplements") checklist
                else checklist.copy(items = listOf(ChecklistItem("creatine", "Creatine", target = ChecklistTarget.PerWeek(3))))
            },
        )
    }

    /** Whether the view's own reminder has something to ask today, due or offered on a free day, or null for Sport, which has the workout reminder. */
    private fun AppState.reminderAsks(ref: TrackerRef, today: LocalDate): Boolean? =
        checklists.firstOrNull { ViewRef.Checklist(it.id).trackerRef == ref }?.let { checklist ->
            val progress = progressOf(checklist, checklist.recordDayFor(today).toString(), holidays)
            progress.obligations(EverydayViews.reminders.timing).isNotEmpty() || checklist.checkpoints.any { checklist.offeredAt(it.id, progress).isNotEmpty() }
        } ?: loggedViews.firstOrNull { it.ref.trackerRef == ref }?.let { view ->
            view.recordDayFor(today)?.let { owes(view, it, holidays) || offers(view, it) } == true
        }

    @Test fun homeTheDueTimesTheRemindersAndTheTokensAgreeOnWhatIsFree() {
        val reasons = mutableSetOf<FreeReason>()
        for (away in listOf(WhenAway.Due, WhenAway.Optional, WhenAway.Excused)) for (since in listOf(null, start.plusDays(2))) for (day in 0L until 28L) {
            val today = start.plusDays(day)
            val state = state(away, readingSince = since)
            val evaluation = MoEvaluation(state, FeatureVisibilitySettings(), today, holidays, rewardStart = LocalDate.parse("2026-10-01"))
            val started = evaluation.observations.filter { it.firstDay != null && it.ref != SubstancesTrackerRef }.mapTo(mutableSetOf()) { it.ref }
            val asked = evaluation.moodWith(MoChoices())
            val quieted = evaluation.moodWith(MoChoices(tasks = started))
            for (mood in listOf(asked, quieted)) {
                val home = mood.homeStatuses(started)
                started.filter { it in mood.streak.standings }.forEach { ref ->
                    val at = "$ref on $today, $away, reading since $since"
                    val free = mood.freeToday(ref)
                    val status = home[ref]
                    // What was recorded today shows its check, also while the week is still short.
                    if (status != TrackerHomeStatus.Done) assertEquals(at, free != null && !free.asked, status is TrackerHomeStatus.Free)
                    // A week that asks for nothing was not kept: nothing was read in it.
                    if (ref == EverydayViews.reading && today > start.plusDays(6)) assertNotEquals(at, TrackerHomeStatus.Kept, status)
                    // The one rule: outside a sick day, what was not logged costs something, is asked for, or was set aside.
                    val logged = evaluation.observations.first { it.ref == ref }.recordedAt.containsKey(today)
                    if (mood === asked && free == null && !logged && !holidays.isSick(today) && !holidays.isSick(today.minusDays(1))) {
                        assertTrue(at, ref in mood.missingTrackersToday || ref in mood.tokenOpenTrackers || ref in mood.keptTrackersToday)
                    }
                    if (free == null) {
                        // An open circle is either a cost, or about a day someone was sick.
                        val aboutSickDay = holidays.isSick(today) || holidays.isSick(today.minusDays(1))
                        if (status is TrackerHomeStatus.Open) assertTrue(at, ref in mood.missingTrackersToday || ref in mood.tokenOpenTrackers || aboutSickDay)
                        return@forEach
                    }
                    reasons += free.reason
                    assertFalse(at, ref in mood.missingTrackersToday || ref in mood.tokenOpenTrackers)
                    assertEquals(at, free.asked, mood.trackerDueMinutes(ref, EverydayViews.reminders).isNotEmpty())
                    assertEquals(at, !free.asked, mood.isQuiet(ref))
                    // No open circle stands over silence.
                    if (free.asked && status is TrackerHomeStatus.Open) assertNotEquals(at, false, state.reminderAsks(ref, today))
                    if (!free.asked) assertFalse(at, ref in mood.trackerWeeklyNudges)
                }
            }
            // Nobody pressed a Zz, so none is on; pressed, every one is.
            assertTrue("$today", started.none { asked.freeToday(it)?.asked == false })
            assertTrue("$today", started.none { quieted.freeToday(it)?.asked == true })
            assertEquals("$today", asked.streak, quieted.streak)
        }
        assertEquals(FreeReason.entries.toSet(), reasons)
    }

    /** What the workout reminder asks before it speaks: on a planned day Sport is not due on it comes at its own time until the Zz is pressed. */
    @Test fun aHolidaySportIsNotDueOnIsAskedForUntilItsZzIsPressed() {
        val wednesday = LocalDate.parse("2026-11-18")
        val state = EverydayViews.state(today = wednesday).let { it.copy(activity = it.activityRules.copy(whenAway = Dated.always(WhenAway.Excused))) }
        fun mood(daysOff: HolidaySchedule, choices: MoChoices = MoChoices()) = MoEvaluation(state, FeatureVisibilitySettings(), wednesday, daysOff, rewardStart = LocalDate.parse("2026-10-01")).moodWith(choices)
        assertFalse(mood(HolidaySchedule()).isQuiet(ActivityTrackerRef))
        val away = mood(holidays)
        assertFalse(away.isQuiet(ActivityTrackerRef))
        val quieted = mood(holidays, MoChoices(tasks = setOf(ActivityTrackerRef)))
        assertTrue(quieted.isQuiet(ActivityTrackerRef))
        // The holiday covers the day, so the Zz spends none of the week's rest days.
        assertTrue(away.restDaysLeft(ActivityTrackerRef) > 0)
        assertEquals(away.restDaysLeft(ActivityTrackerRef), quieted.restDaysLeft(ActivityTrackerRef))
        val workoutAtSix = EverydayViews.reminders.copy(workout = WorkoutReminderSettings(enabled = true, fixedTime = ReminderTime(18, 0)))
        assertEquals(listOf(14 * 60), away.trackerDueMinutes(ActivityTrackerRef, workoutAtSix))
    }

    /** Made today, a question about yesterday has no day to answer yet, so there is nothing to switch on. */
    @Test fun aQuestionAboutYesterdayMadeTodayOffersNothing() {
        val today = LocalDate.parse("2026-11-18")
        val state = EverydayViews.state(today = today).let { state ->
            state.copy(questions = state.questions.map { it.copy(about = Dated.always(AboutDay.Yesterday), madeOn = today, mo = it.mo.copy(enabled = false), rewards = it.rewards?.copy(periods = listOf(RewardPeriod(today)))) }, questionEntries = emptyList())
        }
        val ref = state.questions.first().ref.trackerRef
        val mood = MoEvaluation(state, FeatureVisibilitySettings(), today, rewardStart = LocalDate.parse("2026-10-01")).moodWith(MoChoices())
        assertNull(mood.freeToday(ref))
    }

    /** A timer in the streak from its first week, with nothing logged yet: pressing the Zz shows on Home. */
    @Test fun aWeekWithoutAFirstRecordShowsTheZzOnceItIsQuieted() {
        val monday = LocalDate.parse("2026-11-16")
        val state = state(WhenAway.Due, readingSince = monday).copy(timeLogs = emptyList())
        val evaluation = MoEvaluation(state, FeatureVisibilitySettings(), monday.plusDays(1), rewardStart = LocalDate.parse("2026-10-01"))
        val reading = EverydayViews.reading
        assertTrue(evaluation.moodWith(MoChoices()).canQuiet(reading))
        assertEquals(TrackerHomeStatus.Free(FreeReason.WeekOpen), evaluation.moodWith(MoChoices(tasks = setOf(reading))).homeStatuses(emptySet())[reading])
    }
}
