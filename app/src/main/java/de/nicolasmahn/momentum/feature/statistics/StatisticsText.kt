package de.nicolasmahn.momentum.feature.statistics

import de.nicolasmahn.momentum.feature.substances.label
import androidx.annotation.PluralsRes
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.format.DateStyle
import de.nicolasmahn.momentum.core.format.dateText
import de.nicolasmahn.momentum.core.format.durationText
import de.nicolasmahn.momentum.core.text.UiText
import de.nicolasmahn.momentum.core.text.joinedBy
import de.nicolasmahn.momentum.core.text.joinedWithAnd
import de.nicolasmahn.momentum.core.text.pluralText
import de.nicolasmahn.momentum.core.text.uiText
import de.nicolasmahn.momentum.domain.activity.WeightUnit
import de.nicolasmahn.momentum.feature.logactivity.gym.formatSetLoad
import de.nicolasmahn.momentum.feature.logactivity.gym.formatSetReps
import de.nicolasmahn.momentum.feature.measurement.MeasurementWords
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/** A page's answer: the number it leads with, and under it what puts that number in place. */
internal data class StatisticsAnswer(val value: UiText, val line: UiText? = null)

/** What a frequency counts: days something was done on, or every time it was. */
internal enum class FrequencyWords(@param:PluralsRes val inAll: Int, @param:PluralsRes val aWeek: Int, @param:PluralsRes val thisWeek: Int, @param:PluralsRes val soFar: Int) {
    Days(R.plurals.statistics_days, R.plurals.statistics_days_a_week, R.plurals.statistics_days_this_week, R.plurals.statistics_days_so_far),
    Times(R.plurals.statistics_times, R.plurals.statistics_times_a_week, R.plurals.statistics_times_this_week, R.plurals.statistics_times_so_far),
}

/**
 * "3.7 days a week", and "4 days so far this week"; while only the week under way holds any, that
 * week alone. What happens less than once a week is told by how often it was: a third of a time is
 * no answer.
 */
internal fun WeeklyFrequency.answer(words: FrequencyWords, range: StatisticsRange): StatisticsAnswer {
    return when (total) {
        0 -> StatisticsAnswer(nothingIn(range))
        thisWeek -> StatisticsAnswer(pluralText(words.thisWeek, thisWeek))
        else -> StatisticsAnswer(aWeek?.let { perWeek(it, words) } ?: pluralText(words.inAll, total), soFar(thisWeek) { pluralText(words.soFar, it) })
    }
}

/** What the week under way holds, which on its first days is often nothing yet. */
private fun soFar(thisWeek: Int, words: (Int) -> UiText): UiText = if (thisWeek > 0) words(thisWeek) else uiText(R.string.statistics_nothing_this_week)

/** An average in words, or null for one below a single time. */
internal fun perWeek(average: Double, words: FrequencyWords): UiText? = tenths(average).takeIf { it >= 1 }?.let { shown ->
    // Android picks a plural by a whole count, and "1.5" takes the plural of many as two does.
    pluralText(words.aWeek, if (shown == 1.0) 1 else 2, UiText.Number(shown))
}

internal fun nothingIn(range: StatisticsRange): UiText = uiText(R.string.statistics_nothing_in_range, uiText(range.spokenLabel))

internal fun daysOf(days: DaysOf): UiText = pluralText(R.plurals.statistics_days_of, days.of, days.days, days.of)

/** "24 of 26 days", with the settled days of this week, or how far the week under way is for a weekly amount. */
internal fun FeatureConsistency.answer(line: UiText? = null): StatisticsAnswer = when {
    countedSoFar == 0 -> StatisticsAnswer(uiText(R.string.statistics_nothing_yet))
    else -> StatisticsAnswer(daysOf(DaysOf(keptSoFar, countedSoFar)), line)
}

/** "2 h 10 min a week", and "45 min so far this week", by the same rules as a frequency. */
internal fun TimerStatistics.answer(range: StatisticsRange): StatisticsAnswer {
    val average = aWeek?.roundToInt()?.takeIf { it > 0 }
    return when (total) {
        0 -> StatisticsAnswer(nothingIn(range))
        thisWeek -> StatisticsAnswer(uiText(R.string.statistics_duration_this_week, durationText(thisWeek)))
        else -> StatisticsAnswer(
            average?.let { uiText(R.string.statistics_duration_a_week, durationText(it)) } ?: durationText(total),
            soFar(thisWeek) { uiText(R.string.statistics_duration_so_far, durationText(it)) },
        )
    }
}

/**
 * Days without, while the range holds one; a person who only logs uses has none to show, and is
 * told the days with one. Days nobody logged are never counted as either.
 */
internal fun SubstanceStatistics.answer(range: StatisticsRange): StatisticsAnswer = when {
    logged == 0 -> StatisticsAnswer(nothingIn(range))
    without > 0 -> StatisticsAnswer(
        only?.let { pluralText(R.plurals.statistics_days_without_these, without, without, it.map { substance -> substance.label() }.joinedWithAnd()) }
            ?: pluralText(R.plurals.statistics_days_without, without),
    )
    else -> StatisticsAnswer(pluralText(R.plurals.statistics_days_with_use, withUse))
}

/**
 * What was logged last, which a person knows from the scale, then the trend and how far that moved
 * over the range. A value from before the range is told with its day, for it is not how things stand.
 */
internal fun MeasurementSummary.answer(words: MeasurementWords, today: LocalDate): StatisticsAnswer {
    val logged = last ?: return StatisticsAnswer(uiText(R.string.statistics_nothing_yet))
    if (!loggedInRange) return StatisticsAnswer(words.value(logged.value), uiText(R.string.statistics_last_logged_on, sinceText(logged.dateKey, today)))
    val line = listOfNotNull(
        latestValue?.takeIf { window.smoothed }?.let(words::trend),
        change?.let { comparedWith(it, words.value(abs(it)), window.trendPoints.first().dateKey, today) },
    )
    return StatisticsAnswer(words.value(logged.value), line.takeIf { it.isNotEmpty() }?.joinedBy(", "))
}

/** "0.6 kg less than on 4 Jan": how far something moved, never whether that is good. */
private fun comparedWith(change: Double, amount: UiText, dateKey: String, today: LocalDate): UiText {
    val since = sinceText(dateKey, today)
    return when {
        abs(change) < ShownDifference -> uiText(R.string.statistics_same_as_on, since)
        change < 0 -> uiText(R.string.statistics_less_than_on, amount, since)
        else -> uiText(R.string.statistics_more_than_on, amount, since)
    }
}

/** The number of one workout: "62.5 kg", or "12 reps" for an exercise without weight. */
internal fun ExerciseProgress.valueText(workout: ExerciseWorkout, unit: WeightUnit): UiText =
    if (byWeight) formatSetLoad(valueOf(workout), unit) else repsText(valueOf(workout))

private fun repsText(reps: Double): UiText = pluralText(R.plurals.activity_gym_reps, if (reps == 1.0) 1 else 2, formatSetReps(reps))

/** A day a number is compared with: the year is said only where the day could be mistaken for one of this year. */
internal fun sinceText(dateKey: String, today: LocalDate): UiText =
    dateText(dateKey, if (LocalDate.parse(dateKey) > today.minusMonths(MonthsWithoutAYear)) DateStyle.DayMonth else DateStyle.DayMonthYear)

/** Each week of a chart with its number, the newest first, as far back as one listens to. */
internal fun <T> List<WeekAmount<T>>.spoken(amount: (T) -> UiText): UiText =
    filter { it.started || it.running }.reversed().take(SpokenWeeks).map { week -> listOf(week.name, amount(week.amount)).joinedBy(": ") }.joinedBy(", ")

/** One week of a chart on its own: "3 times", and under it which week that was. */
internal fun <T> WeekAmount<T>.answer(amount: (T) -> UiText): StatisticsAnswer = StatisticsAnswer(amount(this.amount), name)

private val WeekAmount<*>.name: UiText
    get() = if (running) uiText(R.string.statistics_axis_this_week) else uiText(R.string.statistics_week_of, dateText(mondayKey, DateStyle.DayMonth))

/** The streak calendar in words. It speaks of protection, never of anything done. */
internal fun StreakCalendar.spokenSummary(range: StatisticsRange): UiText {
    val parts = buildList {
        add(pluralText(R.plurals.statistics_streak_kept, keptDays))
        if (frozenDays > 0) add(pluralText(R.plurals.statistics_streak_frozen, frozenDays))
        if (protectedDays > 0) add(pluralText(R.plurals.statistics_streak_protected, protectedDays))
        if (missedDays > 0) add(pluralText(R.plurals.statistics_streak_missed, missedDays))
        if (restarts > 0) add(pluralText(R.plurals.statistics_streak_restarts, restarts))
    }
    return uiText(R.string.statistics_streak_summary, uiText(range.spokenLabel), parts.joinedBy(", "))
}

private fun tenths(value: Double): Double = (value * 10).roundToInt() / 10.0

/** Less than any number on screen can show. */
private const val ShownDifference = 0.005
private const val MonthsWithoutAYear = 11L
private const val SpokenWeeks = 13
