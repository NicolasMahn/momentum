package de.nicolasmahn.momentum.feature.statistics

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.TrackerTypeId
import de.nicolasmahn.momentum.domain.compatibility.MoNeed
import de.nicolasmahn.momentum.domain.compatibility.ReadingTimeId
import de.nicolasmahn.momentum.domain.measurement.MeasurementRecord
import de.nicolasmahn.momentum.domain.measurement.asMeasurementLogs
import de.nicolasmahn.momentum.domain.measurement.withWeight
import de.nicolasmahn.momentum.domain.mo.MoDayMark
import de.nicolasmahn.momentum.domain.mo.MoDayRecord
import de.nicolasmahn.momentum.domain.mo.MoStreak
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.domain.time.TimeLog
import de.nicolasmahn.momentum.domain.trackerRef
import de.nicolasmahn.momentum.feature.weight.transcript
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Statistics says what it counts: each task's tokens as the days they covered, a plain mark for a
 * day a token no task of Mo's protected, and the protected days counted under the calendar and in
 * what TalkBack hears of it. Under it every view is a button that answers for the last four weeks
 * and leads to its page; a view that is gone has none.
 */
@RunWith(RobolectricTestRunner::class)
class StatisticsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.parse("2026-10-16")
    private val tuesday = LocalDate.parse("2026-10-13")
    private val thursday = LocalDate.parse("2026-10-15")

    /**
     * Weight's token covered Tuesday and a made view's token Thursday, the streak's reading of
     * the week; Weight was hidden from Wednesday. Every other day was kept.
     */
    private val streak = MoStreak(
        days = 4,
        freezes = 0,
        freezeCapacity = 3,
        week = List(7) { MoDayMark.Upcoming },
        weekCanEarnFreeze = true,
        history = (0L..3L).map { tuesday.minusDays(1).plusDays(it) }.map { day ->
            when (day) {
                tuesday -> MoDayRecord(day, MoDayMark.Protected, coveredTrackers = setOf(MoNeed.Weight.view.trackerRef))
                thursday -> MoDayRecord(day, MoDayMark.Protected, coveredTrackers = setOf(TrackerRef(TrackerTypeId("measurement"), "msr_k2p9")))
                else -> MoDayRecord(day, MoDayMark.Perfect)
            }
        },
    )
    private val hiddenFromWednesday = FeatureVisibilitySettings(disabledFeatures = emptySet())
        .withVisibility(MoNeed.Weight.view, visible = false, today = tuesday.plusDays(1))

    private var state by mutableStateOf(AppState())
    private var opened: StatisticsPage? = null

    private fun show(shown: AppState, visibility: FeatureVisibilitySettings = FeatureVisibilitySettings(disabledFeatures = emptySet())) {
        state = shown
        compose.setContent {
            WorkoutTrackerTheme {
                StatisticsScreen(state = state, todayKey = today.toString(), featureVisibility = visibility, streak = streak, onOpen = { opened = it })
            }
        }
    }

    private fun said(text: String) = assertTrue(compose.transcript().toString(), compose.transcript().any { text in it })

    /** The line that tried to say what the numbers count is gone; the calendar's own key says it in German. */
    @Test
    @Config(qualifiers = "de")
    fun noScopeLineAndTheKeySpeaksGerman() {
        show(AppState().withWeight())
        compose.onNodeWithTag("statistics_scope").assertDoesNotExist()
        said("2 geschützte Tage")
    }

    /**
     * Tuesday's Weight token stays in the key after Weight was hidden on Wednesday, counted as the
     * day it covered; the made view's token is named by the plain mark; and the days protected are
     * counted, once each, under the calendar and in what is heard of it.
     */
    @Test
    fun theKeyCountsDaysCoveredAndProtectedWhateverIsShownToday() {
        show(AppState().withWeight(), hiddenFromWednesday)

        compose.onNodeWithTag("statistics_open_measurement_weight").assertDoesNotExist()
        said("1 day covered")
        said("protected")
        said("2 protected days")
        compose.onNodeWithContentDescription("2 protected days", substring = true).assertExists()
    }

    /** The list is over the last four weeks, so an older weight is not shown as if it were of them. */
    @Test
    fun aMeasurementNotLoggedLatelySaysSo() {
        show(AppState(measurementLogs = listOf(MeasurementRecord("2026-06-02", 0L, 80.0)).asMeasurementLogs("weight")).withWeight())
        said("Nothing logged in the last 4 weeks")
        assertTrue(compose.transcript().none { "80" in it })
    }

    /** A view that is gone, Reading here, has no button, though its records would fill one. */
    @Test
    fun everyShownViewIsAButtonThatAnswersAndOpensItsPage() {
        val records = AppState(
            timeLogs = listOf(TimeLog(ReadingTimeId, today.toString(), 0L, minutes = 20)),
            measurementLogs = listOf(MeasurementRecord(today.toString(), 0L, 80.0)).asMeasurementLogs("weight"),
        )
        show(records)

        compose.onNodeWithTag("statistics_open_time_reading").assertDoesNotExist()
        compose.onNodeWithTag("statistics_open_measurement_weight").assertDoesNotExist()
        // The range belongs to the pages, where it changes what is looked at.
        compose.onNodeWithTag("statistics_range_year").assertDoesNotExist()

        state = records.withWeight()
        compose.waitForIdle()
        compose.onNodeWithTag("statistics_open_measurement_weight").performScrollTo().assert(hasAnyDescendant(hasText("80 ⁨kg⁩")).or(hasText("80 ⁨kg⁩"))).performClick()
        assertEquals(StatisticsPage.View(MoNeed.Weight.view.trackerRef), opened)
        compose.onNodeWithTag("statistics_open_time_reading").assertDoesNotExist()
    }
}
