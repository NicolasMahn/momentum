package de.nicolasmahn.momentum.app

import de.nicolasmahn.momentum.domain.checklist.ChecklistItem
import de.nicolasmahn.momentum.domain.checklist.ChecklistTarget
import de.nicolasmahn.momentum.domain.checklist.Dated
import de.nicolasmahn.momentum.domain.checklist.WhenAway
import de.nicolasmahn.momentum.domain.holiday.DayRange
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.mo.FreeReason
import de.nicolasmahn.momentum.domain.mo.MoChoices
import de.nicolasmahn.momentum.domain.mo.MoEvaluation
import de.nicolasmahn.momentum.domain.mo.freeToday
import de.nicolasmahn.momentum.domain.mo.trackerDueMinutes
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.feature.tracker.TrackerHomeStatus
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What can stay open at no cost is decided once, so on every day of every kind of view Home, the
 * due times and the tokens tell the same story, whatever a person asked Mo to leave alone.
 */
class FreeTodayTest {
    private val start = LocalDate.parse("2026-11-09")
    private val holidays = HolidaySchedule(listOf(DayRange(LocalDate.parse("2026-11-18"), LocalDate.parse("2026-11-26"))))

    private fun state(away: WhenAway) = EverydayViews.state().let { state ->
        state.copy(
            measurements = state.measurements.map { it.copy(whenAway = Dated.always(away)) },
            checklists = state.checklists.map { checklist ->
                if (checklist.id != "supplements") checklist
                else checklist.copy(items = listOf(ChecklistItem("creatine", "Creatine", target = ChecklistTarget.PerWeek(3))))
            },
        )
    }

    @Test fun homeTheDueTimesAndTheTokensAgreeOnWhatIsFree() {
        val reasons = mutableSetOf<FreeReason>()
        for (away in listOf(WhenAway.Due, WhenAway.Optional, WhenAway.Excused)) for (day in 0L until 21L) {
            val today = start.plusDays(day)
            val evaluation = MoEvaluation(state(away), FeatureVisibilitySettings(), today, holidays, rewardStart = LocalDate.parse("2026-10-01"))
            val started = evaluation.observations.filter { it.firstDay != null }.mapTo(mutableSetOf()) { it.ref }
            val asked = evaluation.moodWith(MoChoices())
            val quieted = evaluation.moodWith(MoChoices(tasks = started))
            for (mood in listOf(asked, quieted)) {
                val home = mood.homeStatuses(started)
                started.forEach { ref ->
                    val at = "$ref on $today, $away"
                    val free = mood.freeToday(ref)
                    val status = home[ref]
                    // What was recorded today shows its check, also while the week is still short.
                    if (status != TrackerHomeStatus.Done) assertEquals(at, free != null && !free.asked, status is TrackerHomeStatus.Free)
                    if (free == null) return@forEach
                    reasons += free.reason
                    assertFalse(at, ref in mood.missingTrackersToday || ref in mood.tokenOpenTrackers)
                    assertEquals(at, free.asked, mood.trackerDueMinutes(ref, EverydayViews.reminders).isNotEmpty())
                }
            }
            assertTrue("$today", started.none { quieted.freeToday(it)?.asked == true })
            assertEquals("$today", asked.streak, quieted.streak)
        }
        assertEquals(FreeReason.entries.toSet(), reasons)
    }
}
