package de.nicolasmahn.momentum.gallery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.domain.ActivityTrackerRef
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.SubstancesTrackerRef
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.activity.GymActivityId
import de.nicolasmahn.momentum.domain.activity.JoggingActivityId
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.mo.MoEvaluation
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.trackerRef
import de.nicolasmahn.momentum.domain.trackerStatisticsContributions
import de.nicolasmahn.momentum.feature.statistics.StatisticsPage
import de.nicolasmahn.momentum.feature.statistics.StatisticsPageScreen
import de.nicolasmahn.momentum.feature.statistics.StatisticsRange
import java.time.LocalDate

/** Every page below the list of statistics, over the demo half-year, and the states a page has before there is much to say. */
internal val statisticsPageSpecimens: List<GallerySpecimen> by lazy {
    val newestRun = fixtureAppState.activityEntries.filter { it.route != null }.maxBy { it.timestampMillis }.id
    val oldestRun = fixtureAppState.activityEntries.filter { it.route != null }.minBy { it.timestampMillis }.id
    val newestWorkout = fixtureAppState.sessions.filter { it.totalLoggedSets > 0 }.maxBy { it.dateKey }.id
    listOf(
        GallerySpecimen("A recording, just finished") { PageSpecimen(StatisticsPage.Recording(newestRun, justFinished = true), height = 1000.dp) },
        GallerySpecimen("The first recording") { PageSpecimen(StatisticsPage.Recording(oldestRun), height = 900.dp) },
        GallerySpecimen("Activity") { PageSpecimen(StatisticsPage.View(ActivityTrackerRef)) },
        GallerySpecimen("Jogging, with routes") { PageSpecimen(StatisticsPage.Activity(JoggingActivityId), height = 1100.dp) },
        GallerySpecimen("Gym, with weights") { PageSpecimen(StatisticsPage.Activity(GymActivityId), StatisticsRange.ThreeMonths, height = 1000.dp) },
        GallerySpecimen("A workout, just finished") { PageSpecimen(StatisticsPage.Workout(newestWorkout, justFinished = true), height = 1000.dp) },
        GallerySpecimen("A measurement") { PageSpecimen(StatisticsPage.View(DemoTask.Weight.view.trackerRef)) },
        GallerySpecimen("A checklist") { PageSpecimen(StatisticsPage.View(DemoTask.Care.view.trackerRef)) },
        GallerySpecimen("A timer") { PageSpecimen(StatisticsPage.View(DemoTask.Reading.view.trackerRef), StatisticsRange.ThreeMonths) },
        GallerySpecimen("Questions") { PageSpecimen(StatisticsPage.View(DemoTask.Eating.view.trackerRef)) },
        GallerySpecimen("Substances") { PageSpecimen(StatisticsPage.View(SubstancesTrackerRef), StatisticsRange.Year) },
        GallerySpecimen("Nothing logged yet") { PageSpecimen(StatisticsPage.View(DemoTask.Weight.view.trackerRef), state = AppState(measurements = listOf(DemoWeightMeasurement)), height = 300.dp) },
    )
}

@Composable
private fun PageSpecimen(
    page: StatisticsPage,
    initialRange: StatisticsRange = StatisticsRange.FourWeeks,
    state: AppState = fixtureAppState,
    height: Dp = 860.dp,
) {
    var range by rememberSaveable { mutableStateOf(initialRange) }
    val shown = remember { FeatureVisibilitySettings(disabledFeatures = emptySet()) }
    val ref: TrackerRef? = (page as? StatisticsPage.View)?.ref
    ScreenFrame(height = height) {
        StatisticsPageScreen(
            page = page,
            state = state,
            todayKey = FixtureTodayKey,
            range = range,
            onRangeChange = { range = it },
            contribution = remember(state, ref) { state.trackerStatisticsContributions(shown).firstOrNull { it.ref == ref } },
            observations = remember(state) { MoEvaluation(state, shown, LocalDate.parse(FixtureTodayKey), HolidaySchedule()).observations },
            daysOff = HolidaySchedule(),
            onOpen = {},
            cameFrom = null,
            onStateChange = { true },
            onLeave = {},
        )
    }
}
