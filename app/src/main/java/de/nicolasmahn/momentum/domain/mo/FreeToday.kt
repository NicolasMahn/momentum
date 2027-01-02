package de.nicolasmahn.momentum.domain.mo

import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.checklist.Checkpoint
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule

/** Why leaving a task open today costs nothing. */
enum class FreeReason {
    /** Its plan leaves the day out: a view not due on holiday, or a checklist due on other days or done for the week. */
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
 * A task that can stay open today at no cost: neither a token nor the streak. Mo's "Zz" stands for
 * it. [asked] says whether he asks for it all the same. He does unless the plan itself leaves the
 * day out, and a person can switch either for the day ([canSwitch]) while there is something to ask
 * for: not once it was recorded anyway, or where nothing could be recorded.
 */
data class FreeToday(val reason: FreeReason, val asked: Boolean, val canSwitch: Boolean)

/**
 * The one rule for what need not be done today: null for a task that is done, set aside with a
 * token, or would cost something if left open. Home, the view's header, the due times and the
 * reminders read it here, so they cannot disagree.
 *
 * A day without a judgment that is still asked for stays out on purpose: a sick day, whose
 * reminders come all the same, and a question about a sick yesterday.
 */
fun MoMood.freeToday(ref: TrackerRef): FreeToday? {
    if (ref in missingTrackersToday || ref in chosenTrackersToday) return null
    val reason = if (ref in freeTrackersToday) FreeReason.RestDay else freeReasons[ref] ?: return null
    val canSwitch = reason != FreeReason.NothingDue || ref in freeCheckpoints
    val asked = when (reason) {
        FreeReason.NothingDue -> canSwitch && ref in askedTrackersToday
        FreeReason.SpareDay, FreeReason.OptionalDay, FreeReason.WeekOpen -> ref !in quietedTrackersToday
        // A rest day the plan names owes nothing until it is asked for; [MoEvaluation.moodWith] applies either choice to what is owed.
        FreeReason.RestDay -> trackerStillOwed(ref).isNotEmpty()
    }
    return FreeToday(reason, asked, canSwitch)
}

/** Whether a person decides if Mo asks for [ref] today, at no cost either way. */
fun MoMood.canQuiet(ref: TrackerRef): Boolean = freeToday(ref)?.canSwitch == true

/**
 * The reasons [freeToday] reads beside the rest days. [weekGaps] are the gaps each bank judged by
 * its week's amount still has; those in [judgedToday] would cost tokens, so they have no reason. A
 * week spent wholly on holiday asks for no amount, which is nothing due and not a goal reached. Only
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
            target?.excusedOn(today) == true -> if (gaps > 0 || target.amountIn(today.monday()) == 0) put(it.key, FreeReason.NothingDue)
            gaps > 0 -> put(it.key, FreeReason.WeekOpen)
        }
    }
    if (holidays.isSick(today)) return@buildMap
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
