package de.nicolasmahn.momentum.feature.statistics

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.domain.ActivityTrackerRef
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.LoggedViewKind
import de.nicolasmahn.momentum.domain.LoggedViewRef
import de.nicolasmahn.momentum.domain.activity.ActivityEdit
import de.nicolasmahn.momentum.domain.activity.applyEdit
import de.nicolasmahn.momentum.domain.activity.routine.ExerciseWeight
import de.nicolasmahn.momentum.domain.activity.ActivityEntry
import de.nicolasmahn.momentum.domain.activity.GymActivityId
import de.nicolasmahn.momentum.domain.activity.withActivity
import de.nicolasmahn.momentum.domain.SubstancesTrackerRef
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.TrackerTypeId
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.checklist.ChecklistDay
import de.nicolasmahn.momentum.domain.checklist.ChecklistItem
import de.nicolasmahn.momentum.domain.checklist.ChecklistTarget
import de.nicolasmahn.momentum.domain.checklist.Checkpoint
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.Dated
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.holiday.DayRange
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.mo.MoDayMark
import de.nicolasmahn.momentum.domain.mo.MoDayRecord
import de.nicolasmahn.momentum.domain.mo.MoEvaluation
import de.nicolasmahn.momentum.domain.mo.habitStreak
import de.nicolasmahn.momentum.domain.reminder.ReminderSettings
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.substance.StayAwayPlan
import de.nicolasmahn.momentum.domain.substance.SubstanceEdit
import de.nicolasmahn.momentum.domain.substance.SubstanceKind
import de.nicolasmahn.momentum.domain.substance.SubstanceLog
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import de.nicolasmahn.momentum.domain.substance.applyEdit
import de.nicolasmahn.momentum.domain.time.TimeLog
import de.nicolasmahn.momentum.domain.time.testMadeTime
import de.nicolasmahn.momentum.domain.trackerRef
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The export says what the app judged, by the plan each day had, over the whole history: a rest
 * day is no miss while the week has rest days left, a covered miss stays a miss, and a timer week
 * is read against that week's own goal.
 */
@RunWith(RobolectricTestRunner::class)
class StatisticsExportTest {
    private val resources = ApplicationProvider.getApplicationContext<Context>().resources
    private val today = LocalDate.parse("2026-10-14")
    private val monday = LocalDate.parse("2026-10-05")
    private val longAgo = LocalDate.parse("2026-03-02")

    // An hour a week, then two hours from the week of the 5th: that week is judged by its own goal.
    private val piano = testMadeTime(goal = 60).let { it.copy(goal = Dated.always(60).changedFrom(monday, 120)) }

    private fun trained(day: LocalDate) = ActivityEntry("e-$day", GymActivityId, "Gym", day.toString(), 1L, durationMinutes = 50)
    private fun played(day: LocalDate, minutes: Int) = TimeLog(piano.id, day.toString(), 1L, minutes)

    private val state = AppState(
        // Monday trained; the seeded week asks five days, so two of the rest are rest days.
        activityEntries = listOf(trained(monday), trained(longAgo)),
        timeLogs = listOf(played(monday.minusWeeks(1), 70), played(monday, 90)),
        time = listOf(piano),
    ).withActivity()

    private fun export(
        history: List<MoDayRecord> = emptyList(),
        state: AppState = this.state,
        views: List<de.nicolasmahn.momentum.domain.TrackerRef> = listOf(ActivityTrackerRef, LoggedViewRef(LoggedViewKind.Time, piano.id).trackerRef),
        daysOff: HolidaySchedule = HolidaySchedule(),
    ): String {
        val evaluation = MoEvaluation(state, FeatureVisibilitySettings(), today, holidays = daysOff)
        val input = StatisticsExportInput(
            state = state,
            today = today,
            exportedAt = LocalDateTime.of(today, java.time.LocalTime.of(8, 14)),
            daysOff = daysOff,
            reminders = ReminderSettings(),
            observations = evaluation.observations,
            history = history,
            currentStreak = 0,
            views = views,
        )
        return statisticsExport(input, text = { it.resolve(resources) }, locale = Locale.ENGLISH)
    }

    private fun assertLine(export: String, line: String) = assertTrue("Missing:\n$line\nin:\n$export", line in export.lines())

    @Test fun justTrackingDoesNotAdvertiseADailyGoalInTheExport() {
        val tracking = SubstanceSettings(tracked = setOf(SubstanceKind.COFFEE.id))
        val coffee = SubstanceLog("coffee", SubstanceKind.COFFEE.id, monday.toString(), 1L)
        val document = export(
            state = state.copy(substances = tracking, substanceLogs = listOf(coffee)),
            views = listOf(SubstancesTrackerRef),
        )
        assertTrue(document, "Substances do not count toward the streak." in document)
        assertLine(document, "| 2026-10-05 | Coffee |  |")
        assertLine(document, "| 2026-10-06 |  |  |")

        val paused = tracking.applyEdit(SubstanceEdit.SetStreak(true), monday)
            .applyEdit(SubstanceEdit.SetStreak(false), monday.plusDays(3))
        val earlier = export(
            state = state.copy(substances = paused, substanceLogs = listOf(coffee)),
            views = listOf(SubstancesTrackerRef),
        )
        assertLine(earlier, "| 2026-10-05 | Coffee | kept |")
        assertLine(earlier, "| 2026-10-06 |  | missed |")
        assertLine(earlier, "| 2026-10-07 |  |  |")
    }

    @Test fun aSundayUseAndItsTokenStayTogetherInStatisticsAndTheExport() {
        val sunday = LocalDate.parse("2026-10-11")
        val cannabis = SubstanceKind.CANNABIS.id
        val settings = SubstanceSettings(tracked = setOf(cannabis)).applyEdit(
            SubstanceEdit.SetWeeklyGoal(cannabis, StayAwayPlan(1, setOf(sunday.dayOfWeek))), monday,
        )
        val use = SubstanceLog("sunday", cannabis, sunday.toString(), 1L)
        val recorded = AppState(substances = settings, substanceLogs = listOf(use))
        val rest = HolidaySchedule().withHoliday(DayRange(sunday.plusDays(1), sunday.plusDays(1)))
            .withSickDays(DayRange(sunday.plusDays(2), sunday.plusDays(2)))
        val streak = habitStreak(recorded, FeatureVisibilitySettings(), today, rest)
        val summary = statisticsSummary(recorded, today.toString(), StatisticsRange.FourWeeks, streakHistory = streak.history, daysOff = rest)
        val calendar = requireNotNull(summary.streak)
        val covered = calendar.days.single { it.tokens.isNotEmpty() }
        assertEquals(sunday.toString(), covered.dateKey)
        assertEquals(listOf(SubstancesTrackerRef), covered.tokens)
        val document = export(streak.history, recorded, views = listOf(SubstancesTrackerRef), daysOff = rest)
        assertLine(document, "| 2026-10-11 | Cannabis | missed, protected (token) |")
        assertLine(document, "| 2026-10-12 |  |  |")
        assertLine(document, "| 2026-10-13 |  |  |")
        assertEquals(listOf(use), recorded.substanceLogs)
        assertTrue(recorded.substanceNoneDays.isEmpty())
    }

    @Test fun substancePlanNamesTheWeekdaysAndWhetherAnEntryIsRequired() {
        val settings = SubstanceSettings.Legacy
            .applyEdit(SubstanceEdit.SetStreak(true), monday)
            .applyEdit(SubstanceEdit.SetWeeklyGoal(SubstanceKind.ALCOHOL.id, StayAwayPlan(1, setOf(java.time.DayOfWeek.SUNDAY))), monday)
        fun plan(onlyUses: Boolean) = export(
            state = state.copy(substances = settings.applyEdit(SubstanceEdit.SetExceptionsOnly(onlyUses), monday)),
            views = listOf(SubstancesTrackerRef),
        )
        val optional = plan(true)
        assertTrue(optional, "Alcohol (Sunday)" in optional)
        assertTrue(optional, "counts without an entry" in optional)
        val mixed = settings.applyEdit(SubstanceEdit.SetWeeklyGoal(SubstanceKind.ALCOHOL.id, StayAwayPlan(2, setOf(java.time.DayOfWeek.SUNDAY))), monday)
        val weekly = export(state = state.copy(substances = mixed), views = listOf(SubstancesTrackerRef))
        assertTrue(weekly, "Alcohol (2 days per week, including Sunday)" in weekly)
        val required = plan(false)
        assertTrue(required, "needs an entry" in required)
    }

    @Test fun eachPlanNamesItsGoalAndWhenItChanged() {
        val export = export()
        assertLine(export, "- Goal: 120 minutes a week since 2026-10-05; 60 minutes a week before.")
        assertTrue(export, export.lines().any { it.startsWith("- Goal: 5 training days a week, Monday to Sunday, so up to 2 rest days.") })
    }

    /** A view about yesterday says so, or a reader would take a morning's answer for that morning's day. */
    @Test fun aViewAboutYesterdaySaysWhichDayItsRecordsAreAbout() {
        val eating = de.nicolasmahn.momentum.domain.questions.testEatingQuestions().let {
            it.copy(about = Dated.always(de.nicolasmahn.momentum.domain.checklist.AboutDay.Today).changedFrom(monday, de.nicolasmahn.momentum.domain.checklist.AboutDay.Yesterday))
        }
        val export = export(state = state.copy(questions = listOf(eating)), views = listOf(LoggedViewRef(LoggedViewKind.Questions, eating.id).trackerRef))
        assertLine(export, "- Recorded about: the day before, recorded the morning after since 2026-10-05; the day itself before.")
    }

    @Test fun aDayWithoutTrainingIsARestDayWhileTheWeekHasRestDaysLeftAndMissedAfter() {
        val export = export()
        assertLine(export, "| 2026-10-05 | Gym (50 min) | kept |")
        assertLine(export, "| 2026-10-06 |  | rest day |")
        assertLine(export, "| 2026-10-07 |  | rest day |")
        assertLine(export, "| 2026-10-08 |  | missed |")
    }

    @Test fun anOpenStartingWeightExportsTheStepWithoutInventingALoad() {
        fun plan(sets: Int): String {
            val gym = requireNotNull(state.activity).applyEdit(
                ActivityEdit.SetExerciseNumbers("bench_press", sets, 8..10, ExerciseWeight(null, 2.5), 8),
                today,
            )
            return export(state = state.copy(activity = gym))
        }
        assertTrue("Bench Press, 3 sets of 8 to 10 reps, steps of 2.5 kg" in plan(3))
        assertTrue("Bench Press, 1 set of 8 to 10 reps, steps of 2.5 kg" in plan(1))
    }

    /** A walk with no time logged, then a timed gym visit: the minutes stay with the gym. */
    @Test fun eachActivityOfADayKeepsItsOwnMinutes() {
        val walk = ActivityEntry("e-walk", "act_walk", "Walk", monday.toString(), 0L)
        val export = export(state = state.copy(activityEntries = listOf(walk, trained(monday))))
        assertLine(export, "| 2026-10-05 | Walk; Gym (50 min) | kept |")
    }

    @Test fun aCoveredMissStaysAMissThatWasProtected() {
        val export = export(history = listOf(MoDayRecord(LocalDate.parse("2026-10-09"), MoDayMark.Protected, coveredTrackers = setOf(ActivityTrackerRef))))
        assertLine(export, "| 2026-10-09 |  | missed, protected (token) |")
    }

    @Test fun aTimerWeekIsReadAgainstItsOwnWeeksGoal() {
        val export = export()
        assertTrue(export, export.lines().any { it.startsWith("| 2026-09-28 |") && "70 of 60" in it && it.endsWith("| kept |") })
        assertTrue(export, export.lines().any { it.startsWith("| 2026-10-05 |") && "90 of 120" in it && it.endsWith("| missed |") })
    }

    /**
     * Brush every day and Run three times a week: the goal lets each item say how often it is due,
     * and a day names what was ticked, never "all" while the week item was not done.
     */
    @Test fun aChecklistWithItsOwnTargetsSaysWhatEachAsksAndWhatWasDone() {
        val checklist = ChecklistConfiguration(
            id = "chk_habits",
            label = "Habits",
            icon = ViewIcon.Checklist,
            hue = ViewHue.Sky,
            checkpoints = listOf(Checkpoint("day", CheckpointTime.Fixed(LocalTime.of(9, 0)), remind = false)),
            items = listOf(ChecklistItem("itm_brush", "Brush"), ChecklistItem("itm_run", "Run", target = ChecklistTarget.PerWeek(3))),
        )
        val records = listOf(
            ChecklistDay(checklist.id, "2026-10-05", 1L, setOf("day/itm_brush", "day/itm_run")),
            ChecklistDay(checklist.id, "2026-10-06", 1L, setOf("day/itm_brush")),
        )
        val export = export(state = state.copy(checklists = listOf(checklist), checklistDays = records), views = listOf(TrackerRef(TrackerTypeId("checklist"), checklist.id)))
        assertLine(export, "- Goal: each item as often as stated beside it.")
        assertLine(export, "- Items: Brush (every day), Run (3 times a week).")
        assertLine(export, "| 2026-10-05 | all |  | kept |")
        assertTrue(export, export.lines().any { it.startsWith("| 2026-10-06 | Brush |  |") })
    }

    /** A tick stays in the export after its item's season is moved away from that day. */
    @Test fun aTickOutsideItsItemsSeasonIsStillNamed() {
        val checklist = ChecklistConfiguration(
            id = "chk_teeth",
            label = "Teeth",
            icon = ViewIcon.Checklist,
            hue = ViewHue.Sky,
            checkpoints = listOf(Checkpoint("day", CheckpointTime.Fixed(LocalTime.of(9, 0)), remind = false)),
            items = listOf(ChecklistItem("itm_brush", "Brush"), ChecklistItem("itm_floss", "Floss", months = setOf(java.time.Month.JANUARY))),
        )
        val records = listOf(ChecklistDay(checklist.id, "2026-10-06", 1L, setOf("day/itm_brush", "day/itm_floss")))
        val export = export(state = state.copy(checklists = listOf(checklist), checklistDays = records), views = listOf(TrackerRef(TrackerTypeId("checklist"), checklist.id)))
        assertTrue(export, export.lines().any { it.startsWith("| 2026-10-06 | Brush, Floss |") })
    }

    /** An item whose target changed is kept as two dated versions of one ID; its tick is named once. */
    @Test fun aTickOfAnItemWithSeveralVersionsIsNamedOnce() {
        val checklist = ChecklistConfiguration(
            id = "chk_teeth",
            label = "Teeth",
            icon = ViewIcon.Checklist,
            hue = ViewHue.Sky,
            checkpoints = listOf(Checkpoint("day", CheckpointTime.Fixed(LocalTime.of(9, 0)), remind = false)),
            items = listOf(
                ChecklistItem("itm_brush", "Brush", until = LocalDate.parse("2026-10-09")),
                ChecklistItem("itm_brush", "Brush", from = LocalDate.parse("2026-10-10"), target = ChecklistTarget.PerWeek(3)),
                ChecklistItem("itm_floss", "Floss"),
            ),
        )
        val records = listOf(ChecklistDay(checklist.id, "2026-10-06", 1L, setOf("day/itm_brush")))
        val export = export(state = state.copy(checklists = listOf(checklist), checklistDays = records), views = listOf(TrackerRef(TrackerTypeId("checklist"), checklist.id)))
        assertTrue(export, export.lines().any { it.startsWith("| 2026-10-06 | Brush | Floss |") })
    }

    /** A sick day takes a seventh off its week, as the timer's screen and its judgment read the week. */
    @Test fun aTimerWeekWithASickDayIsReadAgainstWhatTheWeekAsked() {
        val sick = HolidaySchedule(sickDays = listOf(DayRange(LocalDate.parse("2026-10-06"), LocalDate.parse("2026-10-06"))))
        val export = export(daysOff = sick)
        // 120 minutes less a seventh, rounded up.
        assertTrue(export, export.lines().any { it.startsWith("| 2026-10-05 |") && "90 of 103" in it })
    }

    @Test fun theWholeHistoryIsExportedHoweverOldItIs() {
        val export = export()
        assertTrue(export, export.startsWith("# Momentum export, 2026-03-02 to 2026-10-14"))
        assertLine(export, "| 2026-03-02 | Gym (50 min) | kept |")
    }
}
