package de.nicolasmahn.momentum.app

import de.nicolasmahn.momentum.domain.DayProgress
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.mo.FreeReason
import de.nicolasmahn.momentum.domain.mo.MoMood
import de.nicolasmahn.momentum.domain.mo.canQuiet
import de.nicolasmahn.momentum.domain.mo.freeToday
import de.nicolasmahn.momentum.domain.mo.settledByToken
import de.nicolasmahn.momentum.feature.tracker.TrackerHomeStatus

internal fun trackerHomeStatus(progress: DayProgress?): TrackerHomeStatus = when {
    progress == null -> TrackerHomeStatus.None
    progress.isComplete -> if (progress.assumed) TrackerHomeStatus.Kept else TrackerHomeStatus.Done
    else -> TrackerHomeStatus.Open(progress.done, progress.parts)
}

/**
 * Each task's standing today as its Home row shows it. One that can stay open at no cost
 * ([freeToday]) is open until its "Zz" is pressed. A reservation settles the row
 * only once Mo has nothing left to ask.
 * [started] are the tasks with a first record. Before it a week's amount asks nothing yet, but one
 * that is not asked for shows so.
 *
 * A week's amount in the streak is judged on its Sunday, so that day it is done only once the
 * week's goal is reached: minutes that leave the week short still cost a token at the close.
 */
internal fun MoMood.homeStatuses(started: Set<TrackerRef>): Map<TrackerRef, TrackerHomeStatus> {
    val open = TrackerHomeStatus.Open(0, 1)
    val recorded = trackerProgress.mapValues { (ref, progress) ->
        if (ref in weekJudgedTrackers && ref in tokenOpenTrackers && streak.standings[ref]?.openToday == true) open else trackerHomeStatus(progress)
    }
    // A week's amount judges no single day, so its row stands for the week: kept once the week's
    // goal is reached, open until then. A week that asks for nothing has no goal to reach.
    val weeks = trackerWeeklyRemainders.filterKeys { it !in trackerProgress && it in started }
        .mapValues { (ref, remainder) -> if (remainder == 0 && freeReasons[ref] != FreeReason.NothingDue) TrackerHomeStatus.Kept else open }
    val unjudged = freeReasons.filter { (ref, reason) -> canQuiet(ref) && (reason != FreeReason.WeekOpen || ref in quietedTrackersToday) }.mapValues { open }
    return (unjudged + recorded + weeks).mapValues { (ref, status) ->
        val free = freeToday(ref)
        when {
            free == null || status !is TrackerHomeStatus.Open || status.done > 0 -> status
            free.asked -> status.copy(free = free.reason)
            else -> TrackerHomeStatus.Free(free.reason)
        }
    } + settledByToken.associateWith { TrackerHomeStatus.Covered }
}

/**
 * Substances' row stands for the check-in about yesterday whenever its goal asks nothing of today,
 * as a weekly goal does on most days. An answer settles it whatever it was, a use included. Mo and
 * the streak never see this, so it neither rewards the answer nor hides a gap.
 */
internal fun substancesHomeStatus(status: TrackerHomeStatus?, checkInAnswered: Boolean): TrackerHomeStatus = when (status) {
    null, TrackerHomeStatus.None -> if (checkInAnswered) TrackerHomeStatus.Done else TrackerHomeStatus.None
    TrackerHomeStatus.Done -> TrackerHomeStatus.Kept
    else -> status
}
