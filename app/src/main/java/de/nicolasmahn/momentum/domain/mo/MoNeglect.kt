package de.nicolasmahn.momentum.domain.mo

import de.nicolasmahn.momentum.domain.TrackerRef

/** Misses describe factual neglect; protection cannot erase them. */
enum class MoNeglect(internal val minimumMisses: Int) {
    Mild(2), Severe(4), Dire(6);

    internal companion object {
        fun of(misses: Int): MoNeglect? = entries.lastOrNull { misses >= it.minimumMisses }
    }
}

internal fun MoLedger.trackerNeglect(): Map<TrackerRef, MoNeglect> = buildMap {
    trackers.forEach { ref ->
        val misses = lastWeek(ref).count { it == MoStatus.Missed }
        val madeUpToday = if (history(ref)[today] == MoStatus.Kept || finishedAPartToday(ref)) 1 else 0
        MoNeglect.of(misses - madeUpToday)?.let { put(ref, it) }
    }
}

/**
 * A later checkpoint cannot be done yet, so waiting for the whole day would leave someone who has
 * done all they can with no way to bring relief until the evening.
 */
private fun MoLedger.finishedAPartToday(ref: TrackerRef): Boolean = observations.getValue(ref).let { observation ->
    observation.partialActionRelief && today in observation.recordedAt &&
        observation.partsOn(today).any { observation.partKeptOn(it, today) }
}

internal fun MoLedger.thrivingTrackers(): Set<TrackerRef> = trackers.filterTo(LinkedHashSet()) { ref ->
    val week = lastWeek(ref)
    MoStatus.Missed !in week && week.count { it == MoStatus.Kept } >= 3
}

private fun MoLedger.lastWeek(ref: TrackerRef): List<MoStatus> {
    val history = history(ref)
    return finishedDays(today.minusDays(7)).mapNotNull { history[it] }.toList()
}
