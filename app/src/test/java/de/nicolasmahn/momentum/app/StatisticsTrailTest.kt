package de.nicolasmahn.momentum.app

import androidx.compose.runtime.saveable.SaverScope
import de.nicolasmahn.momentum.domain.ActivityTrackerRef
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.TrackerTypeId
import de.nicolasmahn.momentum.feature.statistics.StatisticsPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Back from a page of Statistics leads where the person came from, across process death too. */
class StatisticsTrailTest {
    private val list = NavigationTarget(AppDestination.Statistics)
    private val activity = page(StatisticsPage.View(ActivityTrackerRef))
    private val jogging = page(StatisticsPage.Activity("jogging"))
    private val run = page(StatisticsPage.Recording("run-1"))
    private val activityScreen = NavigationTarget(AppDestination.Activity, loggedDateKey = "2026-12-25")

    @Test
    fun backRetracesTheWayHoweverThePageWasReached() {
        val fromTheList = walked(list, activity, jogging, run)
        assertEquals(jogging, fromTheList.back { true })
        assertEquals(listOf(list, activity), fromTheList.going(run, jogging).places)

        // The same recording opened from its day leads back to that day.
        assertEquals(activityScreen, walked(activityScreen, run).back { true })
    }

    @Test
    fun aPlaceThatNoLongerOpensIsSkippedAndOpeningAPlaceAgainIsNoStep() {
        val trail = walked(list, activity, jogging, run)
        assertEquals(activity, trail.back { it != jogging })
        assertEquals(trail, trail.going(run, run))
        assertEquals(list, StatisticsTrail().back { true })
        // Leaving Statistics ends the trail.
        assertEquals(StatisticsTrail(), trail.going(run, NavigationTarget(AppDestination.Home)))
    }

    @Test
    fun theTrailSurvivesARestart() {
        val view = NavigationTarget(AppDestination.Tracker, tracker = TrackerRef(TrackerTypeId("measurement"), "weight"))
        val trail = StatisticsTrail(listOf(view, activityScreen, list, jogging))
        val saved = requireNotNull(with(StatisticsTrail.Saver) { SaverScope { true }.save(trail) })
        assertEquals(trail, StatisticsTrail.Saver.restore(saved))
    }

    /** An ID may hold any character, and the key of each page reads back as that page. */
    @Test
    fun everyPageReadsBackFromItsKey() {
        listOf(
            StatisticsPage.View(TrackerRef(TrackerTypeId("checklist"), "chk/one two")),
            StatisticsPage.Activity("act_a/b"),
            StatisticsPage.Workout("2026-12-22-a/1"),
            StatisticsPage.Workout("2026-12-22-a/1", justFinished = true),
            StatisticsPage.Recording("1763366400000"),
            StatisticsPage.Recording("1763366400000", justFinished = true),
        ).forEach { page -> assertEquals(page, StatisticsPage.fromKey(page.key)) }
        assertNull(StatisticsPage.fromKey("something/else"))
        assertNull(StatisticsPage.fromKey(""))
    }

    private fun page(page: StatisticsPage) = NavigationTarget(AppDestination.StatisticsPage, statisticsPage = page)

    private fun walked(vararg places: NavigationTarget): StatisticsTrail =
        places.toList().zipWithNext().fold(StatisticsTrail()) { trail, (from, to) -> trail.going(from, to) }
}
