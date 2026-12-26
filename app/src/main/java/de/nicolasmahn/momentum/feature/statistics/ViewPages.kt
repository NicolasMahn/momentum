package de.nicolasmahn.momentum.feature.statistics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.format.DateStyle
import de.nicolasmahn.momentum.core.format.dateText
import de.nicolasmahn.momentum.core.format.durationText
import de.nicolasmahn.momentum.core.text.joinedBy
import de.nicolasmahn.momentum.core.text.joinedWithAnd
import de.nicolasmahn.momentum.core.text.pluralText
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.text.uiText
import de.nicolasmahn.momentum.core.ui.LocalViewColors
import de.nicolasmahn.momentum.core.ui.ValueBars
import de.nicolasmahn.momentum.core.ui.platformAnimationsEnabled
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.measurement.MeasurementConfiguration
import de.nicolasmahn.momentum.domain.questions.QuestionsConfiguration
import de.nicolasmahn.momentum.domain.time.TimeConfiguration
import de.nicolasmahn.momentum.feature.measurement.MeasurementDateAxis
import de.nicolasmahn.momentum.feature.measurement.MeasurementTrendChart
import de.nicolasmahn.momentum.feature.measurement.chartSpacing
import de.nicolasmahn.momentum.feature.measurement.words
import de.nicolasmahn.momentum.feature.questions.NotSureStep
import de.nicolasmahn.momentum.feature.questions.answerSteps
import de.nicolasmahn.momentum.feature.questions.words
import de.nicolasmahn.momentum.feature.substances.label
import java.time.LocalDate

/** Where a measurement stands and how it moved over the range. How often it was logged is a last, quiet line. */
@Composable
internal fun MeasurementPage(state: AppState, view: MeasurementConfiguration, period: Period, choice: @Composable () -> Unit) {
    val words = view.words()
    val records = remember(state.measurementLogs, view.id) { state.measurementRecords(view.id) }
    val measurement = remember(records, view, period.window) { measurementSummary(records, view, period.todayKey, period.window) }
    val recorded = remember(records, period.window) { recordedDays(records.map { it.dateKey }, period.window) }
    StatisticsPanes(
        testTag = "statistics_page_measurement",
        choice = choice,
        leading = {
            AnswerHeadline(measurement.answer(words, period.today))
            if (measurement.loggedInRange) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MeasurementTrendChart(
                        window = measurement.window,
                        selectedDateKey = null,
                        onDateSelected = null,
                        colors = LocalViewColors.current,
                        motionEnabled = platformAnimationsEnabled(),
                        words = words,
                        minimumSpacing = view.chartSpacing,
                        modifier = Modifier.height(ChartHeight),
                    )
                    MeasurementDateAxis(days = measurement.window.days)
                    if (measurement.window.smoothed) MutedText(stringResource(R.string.statistics_trend))
                }
            }
        },
    ) {
        if (recorded.days > 0) MutedText(pluralStringResource(R.plurals.statistics_logged_on, recorded.of, recorded.days, recorded.of), MaterialTheme.typography.bodyMedium)
    }
}

/** On how many days everything was done, and which item was left out most often. */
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
    val items = remember(state.checklistDays, view, period.window, daysOff, firstDay) { state.checklistItemDays(view, period.window, period.today, daysOff, firstDay) }
    StatisticsPanes(
        testTag = "statistics_page_checklist",
        choice = choice,
        leading = {
            // Where misses are what is logged, a good day is one nobody touched, and nothing on it was "done".
            AnswerHeadline(consistency.answer(uiText(if (items.any { it.onlyMisses }) R.string.statistics_nothing_missed else R.string.statistics_everything_done)))
            if (consistency.countedSoFar > 0) KeptWeeks(consistency, period)
        },
    ) {
        // A list with one thing on it has said everything already.
        if (items.size > 1) FactLines {
            items.forEach { item ->
                val counted = if (item.onlyMisses) R.plurals.statistics_missed_on else R.plurals.statistics_days_of
                val days = if (item.onlyMisses) item.missed else item.done.days
                FactLine(
                    name = listOfNotNull(item.item, item.checkpoint).joinToString(", "),
                    value = pluralStringResource(counted, item.done.of, days, item.done.of),
                    strongName = true,
                )
            }
        }
    }
}

/** How much time a week took, beside the goal it was asked. */
@Composable
internal fun TimerPage(state: AppState, view: TimeConfiguration, consistency: FeatureConsistency, period: Period, daysOff: HolidaySchedule, choice: @Composable () -> Unit) {
    val timer = remember(state.timeLogs, view, period.window, daysOff) { state.timerStatistics(view, period.window, daysOff) }
    StatisticsPanes(
        testTag = "statistics_page_timer",
        choice = choice,
        leading = {
            AnswerHeadline(timer.answer(period.range))
            if (timer.weeks.any { it.amount > 0 }) Captioned(timer.goal?.let { stringResource(R.string.statistics_minutes_of_weeks_with_goal, it) } ?: stringResource(R.string.statistics_minutes_of_weeks)) {
                ValueBars(
                    bars = timer.weeks.valueBars(value = Int::toDouble, text = { it.toString() }),
                    description = timer.weeks.spoken(::durationText).resolve(),
                    modifier = Modifier.testTag("statistics_minutes_weeks"),
                    goal = timer.goal?.toDouble(),
                )
            }
        },
    ) {
        if (consistency.counted > 0) {
            Text(
                text = pluralStringResource(R.plurals.statistics_weeks_at_goal, consistency.counted, consistency.kept, consistency.counted),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

/** On how many days the questions were answered, and what the answers were. */
@Composable
internal fun QuestionsPage(state: AppState, view: QuestionsConfiguration, consistency: FeatureConsistency, period: Period, choice: @Composable () -> Unit) {
    val counts = remember(state.questionEntries, view, period.window) { state.answerCounts(view, period.window).associateBy { it.questionId } }
    val words = view.words()
    StatisticsPanes(
        testTag = "statistics_page_questions",
        choice = choice,
        leading = {
            AnswerHeadline(consistency.answer(uiText(R.string.statistics_answered)))
            if (consistency.countedSoFar > 0) KeptWeeks(consistency, period)
        },
    ) {
        view.questions.zip(words.questions).forEach { (question, asked) ->
            val answers = counts[question.id]?.takeIf { it.total > 0 } ?: return@forEach
            val steps = question.answerSteps(view.hue)
            val parts = asked.answers.indices.map { index -> AnswerPart(asked.answers[index].label.resolve(), answers.answers[index], steps[index].fill) } +
                AnswerPart(words.notSure.resolve(), answers.notSure, NotSureStep.fill)
            AnswerShares(asked.text.resolve(), parts.filter { it.count > 0 })
        }
    }
}

private class AnswerPart(val label: String, val count: Int, val color: Color)

/** One question's answers as one bar, each part as long as it was given often, with the counts as its key. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnswerShares(question: String, parts: List<AnswerPart>) {
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = question, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Canvas(Modifier.fillMaxWidth().height(AnswerBarHeight).clearAndSetSemantics { }) {
            val gap = 2.dp.toPx()
            val room = size.width - gap * (parts.size - 1)
            val total = parts.sumOf { it.count }
            var left = 0f
            parts.forEach { part ->
                val width = room * part.count / total
                drawRoundRect(part.color, topLeft = Offset(left, 0f), size = Size(width, size.height), cornerRadius = CornerRadius(minOf(width / 2f, 4.dp.toPx())))
                left += width + gap
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            parts.forEach { part -> KeyItem(stringResource(R.string.statistics_answer_count, part.label, part.count)) { KeyPatch(part.color) } }
        }
    }
}

/** The days without, the days with a use, and the days nobody logged, which are neither. */
@Composable
internal fun SubstancesPage(state: AppState, period: Period, choice: @Composable () -> Unit) {
    val colors = LocalViewColors.current
    val substances = remember(state.substanceLogs, state.substanceNoneDays, state.substances, period.window) { state.substanceStatistics(period.window) }
    StatisticsPanes(
        testTag = "statistics_page_substances",
        choice = choice,
        leading = {
            AnswerHeadline(
                substances.answer(period.range),
                note = substances.only?.let { uiText(R.string.statistics_counted, it.map { substance -> substance.label() }.joinedWithAnd()) },
            )
            if (substances.logged > 0) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SubstanceCalendarGrid(
                    days = substances.days,
                    colors = colors,
                    rowHeight = period.range.calendarRowHeight,
                    description = listOf(
                        uiText(R.string.statistics_key_without, substances.without),
                        uiText(R.string.statistics_key_with_use, substances.withUse),
                        uiText(R.string.statistics_key_not_logged, substances.notLogged),
                    ).joinedBy(", ").resolve(),
                    reveal = rememberReveal(period.range),
                )
                val outline = MaterialTheme.colorScheme.outline
                CalendarKey {
                    @Composable
                    fun item(text: Int, count: Int, mark: SubstanceDayMark) {
                        if (count > 0) DrawnKeyItem(stringResource(text, count)) { drawSubstanceDay(mark, colors, outline, outline) }
                    }
                    item(R.string.statistics_key_without, substances.without, SubstanceDayMark.Without)
                    item(R.string.statistics_key_with_use, substances.withUse, SubstanceDayMark.WithUse)
                    item(R.string.statistics_key_not_logged, substances.notLogged, SubstanceDayMark.NotLogged)
                }
            }
        },
    ) {
        if (substances.logged > 0) FactLines {
            substances.uses.forEach { use ->
                FactLine(
                    name = use.substance.label().resolve(),
                    value = pluralStringResource(R.plurals.statistics_days_with_use, use.days, use.days),
                    note = use.daysBefore?.let { stringResource(R.string.statistics_days_before, it, substances.span) },
                    strongName = true,
                )
            }
        }
    }
}

/** A kind of view Statistics knows nothing more of than its days. */
@Composable
internal fun PlainPage(consistency: FeatureConsistency, period: Period, choice: @Composable () -> Unit) {
    StatisticsPanes(
        testTag = "statistics_page_plain",
        choice = choice,
        leading = {
            AnswerHeadline(consistency.answer(uiText(R.string.statistics_kept)))
            if (consistency.countedSoFar > 0) KeptWeeks(consistency, period)
        },
    ) {}
}

/** A bar for each week, as full as its days were kept, over the dates the range begins and ends with. */
@Composable
private fun KeptWeeks(consistency: FeatureConsistency, period: Period) {
    val weeks = period.window.dateKeys.chunked(DaysPerWeek).zip(consistency.weeks) { days, week ->
        WeekAmount(mondayKey = days.first(), amount = week, started = week.started, running = week.running)
    }
    val spoken = weeks.spoken { pluralText(R.plurals.statistics_days_of, it.counted, it.kept, it.counted) }.resolve()
    Captioned(stringResource(R.string.statistics_week_bars)) {
        Column(
            Modifier.testTag("statistics_kept_weeks").clearAndSetSemantics { contentDescription = spoken },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            WeekBars(consistency.weeks, LocalViewColors.current, rememberReveal(period.range), Modifier.height(WeekBarsHeight))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MutedText(dateText(weeks.first().mondayKey, DateStyle.DayMonth).resolve(), MaterialTheme.typography.labelSmall)
                MutedText(stringResource(R.string.statistics_axis_this_week), MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private val ChartHeight = 180.dp
private val WeekBarsHeight = 64.dp
private val AnswerBarHeight = 18.dp
