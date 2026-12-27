package de.nicolasmahn.momentum.feature.statistics

import de.nicolasmahn.momentum.core.time.CalendarWeeksWindow
import de.nicolasmahn.momentum.core.time.isValidDateKey

/** One Monday-to-Sunday week and an amount of it: how often something was done, or how far. */
internal data class WeekAmount<T>(
    val mondayKey: String,
    val amount: T,
    /** Whether anything had ever been recorded by the end of this week. A week before that is no week without. */
    val started: Boolean,
    /** The week today is in, which is not over. */
    val running: Boolean,
)

/**
 * How often something was done, week by week. The average is over whole weeks: the week today is
 * in is not over and is told on its own, and the weeks before the first record are none of it. A
 * first week begun on its Friday counts as one week, so a single day never reads as every day.
 */
internal data class WeeklyFrequency(val weeks: List<WeekAmount<Int>>) {
    val total: Int = weeks.sumOf { it.amount }
    val thisWeek: Int = weeks.last().amount

    /** The average of the weeks that are over, or null until one is. */
    val aWeek: Double? = weeks.filter { it.started && !it.running }.takeIf { it.isNotEmpty() }?.map { it.amount }?.average()
}

/** [dateKeys] holds one key for each time; a day twice is two times. */
internal fun weeklyFrequency(dateKeys: Collection<String>, window: CalendarWeeksWindow): WeeklyFrequency =
    WeeklyFrequency(weekAmounts(dateKeys, { it }, window) { it.size })

/** The [window]'s weeks, oldest first, each with what [amountOf] makes of the records on its days up to today. */
internal fun <T, R> weekAmounts(
    records: Collection<T>,
    dateKey: (T) -> String,
    window: CalendarWeeksWindow,
    amountOf: (List<T>) -> R,
): List<WeekAmount<R>> {
    val first = records.map(dateKey).filter(::isValidDateKey).minOrNull()
    val byDay = window.groupVisible(records, dateKey)
    val weeks = window.dateKeys.chunked(DaysPerWeek)
    return weeks.mapIndexed { index, week ->
        WeekAmount(
            mondayKey = week.first(),
            amount = amountOf(week.flatMap { byDay[it].orEmpty() }),
            started = first != null && first <= week.last(),
            running = index == weeks.lastIndex,
        )
    }
}
