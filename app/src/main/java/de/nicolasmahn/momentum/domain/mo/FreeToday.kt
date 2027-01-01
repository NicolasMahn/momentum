package de.nicolasmahn.momentum.domain.mo

import de.nicolasmahn.momentum.domain.TrackerRef
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule

/** Why leaving a task open today costs nothing. */
enum class FreeReason {
    /** Nothing of it is due: a checklist whose week has free days left, or a view not due on holiday. */
    NothingDue,

    /** It is optional on a holiday. */
    OptionalDay,

    /** Its week's amount is still short, and the streak does not judge the week today. */
    WeekOpen,

    /** One of its rest days covers today. */
    RestDay,
}

/**
 * A task that can stay open today at no cost: neither a token nor the streak. Mo's "Zz" stands for
 * it. [asked] says whether he asks for it all the same, and [canSwitch] whether a person decides
 * that for the day; where nothing is due there is nothing to ask for, unless the view's own rule
 * for holidays is changed first.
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
    val quieted = ref in quietedTrackersToday
    val canSwitch = when (reason) {
        FreeReason.NothingDue -> false
        FreeReason.OptionalDay, FreeReason.WeekOpen -> true
        // A rest day the plan names is not asked for. Choosing one takes back what was still owed.
        FreeReason.RestDay -> quieted || trackerStillOwed(ref).isNotEmpty()
    }
    return FreeToday(reason, asked = canSwitch && !quieted, canSwitch = canSwitch)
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
            target.excusedOn(today) || target.asksNothingOn(today) -> put(ref, FreeReason.NothingDue)
        }
    }
}
