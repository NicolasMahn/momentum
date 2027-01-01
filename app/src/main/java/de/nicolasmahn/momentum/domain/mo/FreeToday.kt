package de.nicolasmahn.momentum.domain.mo

import de.nicolasmahn.momentum.domain.TrackerRef

/** Why leaving a task open today costs nothing. */
enum class FreeReason {
    /** Nothing of it is due: a checklist whose week has free days left, or a view not due on holiday. */
    NothingDue,

    /** It is optional on a holiday. */
    OptionalDay,

    /** Its week's amount can still be reached after today. */
    WeekOpen,

    /** One of its rest days covers today. */
    RestDay,
}

/**
 * A task that can stay open today at no cost: neither a token nor the streak. Mo's "Zz" stands for
 * it. [asked] says whether he asks for it all the same, and [canSwitch] whether a person decides
 * that; where nothing is due there is nothing to ask for.
 */
data class FreeToday(val reason: FreeReason, val asked: Boolean, val canSwitch: Boolean)

/**
 * The one rule for what need not be done today: null for a task that is done, set aside with a
 * token, or would cost something if left open. Home, the view's header, the due times and the
 * reminders read it here, so they cannot disagree.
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
