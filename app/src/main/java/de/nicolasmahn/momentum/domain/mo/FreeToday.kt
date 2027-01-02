package de.nicolasmahn.momentum.domain.mo

import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.checklist.Checkpoint
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule

/** Why leaving a task open today costs nothing. */
enum class FreeReason {
    /** Its plan leaves the day out: a view not due on holiday, a checklist due on other days, or a week already done. */
    NothingDue,

    /** A checklist due some times a week still lacks one, and its week has days to spare. */
    SpareDay,

    /** It is optional on a holiday. */
    OptionalDay,

    /** Its week's amount is still short, and the streak does not judge the week today. */
    WeekOpen,

    /** One of its rest days covers today. */
    RestDay,
}

/**
 * A task that can stay open today at no cost: neither a token nor the streak. Mo's "Zz" is its
 * switch, and only a person turns it on: he asks ([asked]) until they do.
 */
data class FreeToday(val reason: FreeReason, val asked: Boolean)

/**
 * The one rule for what need not be done today: null for a task that is done, set aside with a
 * token, or would cost something if left open, and for one with nothing to ask for. Home, the
 * view's header, the due times and the reminders read it here, so they cannot disagree.
 *
 * A day without a judgment that is still asked for stays out on purpose: a sick day, whose
 * reminders come all the same, and a question about a sick yesterday.
 */
fun MoMood.freeToday(ref: TrackerRef): FreeToday? {
    if (ref in missingTrackersToday || ref in chosenTrackersToday) return null
    val reason = if (ref in freeTrackersToday) FreeReason.RestDay else freeReasons[ref] ?: return null
    if (reason != FreeReason.RestDay && ref !in freeCheckpoints) return null
    return FreeToday(reason, asked = ref !in quietedTrackersToday)
}

/** Whether a person decides if Mo asks for [ref] today, at no cost either way. */
fun MoMood.canQuiet(ref: TrackerRef): Boolean = freeToday(ref) != null

/**
 * The reasons [freeToday] reads beside the rest days. [weekGaps] are the gaps each bank judged by
 * its week's amount still has; those in [judgedToday] would cost tokens, so they have no reason. A
 * week already done has nothing due, and neither has one that asks for no amount. Only
 * a view in the streak can have nothing due; outside it there is no streak to leave alone.
 */
internal fun MoLedger.freeReasons(
    watched: Set<TrackerRef>,
    inStreak: Set<TrackerRef>,
    weekGaps: Map<TrackerRef, Int>,
    judgedToday: Set<TrackerRef>,
    holidays: HolidaySchedule,
): Map<TrackerRef, FreeReason> = buildMap {
    catalogue.participants.filter { it.key in inStreak && it.key !in judgedToday && it.began?.let { began -> began <= today } == true }.forEach {
        val gaps = weekGaps[it.key] ?: return@forEach
        val target = observations[it.key]?.target as? ObservationTarget.WeeklyAmount
        when {
            gaps == 0 || target?.excusedOn(today) == true -> put(it.key, FreeReason.NothingDue)
            else -> put(it.key, FreeReason.WeekOpen)
        }
    }
    if (holidays.isSick(today)) return@buildMap
    // Judged only from its first record, it costs nothing before it, and its reminder asks already.
    inStreak.filter { it in observations && watchedFrom[it] == null && it !in this }.forEach { put(it, FreeReason.NothingDue) }
    watched.forEach { ref ->
        val observation = observations.getValue(ref)
        val target = observation.target as? ObservationTarget.Daily ?: return@forEach
        when {
            today in observation.recordedAt -> Unit
            observation.optionalOn(today) -> put(ref, FreeReason.OptionalDay)
            ref !in inStreak || observation.asksWhileExcused(today) -> Unit
            target.excusedOn(today) -> put(ref, FreeReason.NothingDue)
            target.asksNothingOn(today) -> put(ref, if (observation.sparesOn(today)) FreeReason.SpareDay else FreeReason.NothingDue)
        }
    }
}

/**
 * The checkpoints each task in [reasons] can be asked for at today though it is free. One that was
 * recorded anyway, or has nothing to record, is left out: there is nothing to ask.
 */
internal fun MoLedger.freeCheckpoints(reasons: Set<TrackerRef>): Map<TrackerRef, List<Checkpoint>> = buildMap {
    reasons.forEach { ref ->
        val observation = observations[ref]?.takeIf { today !in it.recordedAt } ?: return@forEach
        val offered = observation.offeredCheckpointsOn
        if (offered == null) put(ref, listOfNotNull(observation.checkpoint)) else offered(today).takeIf { it.isNotEmpty() }?.let { put(ref, it) }
    }
}
