package de.nicolasmahn.momentum.feature.statistics

import androidx.compose.ui.platform.LocalDensity
import de.nicolasmahn.momentum.feature.substances.presentation
import androidx.compose.material.icons.rounded.Block
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.widthIn
import kotlin.math.roundToInt
import de.nicolasmahn.momentum.feature.checklist.presentation
import kotlin.math.abs
import de.nicolasmahn.momentum.core.text.UiText
import de.nicolasmahn.momentum.domain.TrackerStatisticsContribution
import androidx.compose.ui.text.style.TextAlign
import de.nicolasmahn.momentum.core.ui.ShareBar
import de.nicolasmahn.momentum.core.ui.theme.MomentumRampStep
import de.nicolasmahn.momentum.core.ui.MomentumCheckboxRow
import de.nicolasmahn.momentum.feature.measurement.MeasurementWords
import de.nicolasmahn.momentum.feature.measurement.MeasurementHistoryWindow
import de.nicolasmahn.momentum.feature.measurement.MeasurementHistoryDay
import androidx.compose.material.icons.Icons
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.format.DateStyle
import de.nicolasmahn.momentum.core.format.dateText
import de.nicolasmahn.momentum.core.format.durationText
import de.nicolasmahn.momentum.core.text.joinedBy
import de.nicolasmahn.momentum.core.text.pluralText
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.text.uiText
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.core.ui.MomentumChoiceTile
import de.nicolasmahn.momentum.core.ui.MomentumTileGrid
import de.nicolasmahn.momentum.core.ui.countingSteps
import de.nicolasmahn.momentum.core.ui.platformAnimationsEnabled
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.measurement.MeasurementConfiguration
import de.nicolasmahn.momentum.domain.questions.QuestionsConfiguration
import de.nicolasmahn.momentum.domain.time.TimeConfiguration
import de.nicolasmahn.momentum.feature.measurement.MeasurementDateAxis
import de.nicolasmahn.momentum.feature.measurement.MeasurementTrendChart
import de.nicolasmahn.momentum.feature.measurement.MinimumTrendMeasurements
import de.nicolasmahn.momentum.feature.measurement.chartSpacing
import de.nicolasmahn.momentum.feature.measurement.measurementProjection
import de.nicolasmahn.momentum.feature.measurement.words
import de.nicolasmahn.momentum.feature.questions.NotSureStep
import de.nicolasmahn.momentum.feature.questions.answerSteps
import de.nicolasmahn.momentum.feature.questions.words
import de.nicolasmahn.momentum.feature.substances.label
import java.time.LocalDate

/** Where a measurement stands and how it moved over the range. */
@Composable
internal fun MeasurementPage(state: AppState, view: MeasurementConfiguration, period: Period, choice: @Composable () -> Unit) {
    val words = view.words()
    val records = remember(state.measurementLogs, view.id) { state.measurementRecords(view.id) }
    var trendDays by rememberSaveable(view.id) { mutableIntStateOf(view.trendDays) }
    var goesOn by rememberSaveable(view.id) { mutableStateOf(false) }
    var touched by remember(period.range, period.todayKey) { mutableStateOf<String?>(null) }
    val measurement = remember(records, view, trendDays, period.window) { measurementSummary(records, view, period.todayKey, period.window, trendDays) }
    val recorded = remember(records, period.window) { recordedDays(records.map { it.dateKey }, period.window) }
    val ahead = remember(measurement, records) { measurementProjection(records, measurement.window, period.range.daysAhead, view.valuePolicy) }
    StatisticsPanes(
        testTag = "statistics_page_measurement",
        choice = choice,
        leading = {
            AnswerHeadline(measurement.answer(words, period.today), measurement.window.days.firstOrNull { it.dateKey == touched }?.answer(words))
            if (measurement.loggedInRange) {
                val shown = ahead.takeIf { goesOn }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MeasurementTrendChart(
                        window = measurement.window,
                        selectedDateKey = touched,
                        onDateSelected = { key -> touched = measurement.window.recordedDayNearest(key).takeUnless { it == touched } },
                        colors = LocalViewColors.current,
                        motionEnabled = platformAnimationsEnabled(),
                        words = words,
                        minimumSpacing = view.chartSpacing,
                        modifier = Modifier.height(MeasurementChartHeight),
                        ahead = shown,
                    )
                    MeasurementDateAxis(days = measurement.window.days, daysAhead = shown?.days ?: 0)
                }
            }
        },
    ) {
        if (measurement.loggedInRange && records.size >= MinimumTrendMeasurements) {
            val choices = trendChoices(view.trendDays)
            val columns = when {
                LocalDensity.current.fontScale > LargeText -> 2
                choices.size > MostTilesInARow -> 3
                else -> choices.size
            }
            MomentumTileGrid(items = choices, columns = columns) { days, modifier ->
                MomentumChoiceTile(
                    label = if (days == 1) stringResource(R.string.statistics_every_value) else pluralStringResource(R.plurals.statistics_trend_of_days, days, days),
                    selected = days == trendDays,
                    onClick = { trendDays = days },
                    modifier = modifier,
                    testTag = "statistics_trend_$days",
                )
            }
        }
        if (ahead != null) MomentumCheckboxRow(checked = goesOn, onCheckedChange = { goesOn = it }, testTag = "statistics_goes_on") {
            Text(
                text = stringResource(R.string.statistics_goes_on, words.value(ahead.value).resolve(), dateText(period.today.plusDays(ahead.days.toLong()).toString(), DateStyle.DayMonth).resolve()),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        if (recorded.days > 0) MutedText(pluralStringResource(R.plurals.statistics_logged_on, recorded.of, recorded.days, recorded.of), MaterialTheme.typography.bodyLarge)
    }
}

/** "86.4 kg", and under it its day and the trend on it. */
private fun MeasurementHistoryDay.answer(words: MeasurementWords): StatisticsAnswer? = log?.let { logged ->
    StatisticsAnswer(words.value(logged.value), listOfNotNull(dateText(dateKey, DateStyle.DayMonth), trendValue?.let(words::trend)).joinedBy(", "))
}

private fun MeasurementHistoryWindow.recordedDayNearest(dateKey: String): String {
    val touched = days.first { it.dateKey == dateKey }.dayIndex
    return recordedDays.minBy { abs(it.dayIndex - touched) }.dateKey
}

/** Every value, or a trend over a few days or two weeks; the view's own trend is one of them. */
private fun trendChoices(own: Int): List<Int> = listOf(1, 3, 6, 14, own).distinct().sorted()

/** How far ahead is worth guessing: a few days say nothing new, and a year ahead nobody knows. */
private val StatisticsRange.daysAhead: Int
    get() = when (this) {
        StatisticsRange.FourWeeks -> 14
        StatisticsRange.ThreeMonths -> 28
        StatisticsRange.Year -> 84
    }

/** On how many days everything was done and how often each item was, and the days of the one that is chosen. */
@Composable
internal fun ChecklistPage(
    state: AppState,
    view: ChecklistConfiguration,
    consistency: FeatureConsistency,
    period: Period,
    firstDay: LocalDate?,
    daysOff: HolidaySchedule,
    choice: @Composable () -> Unit,
) {
    val checklist = remember(state.checklistDays, view, period.window, daysOff, firstDay) { state.checklistStatistics(view, period.window, period.today, daysOff, firstDay) }
    val logsMisses = remember(view, period.window, daysOff) { view.logsMissesIn(period.window, daysOff) }
    // By its ID, so another range keeps the item while its place in the order moves.
    var chosen by rememberSaveable(view.id) { mutableStateOf<String?>(null) }
    val item = checklist.items.firstOrNull { it.id == chosen }
    val whole = DaysOf(consistency.keptSoFar, consistency.countedSoFar)
    val wholeName = stringResource(if (logsMisses) R.string.statistics_nothing_missed else R.string.statistics_everything_done)
    StatisticsPanes(
        testTag = "statistics_page_checklist",
        choice = choice,
        leading = {
            if (checklist.items.isEmpty()) {
                AnswerHeadline(consistency.answer())
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(RowSpacing)) {
                    // A list with one thing on it has said everything already.
                    if (checklist.items.size > 1) CountRow(
                        name = wholeName,
                        count = daysOf(whole).resolve(),
                        share = whole.share,
                        selected = item == null,
                        onClick = { chosen = null },
                        testTag = "statistics_item_all",
                    )
                    checklist.items.forEachIndexed { index, one ->
                        CountRow(
                            name = one.name,
                            count = one.count.resolve(),
                            share = one.done.share,
                            selected = one == item || checklist.items.size == 1,
                            onClick = { chosen = one.id },
                            testTag = "statistics_item_$index",
                        )
                    }
                }
            }
        },
    ) {
        if (checklist.items.isNotEmpty()) DayCalendarGrid(
            days = period.window.calendarDays { key ->
                val share = if (item == null) checklist.shares[key] else item.days[key]?.let { if (it) 1f else 0f }
                share?.let(DayLook::Done) ?: DayLook.Nothing
            },
            range = period.range,
            description = if (item == null) "$wholeName: ${daysOf(whole).resolve()}" else "${item.name}: ${item.count.resolve()}",
            testTag = "statistics_checklist_calendar",
        )
    }
}

private val ChecklistItemDays.name: String get() = listOfNotNull(item, checkpoint).joinToString(", ")

private val ChecklistItemDays.count: UiText get() = if (onlyMisses) pluralText(R.plurals.statistics_missed_on, done.of, missed, done.of) else daysOf(done)

/** How much time a week took, beside the goal it was asked, and the days it was taken on. */
@Composable
internal fun TimerPage(state: AppState, view: TimeConfiguration, consistency: FeatureConsistency, period: Period, daysOff: HolidaySchedule, choice: @Composable () -> Unit) {
    val timer = remember(state.timeLogs, view, period.window, daysOff) { state.timerStatistics(view, period.window, daysOff) }
    val picked = rememberPicked(period)
    val any = timer.weeks.any { it.amount > 0 }
    StatisticsPanes(
        testTag = "statistics_page_timer",
        choice = choice,
        leading = {
            AnswerHeadline(timer.answer(period.range), picked.value?.let { timer.weeks[it] }?.answer(::durationText))
            if (any) WeekChart(
                weeks = timer.weeks.map { it.amount.toDouble() },
                period = period,
                steps = MinuteSteps,
                number = { it.roundToInt().toString() },
                highest = { stringResource(R.string.core_duration_minutes, it.roundToInt()) },
                description = timer.weeks.spoken(::durationText).resolve(),
                picked = picked,
                testTag = "statistics_minutes_weeks",
                goal = timer.goal?.toDouble()?.takeIf { it > 0 },
            )
        },
    ) {
        if (consistency.counted > 0) {
            Text(
                text = timer.goal?.let { pluralStringResource(R.plurals.statistics_weeks_at_goal_of, consistency.counted, it, consistency.kept, consistency.counted) }
                    ?: pluralStringResource(R.plurals.statistics_weeks_at_goal, consistency.counted, consistency.kept, consistency.counted),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        if (any) RecordedDays(timer.days, period)
    }
}

/** The days something was recorded on, for a view whose day is recorded or not and nothing between. */
@Composable
private fun RecordedDays(dateKeys: Set<String>, period: Period) {
    val count = period.window.visibleDateKeys.count { it in dateKeys }
    DayCalendarGrid(
        days = period.window.calendarDays { key -> if (key in dateKeys) DayLook.Done(1f) else DayLook.Done(0f) },
        range = period.range,
        description = pluralStringResource(R.plurals.statistics_days, count, count),
        testTag = "statistics_recorded_calendar",
    )
}

/** On how many days the questions were answered, and what each was answered and when. */
@Composable
internal fun QuestionsPage(state: AppState, view: QuestionsConfiguration, consistency: FeatureConsistency, period: Period, choice: @Composable () -> Unit) {
    val answers = remember(state.questionEntries, view, period.window) { state.questionAnswers(view, period.window).associateBy { it.questionId } }
    val words = view.words()
    StatisticsPanes(
        testTag = "statistics_page_questions",
        choice = choice,
        leading = {
            AnswerHeadline(consistency.answer(R.plurals.statistics_answered_on))
        },
    ) {
        view.questions.zip(words.questions).forEach { (question, asked) ->
            val given = answers[question.id]?.takeIf { it.days.isNotEmpty() } ?: return@forEach
            val steps = question.answerSteps(view.hue)
            val choices = asked.answers.mapIndexed { index, answer -> AnswerChoice(answer.label.resolve(), given.countOf(index), steps[index]) } +
                listOf(AnswerChoice(words.notSure.resolve(), given.countOf(null), NotSureStep)).filter { it.count > 0 }
            QuestionBlock(asked.text.resolve(), choices, period) { key ->
                if (key !in given.days) DayLook.Nothing else DayLook.Answered(given.days[key]?.let(steps::get) ?: NotSureStep)
            }
        }
    }
}

private class AnswerChoice(val label: String, val count: Int, val step: MomentumRampStep)

/** One question: how often each answer was given, and on which days, in the colors the answers wear where they are given. */
@Composable
private fun QuestionBlock(question: String, choices: List<AnswerChoice>, period: Period, lookOn: (String) -> DayLook) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(text = question, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val most = choices.maxOf { it.count }.coerceAtLeast(1)
            choices.forEach { choice ->
                Row(
                    modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = choice.label, modifier = Modifier.weight(AnswerLabelShare * LocalDensity.current.fontScale), style = MaterialTheme.typography.bodyLarge)
                    ShareBar(choice.count.toFloat() / most, choice.step.fill, Modifier.weight(1f - AnswerLabelShare), height = AnswerBarHeight)
                    Text(
                        text = choice.count.toString(),
                        modifier = Modifier.widthIn(min = CountWidth),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
        DayCalendarGrid(
            days = period.window.calendarDays(lookOn),
            range = period.range,
            description = choices.joinToString(", ") { "${it.label} ${it.count}" },
            testTag = "statistics_answer_calendar",
            rowHeight = period.range.lowRowHeight,
        )
    }
}

/** The rows of a calendar that stands on its page once for every question. */
private val StatisticsRange.lowRowHeight: Dp
    get() = when (this) {
        StatisticsRange.FourWeeks -> 30.dp
        StatisticsRange.ThreeMonths -> 16.dp
        StatisticsRange.Year -> 8.dp
    }

/** Which days were without and which had a use of what, beside the days nobody logged, which are neither. */
@Composable
internal fun SubstancesPage(state: AppState, period: Period, choice: @Composable () -> Unit) {
    val substances = remember(state.substanceLogs, state.substanceNoneDays, state.substances, period.window) { state.substanceStatistics(period.window) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val none = DaysOf(substances.none, substances.logged)
    StatisticsPanes(
        testTag = "statistics_page_substances",
        choice = choice,
        leading = {
            if (substances.logged == 0) {
                AnswerHeadline(substances.answer(period.range))
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(RowSpacing)) {
                    fun toggle(key: String) { chosen = key.takeUnless { it == chosen } }
                    CountRow(
                        name = stringResource(R.string.statistics_none_used),
                        count = daysOf(none).resolve(),
                        share = none.share,
                        selected = chosen == NoneChosen,
                        onClick = { toggle(NoneChosen) },
                        testTag = "statistics_substance_none",
                        icon = Icons.Rounded.Block,
                    )
                    substances.uses.forEach { use ->
                        val look = state.substances.presentation(use.substance)
                        val days = DaysOf(use.days, substances.logged)
                        CountRow(
                            name = use.substance.label().resolve(),
                            count = daysOf(days).resolve(),
                            share = days.share,
                            selected = chosen == use.substance.id,
                            onClick = { toggle(use.substance.id) },
                            testTag = "statistics_substance_${use.substance.id}",
                            colors = look.colors,
                            icon = look.icon,
                            note = use.daysBefore?.let { stringResource(R.string.statistics_days_before, it, substances.span) },
                        )
                    }
                }
            }
        },
    ) {
        if (substances.logged > 0) {
            val colors = substances.uses.associate { it.substance.id to state.substances.presentation(it.substance).colors.accent }
            val byKey = substances.days.associateBy { it.dateKey }
            DayCalendarGrid(
                days = period.window.calendarDays { key ->
                    val day = byKey.getValue(key)
                    when (day.mark) {
                        SubstanceDayMark.Nothing -> DayLook.Nothing
                        SubstanceDayMark.NotLogged -> DayLook.NotLogged
                        SubstanceDayMark.Without, SubstanceDayMark.WithUse -> DayLook.Logged(
                            dots = day.used.filter { chosen == null || it == chosen }.mapNotNull(colors::get),
                            none = day.used.isEmpty() && (chosen == null || chosen == NoneChosen),
                        )
                    }
                },
                range = period.range,
                description = listOfNotNull(
                    uiText(R.string.statistics_none_used).let { listOf(it, daysOf(none)).joinedBy(": ") },
                    *substances.uses.map { listOf(it.substance.label(), pluralText(R.plurals.statistics_days, it.days)).joinedBy(": ") }.toTypedArray(),
                    uiText(R.string.statistics_key_not_logged, substances.notLogged),
                ).joinedBy(", ").resolve(),
                testTag = "statistics_substance_calendar",
            )
            val quiet = MaterialTheme.colorScheme.outline
            // The one thing the calendar shows that no row above it names.
            if (substances.notLogged > 0) CalendarKey {
                DrawnKeyItem(stringResource(R.string.statistics_key_not_logged, substances.notLogged)) { drawGhost(quiet) }
            }
        }
    }
}

/** Not a substance's ID: those of the catalogue and a person's own never hold a slash. */
private const val NoneChosen = "/none"

/** A kind of view Statistics knows nothing more of than its days. */
@Composable
internal fun PlainPage(contribution: TrackerStatisticsContribution, consistency: FeatureConsistency, period: Period, choice: @Composable () -> Unit) {
    val recorded = remember(contribution, period.window) { period.window.visibleDateKeys.filterTo(mutableSetOf(), contribution.statistics::isRecordedFor) }
    StatisticsPanes(
        testTag = "statistics_page_plain",
        choice = choice,
        leading = { AnswerHeadline(consistency.answer(R.plurals.statistics_kept_on)) },
    ) {
        if (recorded.isNotEmpty()) RecordedDays(recorded, period)
    }
}

/** Minutes are counted in quarters and halves of an hour. */
private val MinuteSteps: Sequence<Double> = sequenceOf(5.0, 10.0, 15.0, 30.0, 60.0, 120.0, 180.0, 240.0, 300.0) + countingSteps(600.0)

private const val MostTilesInARow = 4
private const val AnswerLabelShare = 0.36f
private val CountWidth = 28.dp
private val RowSpacing = 8.dp
private val MeasurementChartHeight = 180.dp
private val AnswerBarHeight = 16.dp

/** From here on a third of the row no longer holds "Trend 14 Tage". */
private const val LargeText = 1.3f
