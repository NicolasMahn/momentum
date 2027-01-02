package de.nicolasmahn.momentum.domain.mo

import de.nicolasmahn.momentum.domain.CheckpointPart
import de.nicolasmahn.momentum.domain.DayPart
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.WholeDay
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.dueTime
import de.nicolasmahn.momentum.domain.reminder.ReminderSettings
import de.nicolasmahn.momentum.domain.reminder.timing
import de.nicolasmahn.momentum.domain.reminder.toLocalTime
import java.time.LocalTime

internal data class MoObligation(val part: DayPart, val since: LocalTime)

/**
 * Configured checkpoints supply deadlines, and the workout reminder the deadline of a task it asks
 * for; every other task is asked at the check-in time. Marks of a miss no longer owe a reminder.
 */
internal fun MoMood.trackerObligations(reminders: ReminderSettings): Map<TrackerRef, List<MoObligation>> {
    val configured = trackerCheckpoints
    return (missingTrackersToday + freeTrackersToday).distinct().associateWith { ref ->
        trackerStillOwed(ref).map { part ->
            val checkpoint = configured[ref].orEmpty().let { available ->
                if (part is CheckpointPart) available.firstOrNull { it.id == part.checkpointId } else available.singleOrNull()
            }
            MoObligation(part, checkpoint?.dueTime(reminders.timing) ?: dueWithoutCheckpoint(ref, reminders))
        }
    }
}

/** When a task without checkpoints is due: at the workout reminder on a day that reminder comes for it, else at the check-in. */
private fun MoMood.dueWithoutCheckpoint(ref: TrackerRef, reminders: ReminderSettings): LocalTime =
    if (ref in workoutRemindedTrackers) CheckpointTime.Fixed(reminders.workout.fixedTime.toLocalTime()).dueTime(reminders.workout.enabled, reminders.timing)
    else reminders.timing.checkIn

fun MoMood.trackerStillOpen(ref: TrackerRef): List<DayPart> = trackerOpenParts[ref] ?: listOf(WholeDay)

fun MoMood.trackerStillOwed(ref: TrackerRef): List<DayPart> = trackerStillOpen(ref) - trackerMissedParts[ref].orEmpty().toSet()

/**
 * The tasks a free day covers today that owe nothing, as Activity on a rest day its week
 * names, or on a planned day a person said they rest on. Such a day cannot turn into a miss, so
 * it is settled: the day is whole without it, and Mo is never angry about it, though its row
 * stays open until the "Zz" is pressed. A planned workout nothing was said about is not one of them.
 */
val MoMood.restingTrackersToday: List<TrackerRef>
    get() = freeTrackersToday.filter { trackerStillOwed(it).isEmpty() }

/**
 * When each still-owed part of [ref] is due today, as minutes since the habit day began at 04:00,
 * earliest first: the times Mo counts from ([trackerObligations]), so Home and Mo agree on what is
 * late. A week's amount not reached yet is due at its own checkpoint every day of the week, and so
 * is a free task Mo asks for ([freeToday]), unless it is quieted for today or, on its Sunday, tokens are set aside
 * for it. A task not owed today is empty.
 */
fun MoMood.trackerDueMinutes(ref: TrackerRef, reminders: ReminderSettings): List<Int> {
    val owed = trackerObligations(reminders)[ref]?.map { it.since }?.ifEmpty { null } ?: run {
        val asked = freeToday(ref)?.asked ?: (ref !in freeReasons && (trackerWeeklyRemainders[ref] ?: 0) > 0 && ref !in chosenTrackersToday)
        val checkpoints = freeCheckpoints[ref] ?: trackerCheckpoints[ref].orEmpty()
        if (asked) checkpoints.map { it.dueTime(reminders.timing) }.ifEmpty { listOf(dueWithoutCheckpoint(ref, reminders)) } else emptyList()
    }
    return owed.map(::habitDayMinuteOf).sorted()
}
