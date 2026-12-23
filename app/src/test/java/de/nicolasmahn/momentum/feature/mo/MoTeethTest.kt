package de.nicolasmahn.momentum.feature.mo

import de.nicolasmahn.momentum.domain.CheckpointPart
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.TrackerTypeId
import de.nicolasmahn.momentum.domain.checklist.Checkpoint
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.MoMotif
import de.nicolasmahn.momentum.domain.mo.MoContentKey
import de.nicolasmahn.momentum.domain.mo.MoMood
import de.nicolasmahn.momentum.domain.mo.MoNeglect
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.domain.mo.MoStreak
import de.nicolasmahn.momentum.domain.mo.MoViewKind
import de.nicolasmahn.momentum.domain.reminder.Bedtime
import de.nicolasmahn.momentum.domain.reminder.ReminderSettings
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Bad teeth show only while a person can do something about them, whatever their checklist looks like. */
class MoTeethTest {
    private val ref = TrackerRef(TrackerTypeId("checklist"), "any-id")
    private val morning = checkpoint("morning", 8)
    private val noon = checkpoint("noon", 13)
    private val evening = checkpoint("evening", 21)

    @Test
    fun betweenADoneMorningAndTheEveningHisTeethAreFine() {
        val morningDone = listOf(evening)

        assertNull(teeth(morningDone, "12:33"))
        assertNull("asked for, but not late", teeth(morningDone, "21:59"))
        assertEquals(MoNeglect.Dire, teeth(morningDone, "22:00"))
    }

    @Test
    fun anOpenMorningShowsOnceItIsAnHourLate() {
        val nothingDone = listOf(morning, evening)

        assertNull(teeth(nothingDone, "08:59"))
        assertEquals(MoNeglect.Dire, teeth(nothingDone, "09:00"))
    }

    @Test
    fun everyCheckpointCountsHoweverManyThereAre() {
        assertNull(teeth(listOf(noon, evening), "13:59"))
        assertEquals(MoNeglect.Dire, teeth(listOf(noon, evening), "14:00"))
        assertNull(teeth(listOf(evening), "14:00"))
    }

    @Test
    fun aCheckpointWithoutAReminderIsLateByTheCheckInTime() {
        val silent = listOf(morning.copy(remind = false))

        assertNull(teeth(silent, "20:59"))
        assertEquals(MoNeglect.Dire, teeth(silent, "21:00"))
    }

    @Test
    fun aFinishedDayShowsNothingAfterAnyWeek() = assertNull(teeth(emptyList(), "23:00"))

    private fun teeth(open: List<Checkpoint>, time: String): MoNeglect? {
        val mood = MoMood(
            state = MoState.Steady,
            dueToday = 1,
            daysCold = 0,
            streak = MoStreak(days = 5, freezes = 1, freezeCapacity = 3, week = emptyList(), weekCanEarnFreeze = false),
            missingTrackersToday = if (open.isEmpty()) emptyList() else listOf(ref),
            trackerOpenParts = mapOf(ref to open.map { CheckpointPart(it.id) }),
            trackerCheckpoints = mapOf(ref to listOf(morning, noon, evening).map { all -> open.firstOrNull { it.id == all.id } ?: all }),
            trackerContent = mapOf(ref to MoContentKey(MoViewKind.Checklist, MoMotif.Teeth)),
            trackerNeglect = mapOf(ref to MoNeglect.Dire),
        )
        return moPicture(mood, ReminderSettings(), LocalDateTime.parse("2026-12-23T$time"), Bedtime(LocalTime.of(7, 0), fixedBedtime = null)).look.teethNeglect
    }

    private fun checkpoint(id: String, hour: Int) = Checkpoint(id, CheckpointTime.Fixed(LocalTime.of(hour, 0)), remind = true)
}
