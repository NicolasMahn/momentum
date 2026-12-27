package de.nicolasmahn.momentum.feature.statistics

import androidx.compose.ui.semantics.clearAndSetSemantics
import de.nicolasmahn.momentum.feature.logactivity.gym.symbol
import androidx.compose.ui.semantics.semantics
import kotlin.math.roundToLong
import kotlin.math.roundToInt
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.graphicsLayer
import de.nicolasmahn.momentum.domain.activity.WeightUnit
import androidx.compose.material3.Text
import de.nicolasmahn.momentum.core.ui.MomentumTabs
import androidx.compose.material3.MaterialTheme
import de.nicolasmahn.momentum.core.ui.GoalBars
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import de.nicolasmahn.momentum.core.ui.MomentumChoiceTile
import de.nicolasmahn.momentum.core.ui.MomentumChoiceTileRow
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
import de.nicolasmahn.momentum.core.text.UiText
import de.nicolasmahn.momentum.core.text.joinedBy
import de.nicolasmahn.momentum.core.text.pluralText
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.text.uiText
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumNumberCard
import de.nicolasmahn.momentum.core.ui.countingSteps
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.DistanceUnit
import de.nicolasmahn.momentum.domain.activity.activityRules
import de.nicolasmahn.momentum.feature.logactivity.identityOf
import de.nicolasmahn.momentum.feature.logactivity.route.RecordedRoute
import de.nicolasmahn.momentum.feature.logactivity.route.RouteOutline
import de.nicolasmahn.momentum.feature.logactivity.route.distanceText
import de.nicolasmahn.momentum.feature.logactivity.route.formatClock
import de.nicolasmahn.momentum.feature.logactivity.route.secondsPer
import de.nicolasmahn.momentum.feature.logactivity.route.summary
import de.nicolasmahn.momentum.feature.logactivity.route.words
import java.math.BigDecimal
import java.time.LocalDate

/** How often anything active was done, on which days, and every activity it was made of. */
@Composable
internal fun ActivityPage(state: AppState, period: Period, choice: @Composable () -> Unit, onOpen: (StatisticsPage) -> Unit) {
    val rules = state.activityRules
    val activity = remember(state.sessions, state.activityEntries, rules, period.window) { activitySummary(state, period.window) }
    val distances = remember(state.activityEntries, rules, period.window) {
        activity.kinds.associate { (kind, _) -> kind.activityId to state.oneActivityStatistics(kind.activityId, period.window).routes?.weeks?.sumOf { it.amount } }
    }
    StatisticsPanes(
        testTag = "statistics_page_activity",
        choice = choice,
        leading = {
            AnswerHeadline(activity.frequency.answer(FrequencyWords.Days, period.range))
            ActivityDays(activity.days, state, period)
        },
    ) {
        if (activity.kinds.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(CardSpacing)) {
            activity.kinds.forEach { (kind, frequency) ->
                val distance = distances[kind.activityId]?.takeIf { it.signum() > 0 }
                val shares = frequency.goalShares { monday -> rules.timesPlanned(kind.activityId, monday) }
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
                    // Without a goal there is nothing a bar could be full of.
                    picture = shares?.let { { size -> GoalBars(it, rules.identityOf(kind.activityId).colors, size) } },
                )
            }
        }
    }
}

@Composable
private fun ActivityDays(days: List<ActivityCalendarDay>, state: AppState, period: Period) {
    val active = days.count { it.kinds.isNotEmpty() }
    ActivityCalendarGrid(
        days = days,
        configuration = state.activityRules,
        rowHeight = period.range.calendarRowHeight,
        description = pluralStringResource(R.plurals.statistics_active_days, active, active, stringResource(period.range.spokenLabel)),
        reveal = rememberReveal(period.range),
    )
}

/**
 * One activity by what it records: its distance and speed where it records routes, how often and
 * how heavy where it logs sets, and for any other the days it was done.
 */
@Composable
internal fun OneActivityPage(state: AppState, activityId: String, period: Period, choice: @Composable () -> Unit, onOpen: (StatisticsPage) -> Unit) {
    val rules = state.activityRules
    val activity = remember(state.sessions, state.activityEntries, rules, activityId, period.window) { state.oneActivityStatistics(activityId, period.window) }
    val routes = activity.routes
    StatisticsPanes(
        testTag = "statistics_page_one_activity",
        choice = choice,
        leading = {
            when {
                routes != null -> RouteProgress(routes, rules.distanceUnit, period)
                activity.exercises.isNotEmpty() -> TimesAWeek(activity, period)
                else -> {
                    AnswerHeadline(activity.frequency.answer(FrequencyWords.Times, period.range))
                    if (activity.frequency.total > 0) ActivityDays(activity.days, state, period)
                }
            }
        },
    ) {
        if (activity.exercises.isNotEmpty()) Exercises(activity.exercises, rules.weightUnit, period)
        if (routes != null) RecordingList(routes.all, rules.distanceUnit, period.today, onOpen)
    }
}

/** How often a week, beside how often the week's plan has it. */
@Composable
private fun TimesAWeek(activity: OneActivityStatistics, period: Period) {
    val picked = rememberPicked(period)
    val times: (Int) -> UiText = { pluralText(R.plurals.statistics_times, it) }
    AnswerHeadline(activity.frequency.answer(FrequencyWords.Times, period.range), picked.value?.let { activity.frequency.weeks[it] }?.answer(times))
    WeekChart(
        weeks = activity.frequency.weeks.map { it.amount.toDouble() },
        period = period,
        steps = countingSteps(1.0),
        number = { it.roundToInt().toString() },
        description = activity.frequency.weeks.spoken(times).resolve(),
        picked = picked,
        testTag = "statistics_times_weeks",
        goal = activity.goal?.toDouble(),
    )
}

private enum class ExerciseView(@param:StringRes val label: Int) {
    Progress(R.string.statistics_progress),
    Skipped(R.string.activity_exercise_skipped),
}

/** Every exercise, a routine day at a time, that of the newest workout first: how it went on, or how often it was left out. */
@Composable
private fun Exercises(exercises: List<ExerciseProgress>, unit: WeightUnit, period: Period) {
    var view by rememberSaveable { mutableStateOf(ExerciseView.Progress) }
    var chosen by rememberSaveable { mutableStateOf(exercises.maxByOrNull { it.workouts.lastOrNull()?.dateKey.orEmpty() }?.day?.id) }
    // Only a routine asks for an exercise, so without one there is nothing to leave out.
    val asked = exercises.filter { it.asked }
    val skipping = view == ExerciseView.Skipped && asked.isNotEmpty()
    val listed = if (skipping) asked else exercises.filter { it.workouts.isNotEmpty() }
    val days = listed.map { it.day }.distinctBy { it?.id }
    // By its place, for the exercises of no routine day have none to be found by.
    val shown = days.getOrNull(days.indexOfFirst { it?.id == chosen }.coerceAtLeast(0))
    val ofTheDay = listed.filter { it.day?.id == shown?.id }
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (asked.isNotEmpty()) MomentumChoiceTileRow {
            ExerciseView.entries.forEach { option ->
                MomentumChoiceTile(
                    label = stringResource(option.label),
                    selected = option == view,
                    onClick = { view = option },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    testTag = "statistics_exercises_${option.name.lowercase()}",
                )
            }
        }
        if (days.size > 1) MomentumTabs(
            tabs = days,
            selected = shown,
            onSelect = { chosen = it?.id },
            label = { it?.label ?: stringResource(R.string.statistics_other_exercises) },
            testTag = { "statistics_routine_day_${it?.id}" },
        )
        if (skipping) {
            key(shown?.id) { SkippedExercises(ofTheDay.sortedByDescending { it.skipped.days }, period) }
        } else {
            ofTheDay.forEach { exercise -> key(exercise.exerciseId) { ExerciseBlock(exercise, unit, period) } }
        }
    }
}

/** How often each exercise was left out, the one left out most first, and the workouts the chosen one was left out of. */
@Composable
private fun SkippedExercises(exercises: List<ExerciseProgress>, period: Period) {
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val exercise = exercises.firstOrNull { it.exerciseId == chosen } ?: exercises.first()
    Column(verticalArrangement = Arrangement.spacedBy(RowSpacing)) {
        exercises.forEach { one ->
            CountRow(
                name = one.label,
                count = pluralStringResource(R.plurals.statistics_times_of, one.skipped.of, one.skipped.days, one.skipped.of),
                share = one.skipped.share,
                selected = one == exercise,
                onClick = { chosen = one.exerciseId },
                testTag = "statistics_skipped_${one.exerciseId}",
            )
        }
    }
    DayCalendarGrid(
        days = period.window.calendarDays { key ->
            when (exercise.days[key]) {
                null -> DayLook.Nothing
                true -> DayLook.Done(1f)
                false -> DayLook.Skipped
            }
        },
        range = period.range,
        description = listOfNotNull(
            UiText.Verbatim(exercise.label),
            pluralText(R.plurals.statistics_skipped, exercise.skipped.of, exercise.skipped.days, exercise.skipped.of),
            exercise.days.filterValues { did -> !did }.keys.sortedDescending().take(SpokenValues)
                .takeIf { it.isNotEmpty() }?.map { dateText(it, DateStyle.DayMonth) }?.joinedBy(", "),
        ).joinedBy(": ").resolve(),
        testTag = "statistics_skipped_calendar",
    )
}

/** One exercise and the line of its workouts. Touching a point says that workout's number beside the name. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseBlock(exercise: ExerciseProgress, unit: WeightUnit, period: Period) {
    val picked = rememberPicked(period)
    val workouts = exercise.workouts
    val numbers = workouts.map { listOf(exercise.valueText(it, unit), sinceText(it.dateKey, period.today)).joinedBy(", ").resolve() }
    val numberStyle = MaterialTheme.typography.bodyLarge
    val measurer = rememberTextMeasurer()
    val widest = remember(numbers, numberStyle, measurer) { numbers.maxBy { measurer.measure(it, numberStyle).size.width } }
    // One workout is a number, not a line.
    val said = picked.value ?: 0.takeIf { workouts.size == 1 }
    Column(Modifier.testTag("statistics_exercise_${exercise.exerciseId}"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Where the two do not fit beside each other the number goes under the name, which keeps its words whole.
        FlowRow(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = exercise.label, modifier = Modifier.padding(end = 12.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            // The room of the widest, so touching a workout moves nothing.
            Box(contentAlignment = Alignment.TopEnd) {
                Text(widest, Modifier.graphicsLayer { alpha = 0f }.clearAndSetSemantics { }, style = numberStyle)
                if (said != null) Text(numbers[said], color = LocalViewColors.current.label, style = numberStyle)
            }
        }
        if (workouts.size > 1) DayLineChart(
            dateKeys = workouts.map { it.dateKey },
            values = workouts.map(exercise::valueOf),
            period = period,
            steps = if (exercise.byWeight) WeightSteps else countingSteps(1.0),
            number = { UiText.Number(it).resolve() },
            highest = { (if (exercise.byWeight) uiText(R.string.activity_gym_weight, UiText.Number(it), uiText(unit.symbol)) else UiText.Number(it)).resolve() },
            description = workouts.reversed().take(SpokenValues).map { workout ->
                listOf<UiText>(dateText(workout.dateKey, DateStyle.DayMonth), exercise.valueText(workout, unit)).joinedBy(": ")
            }.joinedBy(", ").resolve(),
            picked = picked,
            testTag = "statistics_exercise_line_${exercise.exerciseId}",
            height = ExerciseChartHeight,
        )
    }
}

private enum class RouteView { Distance, Pace }

/** How far each week, or how fast each time: one of the two at a time, the headline and the chart about the same. */
@Composable
private fun RouteProgress(routes: RouteStatistics, unit: DistanceUnit, period: Period) {
    var view by rememberSaveable { mutableStateOf(RouteView.Distance) }
    MomentumTabs(RouteView.entries, view, onSelect = { view = it }, label = { stringResource(if (it == RouteView.Distance) R.string.statistics_distance else unit.words.timePer) }, testTag = { "statistics_route_${it.name.lowercase()}" })
    when (view) {
        RouteView.Distance -> {
            val picked = rememberPicked(period)
            val far: (BigDecimal) -> UiText = { distanceText(it, unit) }
            AnswerHeadline(routes.answer(unit), picked.value?.let { routes.weeks[it] }?.answer(far))
            WeekChart(
                weeks = routes.weeks.map { it.amount.toDouble() },
                period = period,
                steps = countingSteps(1.0),
                number = { it.roundToInt().toString() },
                highest = { stringResource(unit.words.distance, it.roundToInt().toString()) },
                description = routes.weeks.spoken(far).resolve(),
                picked = picked,
                testTag = "statistics_distance_weeks",
            )
        }
        RouteView.Pace -> {
            val picked = rememberPicked(period)
            val runs = routes.inRange
            if (runs.isEmpty()) return AnswerHeadline(StatisticsAnswer(nothingIn(period.range)))
            fun paceOf(recorded: RecordedRoute) = secondsPer(unit, requireNotNull(recorded.secondsPerKilometer))
            fun answer(recorded: RecordedRoute) = StatisticsAnswer(
                uiText(unit.words.pace, formatClock(paceOf(recorded))),
                listOf(sinceText(recorded.entry.dateKey, period.today), distanceText(recorded.meters, unit)).joinedBy(", "),
            )
            AnswerHeadline(answer(runs.last()), picked.value?.let(runs::getOrNull)?.let(::answer))
            DayLineChart(
                dateKeys = runs.map { it.entry.dateKey },
                values = runs.map { paceOf(it).toDouble() },
                period = period,
                steps = PaceSteps,
                number = { formatClock(it.roundToLong()) },
                highest = { stringResource(R.string.activity_route_pace, formatClock(it.roundToLong())) },
                description = runs.reversed().take(SpokenValues).map { recorded ->
                    listOf(dateText(recorded.entry.dateKey, DateStyle.DayMonth), uiText(unit.words.pace, formatClock(paceOf(recorded)))).joinedBy(": ")
                }.joinedBy(", ").resolve(),
                picked = picked,
                testTag = "statistics_pace_line",
                height = PaceChartHeight,
            )
        }
    }
}

/** This week's distance and last week's beside it: the progress a person asks for, told without judging it. */
private fun RouteStatistics.answer(unit: DistanceUnit): StatisticsAnswer {
    val last = lastWeek.takeIf { it.started }?.let { uiText(R.string.statistics_distance_last_week, distanceText(it.amount, unit)) }
    val nothingYet = uiText(R.string.statistics_nothing_this_week)
    return if (thisWeek.signum() > 0) StatisticsAnswer(uiText(R.string.statistics_distance_this_week, distanceText(thisWeek, unit)), last) else StatisticsAnswer(nothingYet, last)
}

/** Every recording there is, whatever the range: this is where an old one is found again. */
@Composable
private fun RecordingList(recordings: List<RecordedRoute>, unit: DistanceUnit, today: LocalDate, onOpen: (StatisticsPage) -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(CardSpacing)) {
        (if (all) recordings else recordings.take(FirstRecordings)).forEach { recorded ->
            MomentumNumberCard(
                title = dateText(recorded.entry.dateKey, if (LocalDate.parse(recorded.entry.dateKey) > today.minusMonths(11)) DateStyle.WeekdayDayMonth else DateStyle.DayMonthYear).resolve(),
                value = recorded.summary(unit).resolve(),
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

/** The steps plates come in. */
private val WeightSteps: Sequence<Double> = sequenceOf(1.0, 2.5, 5.0, 10.0, 25.0, 50.0) + countingSteps(100.0)

/** A pace is read in seconds and quarters of a minute. */
private val PaceSteps: Sequence<Double> = sequenceOf(5.0, 10.0, 15.0, 30.0, 60.0, 120.0, 300.0) + countingSteps(600.0)

private const val FirstRecordings = 3
private const val SpokenValues = 13
private val ExerciseChartHeight = 96.dp
private val PaceChartHeight = 160.dp
