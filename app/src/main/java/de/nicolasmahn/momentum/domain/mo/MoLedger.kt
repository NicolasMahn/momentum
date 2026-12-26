package de.nicolasmahn.momentum.domain.mo

import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.reward.TrackerReward
import de.nicolasmahn.momentum.domain.reward.TrackerRewardCatalogue
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import java.time.LocalDate

/** How a day went for one task that was due on it. */
internal enum class MoStatus { Kept, Free, Missed }

/** All enrolled tracker kinds contribute through the same factual statuses. */
internal class MoDay(private val statuses: Map<TrackerRef, MoStatus>) {
    val keptTrackers: List<TrackerRef> get() = trackers(MoStatus.Kept)
    val freeTrackers: List<TrackerRef> get() = trackers(MoStatus.Free)
    val missedTrackers: List<TrackerRef> get() = trackers(MoStatus.Missed)
    val dueCount: Int get() = statuses.size
    val keptShare: Double? get() = shareOf(keptTrackers.size)
    val heldShare: Double? get() = shareOf(dueCount - missedTrackers.size)
    val isPerfect: Boolean get() = dueCount > 0 && missedTrackers.isEmpty()
    val isComplete: Boolean get() = dueCount > 0 && keptTrackers.size == dueCount

    /** Today's check-ins leave recorded history and heat alone. */
    fun withCheckIns(checkIns: Map<TrackerRef, MoStatus>): MoDay =
        if (checkIns.isEmpty()) this else MoDay(statuses + checkIns)

    private fun trackers(status: MoStatus): List<TrackerRef> = statuses.filterValues { it == status }.keys.toList()
    private fun shareOf(count: Int): Double? = if (dueCount == 0) null else count.toDouble() / dueCount
}

/**
 * One evaluation's observed history, shared by heat, neglect, calendars and rewards. The
 * observation supplies its facts and policy; this ledger never knows a preset or record shape.
 */
internal class MoLedger private constructor(
    val catalogue: TrackerRewardCatalogue,
    private val tasks: Map<TrackerRef, Map<LocalDate, MoStatus>>,
    /** The day Mo began to watch each view: the day it joined the streak, or its first record. */
    val watchedFrom: Map<TrackerRef, LocalDate?>,
    val today: LocalDate,
    val rewardStart: LocalDate,
    val featureVisibility: FeatureVisibilitySettings,
) {
    val observations: Map<TrackerRef, TrackerObservation> = catalogue.observations.associateBy { it.ref }
    val trackers: Set<TrackerRef> = tasks.keys.filterTo(LinkedHashSet()) { observations.getValue(it).visibleOn(today) }
    val firstDay: LocalDate? = tasks.values.mapNotNull { it.keys.firstOrNull() }.minOrNull()

    fun on(day: LocalDate): MoDay = MoDay(buildMap {
        tasks.forEach { (ref, history) -> history[day]?.let { put(ref, it) } }
    })

    fun history(ref: TrackerRef): Map<LocalDate, MoStatus> = tasks[ref].orEmpty()

    fun latestTrackerOn(day: LocalDate): TrackerRef? = tasks.keys.mapNotNull { ref ->
        val observation = observations.getValue(ref)
        if (!observation.visibleOn(day)) return@mapNotNull null
        val time = if (day == today) observation.latestActionToday(today) else observation.recordedAt[day]
        time?.let { ref to it }
    }.maxByOrNull { it.second }?.first

    fun hasPartialActionOn(day: LocalDate): Boolean = trackers.any { ref ->
        observations.getValue(ref).let { it.partialActionRelief && day in it.recordedAt }
    }

    fun finishedDays(start: LocalDate): Sequence<LocalDate> =
        generateSequence(start) { it.plusDays(1) }.takeWhile { it < today }

    companion object {
        fun of(state: AppState, featureVisibility: FeatureVisibilitySettings, today: LocalDate, holidays: HolidaySchedule = HolidaySchedule(), rewardStart: LocalDate = DefaultRewardStart): MoLedger =
            of(MoRecordIndex(state, holidays), featureVisibility, today, holidays, rewardStart)

        fun of(records: MoRecordIndex, featureVisibility: FeatureVisibilitySettings, today: LocalDate, holidays: HolidaySchedule, rewardStart: LocalDate): MoLedger =
            fromCatalogue(trackerRewards(records, featureVisibility, holidays, today, rewardStart), featureVisibility, today, holidays, rewardStart)

        /** The history of every view Mo watches ([watchedBy]), whichever kind it is. */
        fun fromCatalogue(catalogue: TrackerRewardCatalogue, featureVisibility: FeatureVisibilitySettings, today: LocalDate, holidays: HolidaySchedule, rewardStart: LocalDate): MoLedger {
            // Before the reward rules began, the older walk reads this ledger for the streak itself,
            // and it knew only the views the stored flag enrolled.
            val banks = if (today < rewardStart) emptyMap() else catalogue.entries.associateBy { it.ref }
            val watched = catalogue.observations.mapNotNull { it.watchedBy(banks[it.ref], today) }
            return MoLedger(
                catalogue,
                tasks = watched.associate { it.ref to it.statuses(today, holidays) },
                watchedFrom = watched.associate { it.ref to it.firstDay },
                today, rewardStart, featureVisibility,
            )
        }
    }
}

/**
 * The observation as Mo watches it, or null for a view he does not watch. The one rule: Mo watches
 * every view that counts toward the streak, on the days the reward walk judges it, so he asks for,
 * grows cross about and warms by exactly what the streak depends on. A view counts while its
 * [bank] is on show today; its first day is the bank's, which may come before its first record.
 *
 * The stored flag ([TrackerObservation.participatesInMood]) stays readable: a view with it on is
 * watched as it always was, from its first record and also outside the streak. Nothing sets it
 * any more, and no screen needs to, since the streak's switch says what Mo watches.
 *
 * Only Mo's ledger reads this. Statistics judges every view by its own rule, in or out of the
 * streak, and the reward walk never reads an observation at all. A bank that comes without an
 * observation, as an extension module's may, gives Mo nothing to watch it by.
 */
internal fun TrackerObservation.watchedBy(bank: TrackerReward?, today: LocalDate): TrackerObservation? = when {
    participatesInMood -> this
    bank == null || !bank.bankShownOn(today) -> null
    else -> bank.participant.let { participant ->
        copy(
            firstDay = participant.began,
            countsOn = { day -> countsOn(day) && participant.began != null && participant.began <= day && participant.takesPartOn(day) },
        )
    }
}
