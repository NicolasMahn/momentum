package de.nicolasmahn.momentum.feature.statistics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.text.UiText
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.core.ui.LocalTrackerIdentity
import de.nicolasmahn.momentum.core.ui.MiniBars
import de.nicolasmahn.momentum.core.ui.MiniLine
import de.nicolasmahn.momentum.core.ui.MomentumButton
import de.nicolasmahn.momentum.core.ui.MomentumButtonVariant
import de.nicolasmahn.momentum.core.ui.MomentumNumberCard
import de.nicolasmahn.momentum.core.ui.MomentumPanes
import de.nicolasmahn.momentum.core.ui.ReservedMessage
import de.nicolasmahn.momentum.core.ui.ViewColors
import de.nicolasmahn.momentum.core.ui.ViewIdentity
import de.nicolasmahn.momentum.core.ui.ViewTheme
import de.nicolasmahn.momentum.core.ui.neutralViewColors
import de.nicolasmahn.momentum.core.ui.platformAnimationsEnabled
import de.nicolasmahn.momentum.core.time.calendarWeeksWindow
import de.nicolasmahn.momentum.domain.ActivityTrackerRef
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.SubstancesTrackerRef
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.TrackerStatisticsContribution
import de.nicolasmahn.momentum.domain.activity.activityRules
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.mo.MoStreak
import de.nicolasmahn.momentum.domain.mo.TrackerObservation
import de.nicolasmahn.momentum.domain.ref
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.trackerRef
import de.nicolasmahn.momentum.feature.checklist.presentation
import de.nicolasmahn.momentum.feature.measurement.words
import de.nicolasmahn.momentum.feature.mo.PassToken
import de.nicolasmahn.momentum.feature.mo.drawFreezeCube
import de.nicolasmahn.momentum.feature.mo.drawPassToken
import de.nicolasmahn.momentum.feature.mo.drawSpentCoin
import de.nicolasmahn.momentum.feature.mo.drawStreakCoin
import de.nicolasmahn.momentum.feature.substances.viewIdentity
import de.nicolasmahn.momentum.feature.substances.viewLabel
import java.time.LocalDate

/**
 * The streak, then every view as a button that already answers for it, then the export. The list
 * always looks at the last four weeks, so its numbers can be read beside each other; how far back
 * to look is chosen on the page behind a button, where it changes what is looked at.
 */
@Composable
internal fun StatisticsScreen(
    state: AppState,
    todayKey: String,
    onOpen: (StatisticsPage) -> Unit,
    featureVisibility: FeatureVisibilitySettings = FeatureVisibilitySettings(),
    /** The views in the order the person has them; without one, the order they contribute in. */
    views: List<TrackerRef>? = null,
    // Home already walks the streak for Mo; walking it again here could only disagree with him.
    streak: MoStreak? = null,
    statisticsContributions: List<TrackerStatisticsContribution>? = null,
    // Home's rules for each view, so a number counts what Mo and the export count.
    observations: List<TrackerObservation>? = null,
    daysOff: HolidaySchedule = HolidaySchedule(),
    /** Writes the whole history as Markdown and hands it to the share sheet; false when that failed. */
    onExport: (() -> Boolean)? = null,
) {
    var exportFailed by remember { mutableStateOf(false) }
    val summary = remember(state, todayKey, featureVisibility, streak, statisticsContributions, observations, daysOff) {
        statisticsSummary(state, todayKey, ListRange, featureVisibility, streak?.history, statisticsContributions, observations, daysOff)
    }
    val answers = listAnswers(state, summary, todayKey, featureVisibility, daysOff)
    val order = views ?: (listOf(ActivityTrackerRef) + summary.consistency.map { it.ref } + SubstancesTrackerRef)
    val reveal = rememberReveal(Unit)

    ViewTheme(statisticsPresentation().colors) {
        MomentumPanes(
            modifier = Modifier.testTag("statistics_screen"),
            spacing = 24.dp,
            leading = { summary.streak?.let { StreakBlock(calendar = it, range = ListRange, reveal = reveal) } },
        ) {
            val shown = order.mapNotNull(answers::get)
            if (shown.isEmpty()) {
                Text(
                    text = stringResource(R.string.statistics_all_hidden),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Captioned(stringResource(R.string.statistics_last_four_weeks), spacing = CardSpacing) {
                    shown.forEach { answer ->
                        MomentumNumberCard(
                            title = answer.label.resolve(),
                            value = answer.value.resolve(),
                            onClick = { onOpen(StatisticsPage.View(answer.ref)) },
                            testTag = "statistics_open_${answer.ref.type.value}_${answer.ref.id}",
                            identity = answer.identity,
                            picture = answer.picture?.let { draw -> { size -> draw(answer.identity.colors, size) } },
                        )
                    }
                }
            }
            if (onExport != null) {
                // The whole history, plans and days, for reading it elsewhere, such as with an AI. It closes the
                // screen, so its reserved error line pads the end instead of opening a gap above it.
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MomentumButton(
                        text = stringResource(R.string.statistics_export),
                        onClick = { exportFailed = !onExport() },
                        modifier = Modifier.fillMaxWidth(),
                        variant = MomentumButtonVariant.Secondary,
                        icon = Icons.Rounded.Share,
                        testTag = "statistics_export",
                    )
                    ReservedMessage(
                        text = if (exportFailed) stringResource(R.string.statistics_export_failed) else null,
                        testTag = "statistics_export_failed",
                    )
                }
            }
        }
    }
}

/** One view's button: whose number, the number, and a small picture of the weeks behind it. */
private class ListAnswer(
    val ref: TrackerRef,
    val label: UiText,
    val identity: ViewIdentity,
    val value: UiText,
    val picture: (@Composable (ViewColors, Modifier) -> Unit)? = null,
)

/** Every view's answer over the last four weeks, each by the question its records are for. */
@Composable
private fun listAnswers(
    state: AppState,
    summary: StatisticsSummary,
    todayKey: String,
    visibility: FeatureVisibilitySettings,
    daysOff: HolidaySchedule,
): Map<TrackerRef, ListAnswer> {
    val today = LocalDate.parse(todayKey)
    val window = remember(todayKey) { calendarWeeksWindow(todayKey, ListRange.weekCount) }
    val substances = remember(state.substanceLogs, state.substanceNoneDays, state.substances, window) { state.substanceStatistics(window) }
    val timers = remember(state.timeLogs, state.time, window, daysOff) { state.time.associate { it.ref.trackerRef to state.timerStatistics(it, window, daysOff) } }
    val measurements = summary.measurements.associateBy { it.configuration.ref.trackerRef }
    val identityOf = LocalTrackerIdentity.current
    return buildMap {
        summary.activity?.let { activity ->
            put(ActivityTrackerRef, ListAnswer(
                ref = ActivityTrackerRef,
                label = UiText.Verbatim(state.activityRules.label),
                identity = state.activityRules.presentation(),
                value = activity.frequency.answer(FrequencyWords.Days, ListRange).value,
                picture = { colors, size -> MiniBars(activity.frequency.weeks.map { it.amount.toDouble() }, colors, size) },
            ))
        }
        summary.consistency.forEach { row ->
            val measurement = measurements[row.ref]
            val timer = timers[row.ref]
            put(row.ref, ListAnswer(
                ref = row.ref,
                label = UiText.Verbatim(row.label),
                identity = identityOf(row.ref),
                value = when {
                    // An older value under "the last 4 weeks" would read as one of them.
                    measurement != null && measurement.last != null && !measurement.loggedInRange -> nothingIn(ListRange)
                    measurement != null -> measurement.answer(measurement.configuration.words(), today).value
                    timer != null -> timer.answer(ListRange).value
                    else -> row.answer().value
                },
                picture = { colors, size ->
                    when {
                        measurement != null -> MiniLine(if (measurement.loggedInRange) measurement.window.trendPoints.map { it.value } else emptyList(), colors, size)
                        timer != null -> MiniBars(timer.weeks.map { it.amount.toDouble() }, colors, size)
                        else -> WeekBars(row.weeks, colors, reveal = { 1f }, modifier = size)
                    }
                },
            ))
        }
        if (visibility.isVisible(DashboardFeature.Substances)) {
            put(SubstancesTrackerRef, ListAnswer(
                ref = SubstancesTrackerRef,
                label = state.substances.viewLabel(),
                identity = state.substances.viewIdentity(),
                value = substances.answer(ListRange).value,
                picture = { colors, size -> MiniDays(substances.days, colors, size) },
            ))
        }
    }
}

/** The streak's calendar, with a key made of the same objects that also counts them. */
@Composable
private fun StreakBlock(
    calendar: StreakCalendar,
    range: StatisticsRange,
    reveal: () -> Float,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StreakCalendarGrid(
            calendar = calendar,
            rowHeight = range.calendarRowHeight,
            description = calendar.spokenSummary(range).resolve(),
            reveal = reveal,
        )
        CalendarKey {
            DrawnKeyItem(text = pluralStringResource(R.plurals.statistics_key_kept, calendar.keptDays, calendar.keptDays)) { drawStreakCoin() }
            if (calendar.frozenDays > 0) {
                DrawnKeyItem(text = pluralStringResource(R.plurals.statistics_key_frozen, calendar.frozenDays, calendar.frozenDays)) { drawFreezeCube() }
            }
            // One token per task, in that task's colours: whose token it was is the point. Its
            // number counts the days it covered, and a day two tokens covered counts for both.
            calendar.tokensByTracker.forEach { (ref, count) ->
                KeyItem(text = pluralStringResource(R.plurals.statistics_key_covered, count, count), symbol = { PassToken(LocalTrackerIdentity.current(ref), Modifier.size(KeySymbolSize)) })
            }
            if (calendar.protectedByOthers) {
                DrawnKeyItem(text = stringResource(R.string.statistics_key_protected)) { drawPassToken(neutralViewColors, stamp = null) }
            }
            if (calendar.missedDays > 0) {
                DrawnKeyItem(text = pluralStringResource(R.plurals.statistics_key_missed, calendar.missedDays, calendar.missedDays)) { drawSpentCoin() }
            }
        }
        // The days themselves, each once, however many tokens covered it: a total under the key,
        // not a kind of day in it. The calendar's spoken summary says it already.
        if (calendar.protectedDays > 0) {
            Text(
                text = pluralStringResource(R.plurals.statistics_streak_protected, calendar.protectedDays, calendar.protectedDays),
                modifier = Modifier.clearAndSetSemantics { },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** How much of the charts is drawn, from none to all whenever [key] changes. Read only while drawing, so nothing is measured again. */
@Composable
internal fun rememberReveal(key: Any?): () -> Float {
    val motionEnabled = platformAnimationsEnabled()
    val reveal = remember { Animatable(1f) }
    LaunchedEffect(key, motionEnabled) {
        if (!motionEnabled) {
            reveal.snapTo(1f)
            return@LaunchedEffect
        }
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(RevealMillis, easing = FastOutSlowInEasing))
    }
    return { reveal.value }
}

private val ListRange = StatisticsRange.FourWeeks
private const val RevealMillis = 600
internal val CardSpacing = 10.dp
