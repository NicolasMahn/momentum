package de.nicolasmahn.momentum.feature.statistics

import de.nicolasmahn.momentum.core.time.calendarWeeksWindow
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.Dated
import de.nicolasmahn.momentum.domain.substance.SubstanceKind
import de.nicolasmahn.momentum.domain.substance.SubstanceLog
import de.nicolasmahn.momentum.domain.substance.SubstanceNoneDay
import de.nicolasmahn.momentum.domain.substance.SubstanceSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A day without is one somebody logged as such. A day nobody logged is told apart from it, everywhere. */
class SubstanceStatisticsTest {
    private val alcohol = SubstanceKind.ALCOHOL.id
    private val coffee = SubstanceKind.COFFEE.id
    private val today = "2026-12-26"
    private val window = calendarWeeksWindow(today, StatisticsRange.FourWeeks.weekCount)

    private val staying = SubstanceSettings(tracked = setOf(alcohol, coffee), stayingAway = Dated.always(setOf(alcohol)))
    private val records = AppState(
        substances = staying,
        substanceLogs = listOf(use(alcohol, "2026-12-19"), use(coffee, "2026-12-20"), use(coffee, "2026-12-19")),
        substanceNoneDays = listOf(SubstanceNoneDay("2026-12-18", 1), SubstanceNoneDay("2026-12-22", 1)),
    )

    @Test
    fun aDayNobodyLoggedIsNeitherWithNorWithout() {
        val statistics = records.substanceStatistics(window)
        fun mark(day: String) = statistics.days.single { it.dateKey == day }.mark

        assertEquals(SubstanceDayMark.Nothing, mark("2026-12-17"))
        assertEquals(SubstanceDayMark.Without, mark("2026-12-18"))
        assertEquals(SubstanceDayMark.WithUse, mark("2026-12-19"))
        // Only coffee, which the person does not stay away from.
        assertEquals(SubstanceDayMark.Without, mark("2026-12-20"))
        assertEquals(SubstanceDayMark.NotLogged, mark("2026-12-21"))
        // Today may still be logged, and tomorrow is only a place.
        assertEquals(SubstanceDayMark.Nothing, mark("2026-12-26"))
        assertEquals(SubstanceDayMark.Nothing, mark("2026-12-27"))
        assertEquals(listOf(3, 1, 4), listOf(statistics.without, statistics.withUse, statistics.notLogged))
        assertEquals(listOf(SubstanceKind.ALCOHOL), statistics.only)
    }

    @Test
    fun someoneWhoStaysAwayFromNothingIsToldEverythingTheyTrack() {
        val statistics = records.copy(substances = SubstanceSettings(tracked = setOf(alcohol, coffee))).substanceStatistics(window)
        assertEquals(SubstanceDayMark.WithUse, statistics.days.single { it.dateKey == "2026-12-20" }.mark)
        assertNull(statistics.only)
    }

    /** A substance no longer tracked stays in the log, and says nothing of the one stayed away from. */
    @Test
    fun aUseOfOneTrackedBeforeDoesNotCountAgainstStayingAway() {
        val statistics = records.copy(substances = staying.copy(tracked = setOf(alcohol))).substanceStatistics(window)
        assertEquals(SubstanceDayMark.Without, statistics.days.single { it.dateKey == "2026-12-20" }.mark)
        assertEquals(1, statistics.withUse)
        assertNull(statistics.only)
    }

    /** Fewer days than before is only said where the records reach back that far. */
    @Test
    fun theDaysBeforeAreComparedOnlyWhereTheyWereLogged() {
        assertEquals(listOf(null, null), records.substanceStatistics(window).uses.map { it.daysBefore })

        val longer = records.copy(substanceLogs = records.substanceLogs + listOf(use(alcohol, "2026-10-30"), use(alcohol, "2026-11-05"), use(alcohol, "2026-11-20")))
        val drinks = longer.substanceStatistics(window).uses.single { it.substance == SubstanceKind.ALCOHOL }
        assertEquals(1, drinks.days)
        // The 27 days before Monday, 30 November reach back to 3 November.
        assertEquals(2, drinks.daysBefore)
    }

    private fun use(substance: String, dateKey: String) = SubstanceLog("$substance-$dateKey", substance, dateKey, 1)
}
