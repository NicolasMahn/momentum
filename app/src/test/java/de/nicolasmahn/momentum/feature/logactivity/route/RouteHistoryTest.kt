package de.nicolasmahn.momentum.feature.logactivity.route

import android.content.Context
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import de.nicolasmahn.momentum.core.text.resolve
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ActivityEntry
import de.nicolasmahn.momentum.domain.activity.DistanceUnit
import de.nicolasmahn.momentum.domain.activity.route.RouteSplit
import de.nicolasmahn.momentum.domain.activity.route.straightRoute
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A recording is told beside the one before it of the same activity, in numbers a person can subtract themselves. */
@RunWith(RobolectricTestRunner::class)
class RouteHistoryTest {
    private val firstRun = recording("first", "2026-12-12", time = 1, kilometers = 5.0, secondsPerKilometer = 300)
    private val shortTry = recording("try", "2026-12-15", time = 2, kilometers = 0.02, secondsPerKilometer = 300)
    private val ride = recording("ride", "2026-12-18", time = 3, kilometers = 20.0, secondsPerKilometer = 150, activity = "cycling")
    private val secondRun = recording("second", "2026-12-19", time = 4, kilometers = 6.5, secondsPerKilometer = 306)
    private val state = AppState(activityEntries = listOf(firstRun, shortTry, ride, secondRun))

    @Test
    fun aRunIsComparedWithTheLastOneOfItsActivityThatWentAnywhere() {
        val comparison = requireNotNull(state.comparisonOf(requireNotNull(state.recordedRoute("second")), DistanceUnit.Kilometers))

        assertEquals("first", comparison.previous.entry.id)
        assertEquals(BigDecimal("1.50"), comparison.further)
        assertEquals(6L, comparison.slowerBy)
        assertEquals("1.50 km further, 6 s per km slower", comparison.text().resolve(resources()))
    }

    @Test
    @Config(qualifiers = "de")
    fun itSaysTheSameInGerman() {
        val comparison = requireNotNull(state.comparisonOf(requireNotNull(state.recordedRoute("second")), DistanceUnit.Kilometers))
        assertEquals("1,50 km weiter, 6 s pro km langsamer", comparison.text().resolve(resources()))
    }

    /** What is said is the difference of the two numbers on screen, never of the exact ones behind them. */
    @Test
    fun theDifferenceIsOfTheNumbersAsShown() {
        val shown = AppState(activityEntries = listOf(
            recording("a", "2026-12-12", time = 1, kilometers = 5.004, secondsPerKilometer = 300),
            recording("b", "2026-12-19", time = 2, kilometers = 5.016, secondsPerKilometer = 300),
        ))
        val comparison = requireNotNull(shown.comparisonOf(requireNotNull(shown.recordedRoute("b")), DistanceUnit.Kilometers))
        assertEquals(BigDecimal("0.02"), comparison.further)
    }

    @Test
    fun theFirstRecordingAndOneThatWentNowhereAreComparedWithNothing() {
        assertNull(state.comparisonOf(requireNotNull(state.recordedRoute("first")), DistanceUnit.Kilometers))
        assertNull(state.comparisonOf(requireNotNull(state.recordedRoute("try")), DistanceUnit.Kilometers))
    }

    /** On a long route five stand together, and what is left at the end never counts as a whole one. */
    @Test
    fun everySplitIsNamedByWhatItHolds() {
        fun names(vararg meters: Double) = meters.map { RouteSplit(it, seconds = it) }.pieces(DistanceUnit.Kilometers).map { (name, _) -> name.resolve(resources()) }
        val wholes = DoubleArray(16) { 1_000.0 }

        assertEquals(listOf("1 km", "2 km", "0.30 km"), names(1_000.0, 1_000.0, 300.0))
        assertEquals(listOf("1–5 km", "6–10 km", "11–15 km", "16 km"), names(*wholes))
        assertEquals(listOf("1–5 km", "6–10 km", "11–15 km", "16–17 km", "0.10 km"), names(*wholes, 1_000.0, 100.0))
    }

    private fun resources(): Resources = ApplicationProvider.getApplicationContext<Context>().resources

    private fun recording(id: String, dateKey: String, time: Long, kilometers: Double, secondsPerKilometer: Long, activity: String = "jogging") =
        ActivityEntry(id, activity, activity, dateKey, time, route = straightRoute(kilometers, secondsPerKilometer))
}
