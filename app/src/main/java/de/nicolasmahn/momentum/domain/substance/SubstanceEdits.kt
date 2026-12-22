package de.nicolasmahn.momentum.domain.substance

import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.Dated
import de.nicolasmahn.momentum.domain.checklist.MoMotif
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.checklist.WhenAway
import de.nicolasmahn.momentum.domain.checklist.withRules
import java.time.LocalDate

/**
 * Every change the Substances page can make, as typed operations applied on the habit day they are
 * saved, as a checklist's [de.nicolasmahn.momentum.domain.checklist.ChecklistEdit]s are. Each is
 * checked against the settings it changes, and none reaches a day before [applyEdit]'s `today`:
 *
 * - The view's look, which substances are tracked, the person's own, their names and the check-in
 *   judge no day, so they apply at once.
 * - The goal, the stance, exceptions only, the bank's rules and what an away day means judge days,
 *   so each changes from today on and keeps its earlier value for earlier days ([Dated]), once any
 *   earlier day was judged by Substances' settings; before that they change plainly.
 * - Untracking a substance takes it out of the stance from today on; earlier days keep it.
 *
 * A revision that starts today was never used to judge a day, so a second change on the same day
 * replaces it, and a change taken back leaves no revision.
 */
sealed interface SubstanceEdit {
    /** What the view is called from now on, as typed; null goes back to the app's own word. */
    data class Rename(val label: String?) : SubstanceEdit

    data class SetIcon(val icon: ViewIcon) : SubstanceEdit

    data class SetHue(val hue: ViewHue) : SubstanceEdit

    /** Mo's flavor; null is Plain. */
    data class SetMotif(val motif: MoMotif?) : SubstanceEdit

    /** Tracks or untracks [id]; a newly tracked substance is just tracked, and an untracked one leaves the stance. */
    data class Track(val id: String, val tracked: Boolean) : SubstanceEdit

    /** A single edit so a dropped setup row cannot leave a streak behind. Null returns to tracking. */
    data class SetWeeklyGoal(val id: String, val plan: StayAwayPlan?) : SubstanceEdit

    /** A substance of the person's own, tracked from the start: that is why it was named. */
    data class AddOwn(val id: String, val label: String, val unit: SubstanceAmountUnit) : SubstanceEdit

    data class RenameOwn(val id: String, val label: String) : SubstanceEdit

    /** Refused while any stance before today names it, as the store refuses one with records. */
    data class RemoveOwn(val id: String) : SubstanceEdit

    data class Remind(val remind: Boolean) : SubstanceEdit

    data class CheckInAt(val at: CheckpointTime) : SubstanceEdit

    /** The weekly rows determine the rule. The switch can only enable or pause it. */
    data class SetStreak(val enabled: Boolean) : SubstanceEdit

    /** Under staying away, whether a day with nothing logged is kept, from today on. */
    data class SetExceptionsOnly(val exceptionsOnly: Boolean) : SubstanceEdit

    /** The bank's size and the kept days a token takes, from today on. */
    data class SetRewardRules(val maxPasses: Int, val everyKeptDays: Int) : SubstanceEdit

    data class SetWhenAway(val whenAway: WhenAway) : SubstanceEdit
}

/** [edit] applied to these settings from the habit day [today]. Throws for an edit the settings cannot take. */
fun SubstanceSettings.applyEdit(edit: SubstanceEdit, today: LocalDate): SubstanceSettings = when (edit) {
    is SubstanceEdit.Rename -> copy(label = edit.label)
    is SubstanceEdit.SetIcon -> copy(icon = edit.icon)
    is SubstanceEdit.SetHue -> copy(hue = edit.hue)
    is SubstanceEdit.SetMotif -> copy(mo = mo.copy(motif = edit.motif))
    is SubstanceEdit.Track -> if (edit.tracked) {
        require(substance(edit.id) != null) { "Only a known substance can be tracked." }
        copy(tracked = tracked + edit.id)
    } else {
        untracking(edit.id, today)
    }
    is SubstanceEdit.SetWeeklyGoal -> {
        require(isTracked(edit.id))
        if (edit.plan == null) {
            withoutStance(edit.id, today)
        } else {
            val dated = judgedBefore(today)
            // Older logging setups have days-without counters separate from their goals. Spell
            // out even seven days there so the other counters never become daily goals.
            val explicit = rewards != null && goal.current == SubstanceGoal.Logging && stayingAway.current.isNotEmpty()
            val targets = when {
                !edit.plan.isDaily -> stayAwayTargets.current + (edit.id to edit.plan)
                explicit -> stayAwayTargets.current + (edit.id to StayAwayPlan.Daily)
                else -> stayAwayTargets.current - edit.id
            }
            val planned = if (weeklyGoalIds.isEmpty()) joiningStreak(today) else this
            planned.copy(
                stayingAway = stayingAway.changedFrom(today, stayingAway.current + edit.id, dated),
                stayAwayTargets = stayAwayTargets.changedFrom(today, targets, dated),
                goal = if (planned.rewards == null || explicit) goal else goal.changedFrom(today, SubstanceGoal.StayingAway, dated),
            )
        }
    }
    is SubstanceEdit.AddOwn -> {
        require(substance(edit.id) == null) { "Substance ${edit.id} exists." }
        copy(own = own + OwnSubstance(edit.id, edit.label, edit.unit), tracked = tracked + edit.id)
    }
    is SubstanceEdit.RenameOwn -> {
        require(own.any { it.id == edit.id }) { "No own substance ${edit.id}." }
        copy(own = own.map { if (it.id == edit.id) it.copy(label = edit.label) else it })
    }
    // The settings refuse a stance naming a substance that is gone, so one an earlier revision
    // names cannot be removed; one stayed away from only since today leaves no revision behind.
    is SubstanceEdit.RemoveOwn -> {
        require(own.any { it.id == edit.id }) { "No own substance ${edit.id}." }
        untracking(edit.id, today).copy(own = own.filterNot { it.id == edit.id })
    }
    is SubstanceEdit.Remind -> copy(checkIn = checkIn.copy(remind = edit.remind))
    is SubstanceEdit.CheckInAt -> copy(checkIn = checkIn.copy(at = edit.at))
    is SubstanceEdit.SetStreak -> if (edit.enabled) enableStreak(today) else pauseStreak(today)
    is SubstanceEdit.SetExceptionsOnly -> copy(exceptionsOnly = exceptionsOnly.changedFrom(today, edit.exceptionsOnly, judgedBefore(today)))
    is SubstanceEdit.SetRewardRules -> {
        val rewards = requireNotNull(rewards) { "Substances takes no part in the streak." }
        copy(rewards = rewards.withRules(today, edit.maxPasses, edit.everyKeptDays, dated = judgedBefore(today)))
    }
    is SubstanceEdit.SetWhenAway -> awayRuleFrom(today, edit.whenAway)
}

/**
 * [edits] applied one after another from [today]: what the page shows over the latest stored
 * settings, and what Save stores on the day it is pressed. An edit the settings no longer take,
 * such as a rename of a substance removed meanwhile, is left out, so what is shown is what is saved.
 */
fun SubstanceSettings.applyingEdits(edits: List<SubstanceEdit>, today: LocalDate): SubstanceSettings =
    edits.fold(this) { draft, edit -> runCatching { draft.applyEdit(edit, today) }.getOrDefault(draft) }

/**
 * The stored settings with [edits] applied from [today], each checked against the records too: an
 * edit the records refuse by then, such as removing an own substance logged meanwhile, is left out
 * like one the settings refuse.
 */
fun AppState.applyingSubstanceEdits(edits: List<SubstanceEdit>, today: LocalDate): AppState =
    edits.fold(this) { state, edit -> runCatching { saveSubstanceSettings(state, state.substances.applyEdit(edit, today)) }.getOrDefault(state) }

private fun SubstanceSettings.untracking(id: String, today: LocalDate): SubstanceSettings =
    withoutStance(id, today).copy(tracked = tracked - id)

private fun SubstanceSettings.withoutStance(id: String, today: LocalDate): SubstanceSettings {
    val remaining = copy(
        stayingAway = stayingAway.changedFrom(today, stayingAway.current - id, judgedBefore(today)),
        stayAwayTargets = stayAwayTargets.changedFrom(today, stayAwayTargets.current - id, judgedBefore(today)),
    )
    // Removing the last goal also discards its same-day edits if the bank was already paused.
    return if (weeklyGoalIds.isNotEmpty() && remaining.weeklyGoalIds.isEmpty()) {
        remaining.pauseStreak(today)
    } else remaining
}

private fun SubstanceSettings.enableStreak(today: LocalDate): SubstanceSettings {
    val joined = joiningStreak(today)
    // Resuming an unchanged plan must also preserve any older statistics-only counters.
    if (rewards != null && ruleOn(today) == goalWhenEnabled) return joined
    return joined.copy(goal = goal.changedFrom(today, goalWhenEnabled, judgedBefore(today)))
}

private fun SubstanceSettings.pauseStreak(today: LocalDate): SubstanceSettings {
    val left = leavingStreak(today)
    // An on/off round trip before the first close leaves no bank or dated settings behind.
    if (left.rewards?.periods.isNullOrEmpty()) {
        return left.copy(rewards = null, goal = Dated.always(SubstanceGoal.Logging), exceptionsOnly = Dated.always(true))
    }
    val yesterday = today.minusDays(1)
    return left.copy(
        // A paused seven-day goal has no weekday entry of its own.
        goal = if (left.weeklyGoalIds.isNotEmpty()) left.goal else left.goal.changedFrom(today, left.goal.on(yesterday)),
        exceptionsOnly = left.exceptionsOnly.changedFrom(today, left.exceptionsOnly.on(yesterday)),
    )
}
