package de.nicolasmahn.momentum.feature.statistics

import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.text.uiText
import de.nicolasmahn.momentum.core.time.calendarWeeksWindow
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.AboutDay
import de.nicolasmahn.momentum.domain.checklist.Checkpoint
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.checklist.ChecklistDay
import de.nicolasmahn.momentum.domain.checklist.ChecklistItem
import de.nicolasmahn.momentum.domain.checklist.Dated
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.holiday.DayRange
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.measurement.MeasurementRecord
import de.nicolasmahn.momentum.domain.measurement.testWeightMeasurement
import de.nicolasmahn.momentum.domain.questions.QuestionEntry
import de.nicolasmahn.momentum.domain.questions.testMadeQuestions
import de.nicolasmahn.momentum.feature.measurement.words
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The parts under a view's headline count the same days the headline does. */
class ViewStatisticsTest {
    /** A Saturday; the four weeks begin on Monday, 30 November. */
    private val today = LocalDate.parse("2026-12-26")
    private val window = calendarWeeksWindow(today.toString(), StatisticsRange.FourWeeks.weekCount)

    private val checklist = ChecklistConfiguration(
        id = "chk_care",
        label = "Care",
        icon = ViewIcon.Toothbrush,
        hue = ViewHue.Teal,
        checkpoints = listOf(Checkpoint("morning", CheckpointTime.Fixed(LocalTime.of(8, 0)), remind = false)),
        items = listOf(ChecklistItem("brush", "Brush"), ChecklistItem("vitamin", "Vitamin"), ChecklistItem("floss", "Floss", exceptionsOnly = Dated.always(true))),
    )

    @Test
    fun anItemCountsOnTheDaysItWasDueTheOneLeftOutMostFirst() {
        val days = listOf(ticked("2026-12-23", "brush", "vitamin"), ticked("2026-12-24", "brush"), ticked("2026-12-25", "brush", misses = setOf("floss")), ticked("2026-12-26", "brush"))

        val items = items(checklist, days, firstDay = "2026-12-23")

        // Today is not over: the brush already ticked counts, and neither of the others is known yet.
        assertEquals(listOf("Vitamin" to DaysOf(1, 3), "Floss" to DaysOf(2, 3), "Brush" to DaysOf(4, 4)), items.map { it.item to it.done })
        assertEquals(listOf(false, true, false), items.map { it.onlyMisses })
        assertEquals(1, items.single { it.onlyMisses }.missed)
        assertEquals(mapOf("2026-12-23" to true, "2026-12-24" to false, "2026-12-25" to false), items.first().days)
    }

    /** The calendar fills a day by how much of it was done, and leaves a day blank that nothing is known of yet. */
    @Test
    fun aDayIsAsFullAsWhatWasDoneOfIt() {
        val days = listOf(ticked("2026-12-23", "brush", "vitamin"), ticked("2026-12-24", "brush", misses = setOf("floss")))
        val shares = statistics(checklist, days, firstDay = "2026-12-23").shares

        assertEquals(setOf("2026-12-23", "2026-12-24", "2026-12-25"), shares.keys)
        assertEquals(1f, shares.getValue("2026-12-23"), 0f)
        assertEquals(1f / 3f, shares.getValue("2026-12-24"), 0.001f)
        // Nothing ticked, and nothing logged as missed.
        assertEquals(1f / 3f, shares.getValue("2026-12-25"), 0.001f)
    }

    @Test
    fun aSickDayCountsOnlyWhatWasDoneAnyway() {
        val sick = HolidaySchedule().withSickDays(DayRange(LocalDate.parse("2026-12-24"), LocalDate.parse("2026-12-24")))
        val items = items(checklist, listOf(ticked("2026-12-23", "brush", "vitamin"), ticked("2026-12-24", "brush")), firstDay = "2026-12-23", sick)
        assertEquals(mapOf("Brush" to DaysOf(2, 3), "Vitamin" to DaysOf(1, 2), "Floss" to DaysOf(2, 2)), items.associate { it.item to it.done })
    }

    /** Monday asks a look-back checklist for Sunday's record, so the first day of the range brings in the day before it. */
    @Test
    fun aChecklistAboutYesterdayCountsTheRecordsItsDaysAskFor() {
        val lookBack = checklist.copy(items = checklist.items.take(1), about = Dated.always(AboutDay.Yesterday))
        val days = listOf(ticked("2026-11-28", "brush"), ticked("2026-11-29", "brush"), ticked("2026-12-25", "brush"))
        // From 29 November to 25 December, the record today asks for.
        assertEquals(DaysOf(2, 27), items(lookBack, days, firstDay = "2026-11-28").single().done)
        // The 25th stays open until today is over.
        assertEquals(DaysOf(1, 26), items(lookBack, days.dropLast(1), firstDay = "2026-11-28").single().done)
    }

    /** The day it turns to yesterday asks for no record of its own, and leaves the day before as settled as Mo has it. */
    @Test
    fun aMissStaysOneOnTheDayTheChecklistTurnsToYesterday() {
        val turned = checklist.copy(items = checklist.items.take(1), about = Dated(listOf(Dated.Revision(AboutDay.Today), Dated.Revision(AboutDay.Yesterday, today))))
        assertEquals(DaysOf(1, 2), items(turned, listOf(ticked("2026-12-24", "brush")), firstDay = "2026-12-24").single().done)
    }

    /** On its first day nothing on it is settled, and it is a list of misses all the same. */
    @Test
    fun aListThatLogsMissesIsOneFromItsFirstDay() {
        val misses = checklist.copy(items = checklist.items.takeLast(1))
        assertEquals(emptyList<ChecklistItemDays>(), items(misses, emptyList(), firstDay = today.toString()))
        assertTrue(misses.logsMissesIn(window, HolidaySchedule()))
        assertFalse(checklist.copy(items = checklist.items.take(2)).logsMissesIn(window, HolidaySchedule()))
        // Monday asks one about yesterday for the Sunday before the range.
        val untilSunday = misses.copy(about = Dated.always(AboutDay.Yesterday), items = misses.items.map { it.copy(exceptionsOnly = Dated(listOf(Dated.Revision(true), Dated.Revision(false, LocalDate.parse("2026-11-30"))))) })
        assertTrue(untilSunday.logsMissesIn(window, HolidaySchedule()))
    }

    @Test
    fun answersAreThoseOfTheDaysAskedForAndNoRetiredOneReadsAsNotSure() {
        val asked = testMadeQuestions(about = AboutDay.Yesterday)
        fun entry(day: String, answer: String?) = QuestionEntry(day, asked.id, day, 1, answers = listOfNotNull(answer?.let { "qn_rest" to it }).toMap())
        val state = AppState(questions = listOf(asked), questionEntries = listOf(
            entry("2026-11-28", "a1"),
            entry("2026-11-29", "a2"),
            entry("2026-12-24", null),
            entry("2026-12-25", "a_retired"),
        ))

        val answers = state.questionAnswers(asked, window).single()

        assertEquals(mapOf("2026-11-29" to 1, "2026-12-24" to null), answers.days)
        assertEquals(listOf(0, 1, 0), listOf(0, 1, 2).map(answers::countOf))
        assertEquals(1, answers.countOf(null))
    }

    /** An older weight is told with its day; over a range that holds none it is not how things stand. */
    @Test
    fun aValueFromBeforeTheRangeIsToldWithItsDay() {
        val weight = testWeightMeasurement()
        val summary = measurementSummary(listOf(MeasurementRecord("2026-10-01", 1, 80.0)), weight, today.toString(), window)
        assertFalse(summary.loggedInRange)
        assertEquals(StatisticsAnswer(weight.words().value(80.0), uiText(R.string.statistics_last_logged_on, sinceText("2026-10-01", today))), summary.answer(weight.words(), today))
    }

    private fun items(checklist: ChecklistConfiguration, days: List<ChecklistDay>, firstDay: String, daysOff: HolidaySchedule = HolidaySchedule()) =
        statistics(checklist, days, firstDay, daysOff).items

    private fun statistics(checklist: ChecklistConfiguration, days: List<ChecklistDay>, firstDay: String, daysOff: HolidaySchedule = HolidaySchedule()) =
        AppState(checklists = listOf(checklist), checklistDays = days).checklistStatistics(checklist, window, today, daysOff, LocalDate.parse(firstDay))

    private fun ticked(day: String, vararg items: String, misses: Set<String> = emptySet()) =
        ChecklistDay(checklist.id, day, 1, items.mapTo(mutableSetOf()) { "morning/$it" }, misses.mapTo(mutableSetOf()) { "morning/$it" })
}
