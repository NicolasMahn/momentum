package de.nicolasmahn.momentum.app

import de.nicolasmahn.momentum.domain.DayProgress
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.mo.MoMood
import de.nicolasmahn.momentum.domain.mo.restingTrackersToday
import de.nicolasmahn.momentum.domain.mo.settledByToken
import de.nicolasmahn.momentum.feature.tracker.TrackerHomeStatus

internal fun trackerHomeStatus(progress: DayProgress?): TrackerHomeStatus = when {
    progress == null -> TrackerHomeStatus.None
    progress.isComplete -> if (progress.assumed) TrackerHomeStatus.Kept else TrackerHomeStatus.Done
    else -> TrackerHomeStatus.Open(progress.done, progress.parts)
}

/**
 * Each task's standing today as its Home row shows it. A task a free day covers rests when
 * nothing is asked of it, as Activity on a rest day, and is open and optional while Mo still asks,
 * as a planned workout. A reservation settles the row only once Mo has nothing left to ask.
 * [started] are the tasks with a first record. Before it nothing is asked of one yet.
 *
 * A task quieted for the day reads as quiet while it is still open.
 *
 * A week's amount in the streak is judged on its Sunday, so that day it is done only once the
 * week's goal is reached: minutes that leave the week short still cost a token at the close.
 */
internal fun MoMood.homeStatuses(started: Set<TrackerRef>): Map<TrackerRef, TrackerHomeStatus> {
    val statuses = trackerProgress.mapValues { (ref, progress) ->
        val status = trackerHomeStatus(progress)
        when {
            ref in weekJudgedTrackers && ref in tokenOpenTrackers && streak.standings[ref]?.openToday == true -> TrackerHomeStatus.Open(0, 1)
            status !is TrackerHomeStatus.Open || status.done > 0 || ref !in freeTrackersToday || ref in missingTrackersToday -> status
            ref in restingTrackersToday -> TrackerHomeStatus.Rest
            else -> status.copy(optional = true)
        }
    } + trackerWeeklyRemainders.filterKeys { it !in trackerProgress && it in started }.mapValues { (_, remainder) ->
        // A week's amount judges no single day, so its row stands for the week: kept once the week's
        // goal is reached, open until then.
        if (remainder == 0) TrackerHomeStatus.Kept else TrackerHomeStatus.Open(0, 1)
    } + trackerOrder.filter { it in optionalTrackersToday }.associateWith { TrackerHomeStatus.Open(0, 1, onHoliday = true) }
    val quiet = quietTrackersToday.filter { statuses[it] is TrackerHomeStatus.Open }.associateWith { TrackerHomeStatus.Quiet }
    return statuses + quiet + settledByToken.associateWith { TrackerHomeStatus.Covered }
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
