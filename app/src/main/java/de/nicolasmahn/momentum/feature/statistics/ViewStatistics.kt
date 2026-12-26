package de.nicolasmahn.momentum.feature.statistics

import de.nicolasmahn.momentum.core.time.CalendarWeeksWindow
import de.nicolasmahn.momentum.core.time.isValidDateKey
import de.nicolasmahn.momentum.core.time.parseDateKey
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.checklist.ChecklistRecords
import de.nicolasmahn.momentum.domain.checklist.DayRecord
import de.nicolasmahn.momentum.domain.checklist.dueOn
import de.nicolasmahn.momentum.domain.checklist.exceptionsOnlyTicks
import de.nicolasmahn.momentum.domain.checklist.progressOn
import de.nicolasmahn.momentum.domain.checklist.recordJudgedOn
import de.nicolasmahn.momentum.domain.checklist.WeekStanding
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.measurement.MeasurementRecord
import de.nicolasmahn.momentum.domain.questions.QuestionsConfiguration
import de.nicolasmahn.momentum.domain.questions.answerOn
import de.nicolasmahn.momentum.domain.time.TimeConfiguration
import java.time.LocalDate

/** Some of the days that could have been: "25 of 26 days". */
internal data class DaysOf(val days: Int, val of: Int)

internal fun AppState.measurementRecords(measurementId: String): List<MeasurementRecord> =
    measurementLogs.filter { it.measurementId == measurementId }.map { MeasurementRecord(it.dateKey, it.timestampMillis, it.value) }

/**
 * On how many days of the range something was recorded, of those since the first record. Today
 * counts once it holds one: until then it is not over.
 */
internal fun recordedDays(dateKeys: Collection<String>, window: CalendarWeeksWindow): DaysOf {
    val recorded = dateKeys.toSet()
    val first = recorded.filter(::isValidDateKey).minOrNull() ?: return DaysOf(0, 0)
    val today = window.visibleDateKeys.max()
    val days = window.visibleDateKeys.filter { it >= first && (it != today || it in recorded) }
    return DaysOf(days.count { it in recorded }, days.size)
}

/** One item of a checklist, at one of its checkpoints where it has several: how often it was done of how often it was due. */
internal data class ChecklistItemDays(
    val item: String,
    val checkpoint: String?,
    val done: DaysOf,
    /** Whether only its misses are logged: it was then never ticked, so it is told by its misses. */
    val onlyMisses: Boolean,
) {
    val missed: Int get() = done.of - done.days
}

/**
 * How each item went over the range, the one left out most often first. The days are those whose
 * records the range's own days ask for, so an item's days are the days the view was judged on. A
 * day only counts what was due on it; one that is not over, or was spent sick, only what was done
 * anyway.
 */
internal fun AppState.checklistItemDays(
    checklist: ChecklistConfiguration,
    window: CalendarWeeksWindow,
    today: LocalDate,
    daysOff: HolidaySchedule,
    /** The first day the checklist asked for anything. */
    firstDay: LocalDate?,
): List<ChecklistItemDays> {
    if (firstDay == null) return emptyList()
    val recorded = checklistDays.filter { it.checklistId == checklist.id }.associate { it.dateKey to it.record }
    val records = ChecklistRecords { recorded[it.toString()] ?: DayRecord() }

    data class Place(val itemId: String, val checkpointId: String?)
    val due = mutableMapOf<Place, Int>()
    val done = mutableMapOf<Place, Int>()
    val onlyMisses = mutableSetOf<Place>()
    window.visibleDateKeys.mapNotNull(::parseDateKey).forEach { dueDay ->
        val day = checklist.recordJudgedOn(dueDay)?.takeIf { it >= firstDay } ?: return@forEach
        val progress = checklist.progressOn(day, records, daysOff)
        val settled = dueDay < today && !daysOff.isSick(day) && !daysOff.isSick(dueDay)
        fun count(place: Place, kept: Boolean) {
            if (!kept && !settled) return
            due.merge(place, 1, Int::plus)
            if (kept) done.merge(place, 1, Int::plus)
        }
        val ofTheWeek = progress.weekItems.associateBy { it.item.id }
        progress.checkpoints.forEach { point ->
            point.due.filter { it.id !in ofTheWeek }.forEach { item ->
                val place = Place(item.id, point.checkpoint.id)
                if (item in point.exceptionsOnly) onlyMisses += place else onlyMisses -= place
                // Assumed is not yet known on a day that is not over.
                count(place, kept = item !in point.unmet && (item !in point.exceptionsOnly || settled))
            }
        }
        // An item due some days a week is answered at any one of its checkpoints.
        ofTheWeek.values.filter { it.countsToday }.forEach { week -> count(Place(week.item.id, null), kept = week.standing == WeekStanding.Done) }
    }
    val itemOrder = checklist.items.withIndex().associate { (index, item) -> item.id to index }
    val several = due.keys.groupingBy { it.itemId }.eachCount()
    return due.entries
        .sortedWith(
            compareBy<Map.Entry<Place, Int>> { (place, asked) -> (done[place] ?: 0).toDouble() / asked }
                .thenBy { itemOrder[it.key.itemId] ?: Int.MAX_VALUE },
        )
        .map { (place, asked) ->
            ChecklistItemDays(
                item = checklist.items.first { it.id == place.itemId }.label,
                checkpoint = checklist.checkpoints.firstOrNull { it.id == place.checkpointId }?.label?.takeIf { several.getValue(place.itemId) > 1 },
                done = DaysOf(done[place] ?: 0, asked),
                onlyMisses = place in onlyMisses,
            )
        }
}

/** Whether the range has a day on which the list logs misses. Such a day can be kept without anything done, so its days are not said to be "done". */
internal fun ChecklistConfiguration.logsMissesIn(window: CalendarWeeksWindow, daysOff: HolidaySchedule): Boolean =
    window.visibleDateKeys.mapNotNull { key -> parseDateKey(key)?.let { recordJudgedOn(it) } }.any { dueOn(it, daysOff).exceptionsOnlyTicks.isNotEmpty() }

/** The minutes of each week of a time view. */
internal data class TimerStatistics(
    val weeks: List<WeekAmount<Int>>,
    /** What a week asks, where every week of the range asked the same; null while they differ. */
    val goal: Int?,
) {
    val total: Int = weeks.sumOf { it.amount }
    val thisWeek: Int get() = weeks.last().amount

    /** The average of the weeks that are over, or null until one is. */
    val aWeek: Double? = weeks.filter { it.started && !it.running }.takeIf { it.isNotEmpty() }?.map { it.amount }?.average()
}

internal fun AppState.timerStatistics(view: TimeConfiguration, window: CalendarWeeksWindow, daysOff: HolidaySchedule): TimerStatistics {
    val weeks = weekAmounts(timeLogs.filter { it.viewId == view.id }, { it.dateKey }, window) { logs -> logs.sumOf { it.minutes ?: 0 } }
    val goals = weeks.filter { it.started || it.running }.map { view.weekAsks(LocalDate.parse(it.mondayKey), daysOff) }.distinct()
    return TimerStatistics(weeks, goals.singleOrNull())
}

/** How often each answer of one question was given. */
internal data class AnswerCounts(
    val questionId: String,
    /** One count for each answer, in the question's order. */
    val answers: List<Int>,
    /** The entries that left it open. An answer the question no longer has is neither that nor one of [answers]. */
    val notSure: Int,
) {
    val total: Int get() = answers.sum() + notSure
}

/** The answers of the entries the range's days ask for, which are the days the view was judged on. */
internal fun AppState.answerCounts(view: QuestionsConfiguration, window: CalendarWeeksWindow): List<AnswerCounts> {
    val days = window.visibleDateKeys.mapNotNull(::parseDateKey).mapNotNullTo(mutableSetOf()) { view.recordJudgedOn(it)?.toString() }
    val entries = questionEntries.filter { it.viewId == view.id && it.dateKey in days }
    return view.scales.map { scale ->
        val given = entries.map { it.answerOn(scale) }
        AnswerCounts(scale.questionId, answers = scale.answerIds.map { id -> given.count { it == id } }, notSure = entries.count { scale.questionId !in it.answers })
    }
}
