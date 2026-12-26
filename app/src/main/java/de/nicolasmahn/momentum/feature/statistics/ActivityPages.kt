package de.nicolasmahn.momentum.feature.statistics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.format.DateStyle
import de.nicolasmahn.momentum.core.format.dateText
import de.nicolasmahn.momentum.core.format.formatFixedDecimals
import de.nicolasmahn.momentum.core.locale.currentLocale
import de.nicolasmahn.momentum.core.text.UiText
import de.nicolasmahn.momentum.core.text.joinedBy
import de.nicolasmahn.momentum.core.text.pluralText
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.text.uiText
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.core.ui.MiniBars
import de.nicolasmahn.momentum.core.ui.MiniLine
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumNumberCard
import de.nicolasmahn.momentum.core.ui.ValueBars
import de.nicolasmahn.momentum.core.ui.ValueLine
import de.nicolasmahn.momentum.core.ui.ValuePoint
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.DistanceUnit
import de.nicolasmahn.momentum.domain.activity.activityRules
import de.nicolasmahn.momentum.feature.logactivity.gym.formatExerciseSets
import de.nicolasmahn.momentum.feature.logactivity.identityOf
import de.nicolasmahn.momentum.feature.logactivity.route.DistanceDecimals
import de.nicolasmahn.momentum.feature.logactivity.route.RecordedRoute
import de.nicolasmahn.momentum.feature.logactivity.route.RouteOutline
import de.nicolasmahn.momentum.feature.logactivity.route.distanceText
import de.nicolasmahn.momentum.feature.logactivity.route.formatClock
import de.nicolasmahn.momentum.feature.logactivity.route.secondsPer
import de.nicolasmahn.momentum.feature.logactivity.route.summary
import de.nicolasmahn.momentum.feature.logactivity.route.words
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** How often anything active was done, on which days, and every activity it was made of. */
@Composable
internal fun ActivityPage(state: AppState, period: Period, choice: @Composable () -> Unit, onOpen: (StatisticsPage) -> Unit) {
    val rules = state.activityRules
    val activity = remember(state.sessions, state.activityEntries, rules, period.window) { activitySummary(state, period.window) }
    val routes = remember(state.activityEntries, rules, period.window) {
        activity.kinds.associate { (kind, _) -> kind.activityId to state.oneActivityStatistics(kind.activityId, period.window).routes }
    }
    val total = activity.frequency.total
    StatisticsPanes(
        testTag = "statistics_page_activity",
        choice = choice,
        leading = {
            AnswerHeadline(activity.frequency.answer(FrequencyWords.Days, period.range))
            ActivityCalendarGrid(
                days = activity.days,
                configuration = rules,
                rowHeight = period.range.calendarRowHeight,
                description = pluralStringResource(R.plurals.statistics_active_days, total, total, stringResource(period.range.spokenLabel)),
                reveal = rememberReveal(period.range),
            )
        },
    ) {
        if (activity.kinds.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(CardSpacing)) {
            activity.kinds.forEach { (kind, frequency) ->
                val distance = routes[kind.activityId]?.weeks?.sumOf { it.amount }?.takeIf { it.signum() > 0 }
                MomentumNumberCard(
                    title = kind.label,
                    value = if (frequency.total == 0) {
                        nothingIn(period.range).resolve()
                    } else {
                        listOfNotNull(pluralText(R.plurals.statistics_times, frequency.total), distance?.let { distanceText(it, rules.distanceUnit) }).joinedBy(", ").resolve()
                    },
                    onClick = { onOpen(StatisticsPage.Activity(kind.activityId)) },
                    testTag = "statistics_open_activity_${kind.activityId}",
                    identity = rules.identityOf(kind.activityId),
                    picture = { size -> MiniBars(frequency.weeks.map { it.amount.toDouble() }.inFewBars(), rules.identityOf(kind.activityId).colors, size) },
                )
            }
        }
    }
}

/**
 * One activity by what it records: its distance and speed where it records routes, its weights
 * where it logs sets, and for any other how often it was done and on which days.
 */
@Composable
internal fun OneActivityPage(state: AppState, activityId: String, period: Period, choice: @Composable () -> Unit, onOpen: (StatisticsPage) -> Unit) {
    val rules = state.activityRules
    val unit = rules.distanceUnit
    val activity = remember(state.sessions, state.activityEntries, rules, activityId, period.window) { state.oneActivityStatistics(activityId, period.window) }
    val routes = activity.routes
    StatisticsPanes(
        testTag = "statistics_page_one_activity",
        choice = choice,
        leading = {
            if (routes != null && routes.weeks.any { it.amount.signum() > 0 }) {
                AnswerHeadline(routes.answer(unit))
                Captioned(stringResource(if (unit == DistanceUnit.Kilometers) R.string.statistics_kilometers_a_week else R.string.statistics_miles_a_week)) {
                    val locale = currentLocale()
                    ValueBars(
                        bars = routes.weeks.valueBars(value = BigDecimal::toDouble, text = { formatFixedDecimals(it.toDouble(), DistanceDecimals, locale) }),
                        description = routes.weeks.spoken { distanceText(it, unit) }.resolve(),
                        modifier = Modifier.testTag("statistics_distance_weeks"),
                    )
                }
                PaceLine(routes, unit, period)
            } else {
                AnswerHeadline(activity.frequency.answer(FrequencyWords.Times, period.range))
                if (activity.frequency.total > 0) ValueBars(
                    bars = activity.frequency.weeks.valueBars(value = Int::toDouble, text = { it.toString() }),
                    description = activity.frequency.weeks.spoken { pluralText(R.plurals.statistics_times, it) }.resolve(),
                    modifier = Modifier.testTag("statistics_times_weeks"),
                    height = LowBars,
                )
            }
        },
    ) {
        if (routes != null) {
            RouteFacts(routes, activity.frequency, unit)
        } else if (activity.exercises.isEmpty() && activity.frequency.total > 0) {
            ActivityCalendarGrid(
                days = activity.days,
                configuration = rules,
                rowHeight = period.range.calendarRowHeight,
                description = pluralStringResource(R.plurals.statistics_active_days, activity.days.count { it.kinds.isNotEmpty() }, activity.days.count { it.kinds.isNotEmpty() }, stringResource(period.range.spokenLabel)),
                reveal = rememberReveal(period.range),
            )
        }
        if (activity.exercises.isNotEmpty()) {
            Captioned(stringResource(R.string.statistics_exercises), spacing = CardSpacing) {
                activity.exercises.forEach { exercise ->
                    MomentumNumberCard(
                        title = exercise.label,
                        value = exercise.valueText(exercise.latest, rules.weightUnit).resolve(),
                        line = exercise.changeText(rules.weightUnit, period.today).resolve(),
                        onClick = { onOpen(StatisticsPage.Exercise(activityId, exercise.exerciseId)) },
                        testTag = "statistics_open_exercise_${exercise.exerciseId}",
                        picture = { size -> MiniLine(exercise.workouts.map(exercise::valueOf), LocalViewColors.current, size) },
                    )
                }
            }
        }
        if (routes != null) RecordingList(routes.all, unit, period.today, onOpen)
    }
}

/** This week's distance and last week's beside it: the progress a person asks for, told without judging it. */
private fun RouteStatistics.answer(unit: DistanceUnit): StatisticsAnswer {
    val last = lastWeek.takeIf { it.started }?.let { uiText(R.string.statistics_distance_last_week, distanceText(it.amount, unit)) }
    val nothingYet = uiText(R.string.statistics_nothing_this_week)
    return if (thisWeek.signum() > 0) StatisticsAnswer(uiText(R.string.statistics_distance_this_week, distanceText(thisWeek, unit)), last) else StatisticsAnswer(nothingYet, last)
}

/** The time per kilometre of each recording over the range, turned so that a faster one stands higher. */
@Composable
private fun PaceLine(routes: RouteStatistics, unit: DistanceUnit, period: Period) {
    if (routes.inRange.size < 2) return
    fun paceOf(recorded: RecordedRoute) = secondsPer(unit, requireNotNull(recorded.secondsPerKilometer))
    val start = LocalDate.parse(period.window.dateKeys.first())
    val length = ChronoUnit.DAYS.between(start, period.today).coerceAtLeast(1)
    val first = routes.inRange.first()
    val last = routes.inRange.last()
    Captioned(stringResource(if (unit == DistanceUnit.Kilometers) R.string.statistics_time_per_kilometer else R.string.statistics_time_per_mile)) {
        ValueLine(
            points = routes.inRange.map { ValuePoint(place = ChronoUnit.DAYS.between(start, LocalDate.parse(it.entry.dateKey)).toFloat() / length, value = paceOf(it).toDouble()) },
            firstText = formatClock(paceOf(first)),
            lastText = formatClock(paceOf(last)),
            firstLabel = dateText(first.entry.dateKey, DateStyle.DayMonth).resolve(),
            lastLabel = dateText(last.entry.dateKey, DateStyle.DayMonth).resolve(),
            description = routes.inRange.reversed().take(SpokenValues).map { recorded ->
                listOf(dateText(recorded.entry.dateKey, DateStyle.DayMonth), uiText(R.string.activity_route_pace, formatClock(paceOf(recorded)))).joinedBy(": ")
            }.joinedBy(", ").resolve(),
            modifier = Modifier.testTag("statistics_pace_line"),
            lowerIsHigher = true,
        )
    }
}

@Composable
private fun RouteFacts(routes: RouteStatistics, frequency: WeeklyFrequency, unit: DistanceUnit) {
    if (routes.inRange.isEmpty()) return
    @Composable
    fun best(name: String, best: RouteBest?) {
        if (best != null) FactLine(name, stringResource(R.string.activity_route_pace, formatClock(best.seconds)), dateText(best.recorded.entry.dateKey, DateStyle.DayMonth).resolve())
    }
    FactLines {
        frequency.aWeek?.let { perWeek(it, FrequencyWords.Times) }?.let { FactLine(stringResource(R.string.statistics_how_often), it.resolve()) }
        routes.longest?.let { FactLine(stringResource(R.string.statistics_longest), distanceText(it.meters, unit).resolve(), dateText(it.entry.dateKey, DateStyle.DayMonth).resolve()) }
        best(stringResource(unit.words.fastestOne), routes.fastestOne)
        best(stringResource(unit.words.fastestFew, unit.fewInARow), routes.fastestFew)
    }
}

/** Every recording there is, whatever the range: this is where an old one is found again. */
@Composable
private fun RecordingList(recordings: List<RecordedRoute>, unit: DistanceUnit, today: LocalDate, onOpen: (StatisticsPage) -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    Captioned(stringResource(R.string.statistics_all_recordings), spacing = CardSpacing) {
        (if (all) recordings else recordings.take(FirstRecordings)).forEach { recorded ->
            MomentumNumberCard(
                title = dateText(recorded.entry.dateKey, if (LocalDate.parse(recorded.entry.dateKey) > today.minusMonths(11)) DateStyle.WeekdayDayMonth else DateStyle.DayMonthYear).resolve(),
                value = recorded.summary(unit).resolve(),
                line = recorded.secondsPerKilometer?.let { stringResource(unit.words.timePer) + " " + stringResource(R.string.activity_route_pace, formatClock(secondsPer(unit, it))) },
                onClick = { onOpen(StatisticsPage.Recording(recorded.entry.id)) },
                testTag = "statistics_open_recording_${recorded.entry.id}",
                picture = { size -> RouteOutline(recorded.route, LocalViewColors.current, size) },
            )
        }
        if (!all && recordings.size > FirstRecordings) {
            MomentumButton(
                text = stringResource(R.string.statistics_show_all, recordings.size),
                onClick = { all = true },
                modifier = Modifier.fillMaxWidth(),
                variant = MomentumButtonVariant.Secondary,
                testTag = "statistics_show_all_recordings",
            )
        }
    }
}

/** Whether one exercise's weight has been going up: its heaviest set of each workout, and the workouts themselves. */
@Composable
internal fun ExercisePage(state: AppState, page: StatisticsPage.Exercise, period: Period, choice: @Composable () -> Unit) {
    val unit = state.activityRules.weightUnit
    val exercise = remember(state.sessions, state.activityRules, page, period.window) {
        state.exerciseProgress(page.activityId, period.window).firstOrNull { it.exerciseId == page.exerciseId }
    }
    var all by rememberSaveable(period.range) { mutableStateOf(false) }
    StatisticsPanes(
        testTag = "statistics_page_exercise",
        choice = choice,
        leading = {
            if (exercise == null) {
                AnswerHeadline(StatisticsAnswer(nothingIn(period.range)))
            } else {
                AnswerHeadline(StatisticsAnswer(exercise.valueText(exercise.latest, unit), exercise.changeText(unit, period.today)))
                if (exercise.workouts.size > 1) ExerciseLine(exercise, state, period)
            }
        },
    ) {
        if (exercise != null) FactLines {
            val newestFirst = exercise.all.reversed()
            (if (all) newestFirst else newestFirst.take(FirstWorkouts)).forEach { workout ->
                FactLine(dateText(workout.dateKey).resolve(), formatExerciseSets(workout.sets, unit).resolve())
            }
            if (!all && newestFirst.size > FirstWorkouts) {
                MomentumButton(
                    text = stringResource(R.string.statistics_show_all, newestFirst.size),
                    onClick = { all = true },
                    modifier = Modifier.fillMaxWidth(),
                    variant = MomentumButtonVariant.Secondary,
                    testTag = "statistics_show_all_workouts",
                )
            }
        }
    }
}

@Composable
private fun ExerciseLine(exercise: ExerciseProgress, state: AppState, period: Period) {
    val unit = state.activityRules.weightUnit
    val start = LocalDate.parse(period.window.dateKeys.first())
    val length = ChronoUnit.DAYS.between(start, period.today).coerceAtLeast(1)
    val first = exercise.workouts.first()
    val last = exercise.latest
    Captioned(stringResource(if (exercise.byWeight) R.string.statistics_heaviest_sets else R.string.statistics_most_reps)) {
        ValueLine(
            points = exercise.workouts.map { ValuePoint(place = ChronoUnit.DAYS.between(start, LocalDate.parse(it.dateKey)).toFloat() / length, value = exercise.valueOf(it)) },
            firstText = exercise.valueText(first, unit).resolve(),
            lastText = exercise.valueText(last, unit).resolve(),
            firstLabel = dateText(first.dateKey, DateStyle.DayMonth).resolve(),
            lastLabel = dateText(last.dateKey, DateStyle.DayMonth).resolve(),
            description = exercise.workouts.reversed().take(SpokenValues).map { workout ->
                listOf<UiText>(dateText(workout.dateKey, DateStyle.DayMonth), exercise.valueText(workout, unit)).joinedBy(": ")
            }.joinedBy(", ").resolve(),
            modifier = Modifier.testTag("statistics_exercise_line"),
        )
    }
}

/** A year of weeks is too fine for a button's picture, so there several stand together in one bar. */
internal fun List<Double>.inFewBars(): List<Double> = if (size <= MostMiniBars) this else chunked((size + MostMiniBars - 1) / MostMiniBars).map { it.sum() }

private const val MostMiniBars = 13
private const val FirstRecordings = 5
private const val FirstWorkouts = 8
private const val SpokenValues = 13
private val LowBars = 56.dp
