package de.nicolasmahn.momentum.feature.statistics

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.core.time.CalendarWeeksWindow
import de.nicolasmahn.momentum.core.time.calendarWeeksWindow
import de.nicolasmahn.momentum.core.ui.LocalTrackerIdentity
import de.nicolasmahn.momentum.core.ui.MomentumPanes
import de.nicolasmahn.momentum.core.ui.ViewIdentity
import de.nicolasmahn.momentum.core.ui.ViewTheme
import de.nicolasmahn.momentum.domain.ActivityTrackerRef
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.SubstancesTrackerRef
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.TrackerStatisticsContribution
import de.nicolasmahn.momentum.domain.activity.activityRules
import de.nicolasmahn.momentum.domain.activity.routine.WorkoutSession
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.checklist.recordDayFor
import de.nicolasmahn.momentum.domain.mo.TrackerObservation
import de.nicolasmahn.momentum.domain.ref
import de.nicolasmahn.momentum.domain.settings.ViewRef
import de.nicolasmahn.momentum.domain.trackerRef
import de.nicolasmahn.momentum.feature.logactivity.DeleteActivityResult
import de.nicolasmahn.momentum.feature.logactivity.deleteActivity
import de.nicolasmahn.momentum.feature.logactivity.deleteWorkoutSession
import de.nicolasmahn.momentum.feature.logactivity.gym.WorkoutPage
import de.nicolasmahn.momentum.feature.logactivity.identityOf
import de.nicolasmahn.momentum.feature.checklist.presentation
import de.nicolasmahn.momentum.feature.logactivity.route.RoutePage
import de.nicolasmahn.momentum.feature.logactivity.route.recordedRoute
import de.nicolasmahn.momentum.feature.substances.viewIdentity
import java.time.LocalDate

/** Whether what a page is about still exists: an activity anyone did or still lists, a recording or workout that was not removed. */
internal fun AppState.shows(page: StatisticsPage): Boolean = when (page) {
    is StatisticsPage.View -> true
    is StatisticsPage.Activity -> activityRules.activity(page.activityId) != null || activityEntries.any { it.activityId == page.activityId } || sessions.any { it.activityId == page.activityId }
    is StatisticsPage.Recording -> recordedRoute(page.entryId) != null
    is StatisticsPage.Workout -> workout(page.sessionId) != null
}

/** What a page below a view is called and wears, or null for a view's own page, which is called what the view is. */
internal fun AppState.headingOf(page: StatisticsPage): Pair<String, ViewIdentity>? {
    fun activity(id: String): Pair<String, ViewIdentity> {
        val recordedName = activityEntries.firstOrNull { it.activityId == id }?.name ?: id
        return activityRules.activityLabel(id, recordedName) to activityRules.identityOf(id)
    }
    return when (page) {
        is StatisticsPage.View -> null
        is StatisticsPage.Activity -> activity(page.activityId)
        is StatisticsPage.Recording -> activityEntries.firstOrNull { it.id == page.entryId }?.let { activity(it.activityId) }
        is StatisticsPage.Workout -> workout(page.sessionId)?.let { session ->
            val (label, identity) = activity(session.activityId)
            listOfNotNull(label, activityRules.routineDay(session.day)?.label).joinToString(" · ") to identity
        }
    }
}

private fun AppState.workout(sessionId: String): WorkoutSession? = sessions.firstOrNull { it.id == sessionId && it.totalLoggedSets > 0 }

/**
 * One page below the list of statistics. The header already says what it is about, so each page
 * starts with the range, then answers the one question its records are kept for, then shows how
 * that came about.
 */
@Composable
internal fun StatisticsPageScreen(
    page: StatisticsPage,
    state: AppState,
    todayKey: String,
    range: StatisticsRange,
    onRangeChange: (StatisticsRange) -> Unit,
    /** What the page's view gives Statistics; null for a page that is not a view's, or a view that is off. */
    contribution: TrackerStatisticsContribution?,
    observations: List<TrackerObservation>?,
    daysOff: HolidaySchedule,
    onOpen: (StatisticsPage) -> Unit,
    /** The page Back leads to, which this one then does not offer a second time; null where that is no page of Statistics. */
    cameFrom: StatisticsPage?,
    /** Stores a changed state; false when it could not. */
    onStateChange: (AppState) -> Boolean,
    onLeave: () -> Unit,
) {
    val period = Period(range, todayKey, remember(todayKey, range) { calendarWeeksWindow(todayKey, range.weekCount) })
    val choice: @Composable () -> Unit = { RangeChoice(range, onRangeChange) }
    fun openerOf(activityId: String): (() -> Unit)? = StatisticsPage.Activity(activityId).takeUnless { it == cameFrom }?.let { { onOpen(it) } }
    ViewTheme(state.identityOf(page).colors) {
        when (page) {
            is StatisticsPage.Recording -> state.recordedRoute(page.entryId)?.let { recorded ->
                RoutePage(
                    state = state,
                    recorded = recorded,
                    onRemove = {
                        val removed = deleteActivity(state, page.entryId)
                        (removed is DeleteActivityResult.Success && onStateChange(removed.state)).also { stored -> if (stored) onLeave() }
                    },
                    onOpenActivity = openerOf(recorded.entry.activityId),
                    onDone = if (page.justFinished) onLeave else null,
                )
            }
            is StatisticsPage.Workout -> state.workout(page.sessionId)?.let { session ->
                WorkoutPage(
                    state = state,
                    session = session,
                    onRemove = {
                        val removed = deleteWorkoutSession(state, session.id)
                        (removed is DeleteActivityResult.Success && onStateChange(removed.state)).also { stored -> if (stored) onLeave() }
                    },
                    onOpenActivity = openerOf(session.activityId),
                    onDone = if (page.justFinished) onLeave else null,
                )
            }
            is StatisticsPage.Activity -> OneActivityPage(state, page.activityId, period, choice, onOpen)
            is StatisticsPage.View -> when (page.ref) {
                ActivityTrackerRef -> ActivityPage(state, period, choice, onOpen)
                SubstancesTrackerRef -> SubstancesPage(state, period, choice)
                else -> if (contribution != null) TrackerPage(state, contribution, period, observations?.firstOrNull { it.ref == page.ref }, daysOff, choice)
            }
        }
    }
}

/** The stretch of time a page shows. */
internal class Period(val range: StatisticsRange, val todayKey: String, val window: CalendarWeeksWindow) {
    val today: LocalDate = LocalDate.parse(todayKey)

    /** The Monday the range begins on. */
    val start: LocalDate = LocalDate.parse(window.dateKeys.first())
}

@Composable
private fun AppState.identityOf(page: StatisticsPage): ViewIdentity = headingOf(page)?.second ?: when (val ref = (page as? StatisticsPage.View)?.ref) {
    null -> statisticsPresentation()
    ActivityTrackerRef -> activityRules.presentation()
    SubstancesTrackerRef -> substances.viewIdentity()
    else -> LocalTrackerIdentity.current(ref)
}

/** A page's frame: the range and the answer first, its details beside or under them. */
@Composable
internal fun StatisticsPanes(testTag: String, choice: @Composable () -> Unit, leading: @Composable ColumnScope.() -> Unit, detail: @Composable ColumnScope.() -> Unit) {
    MomentumPanes(
        modifier = Modifier.testTag(testTag),
        spacing = 20.dp,
        verticalPadding = 12.dp,
        leading = {
            choice()
            leading()
        },
        detail = detail,
    )
}

/** A checklist's, measurement's, timer's or questions view's page, or the plain weeks of a kind none of these know. */
@Composable
private fun TrackerPage(state: AppState, contribution: TrackerStatisticsContribution, period: Period, rule: TrackerObservation?, daysOff: HolidaySchedule, choice: @Composable () -> Unit) {
    val ref: TrackerRef = contribution.ref
    val consistency = remember(contribution, period.todayKey, period.range, rule, daysOff) {
        rule?.let { keptConsistency(it, contribution.label, period.window, period.today, daysOff) }
            ?: featureConsistency(contribution.statistics, ref, contribution.label, period.window)
    }
    val checklist = state.checklists.firstOrNull { ViewRef.Checklist(it.id).trackerRef == ref }
    val measurement = state.measurements.firstOrNull { it.ref.trackerRef == ref }
    val timer = state.time.firstOrNull { it.ref.trackerRef == ref }
    val questions = state.questions.firstOrNull { it.ref.trackerRef == ref }
    when {
        checklist != null -> ChecklistPage(state, checklist, consistency, period, firstDay = rule?.firstDay?.let(checklist::recordDayFor) ?: contribution.firstRecordedDay, daysOff, choice)
        measurement != null -> MeasurementPage(state, measurement, period, choice)
        timer != null -> TimerPage(state, timer, consistency, period, daysOff, choice)
        questions != null -> QuestionsPage(state, questions, consistency, period, choice)
        else -> PlainPage(contribution, consistency, period, choice)
    }
}

private val TrackerStatisticsContribution.firstRecordedDay: LocalDate?
    get() = statistics.recordedDateKeys.minOrNull()?.let(LocalDate::parse)
