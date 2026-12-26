package de.nicolasmahn.momentum.domain.substance

import de.nicolasmahn.momentum.domain.checklist.ChecklistRewards
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.Dated
import de.nicolasmahn.momentum.domain.checklist.DaysPerWeek
import de.nicolasmahn.momentum.domain.checklist.MoMotif
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.checklist.WhenAway
import de.nicolasmahn.momentum.domain.checklist.requireLabel
import de.nicolasmahn.momentum.domain.mo.TrackerMoPolicy
import java.time.DayOfWeek
import java.time.LocalDate

/** Fixed days are part of the total. The remaining days can fall anywhere else in the week. */
data class StayAwayPlan(val daysPerWeek: Int, val fixed: Set<DayOfWeek> = emptySet()) {
    init {
        require(daysPerWeek in 1..DaysPerWeek && fixed.size <= daysPerWeek)
    }

    val isDaily: Boolean get() = daysPerWeek == DaysPerWeek
    val flexible: Int get() = daysPerWeek - fixed.size

    companion object {
        val Daily = StayAwayPlan(DaysPerWeek)
    }
}

/**
 * Which substances a person tracks, the ones they named themselves, and what Substances asks of
 * the day. Only a tracked substance is offered when logging and gets a stat; a record of any other
 * stays a fact and is never hidden. Nothing is tracked until the person chooses.
 *
 * Each tracked substance is one the person is staying away from, whose stat counts days without,
 * or one they are just tracking, whose stat only says when it was last logged. The [checkIn] asks
 * once a day whether there is anything to log, and [rewards] lets Substances count toward the
 * streak with the [goal] of the day: logging, where any record keeps the day, or staying away,
 * where each substance follows its own schedule. All of it is off until switched on.
 *
 * These settings judge days once Substances takes part, so each is dated and every earlier day keeps
 * the rule it had: the goal, [exceptionsOnly] and the [stayingAway] stance with its targets. Only today's stance
 * must be a subset of what is tracked today; an earlier revision may name a substance since
 * untracked, which is why one it names cannot be removed.
 *
 * The look judges no day, so it is not dated: the [label] a person gave the view, its [icon], its
 * [hue] and Mo's flavor ([mo]). Someone who tracks one thing calls the view by it.
 */
data class SubstanceSettings(
    val tracked: Set<String> = emptySet(),
    val own: List<OwnSubstance> = emptyList(),
    val stayingAway: Dated<Set<String>> = Dated.always(emptySet()),
    val checkIn: SubstanceCheckIn = SubstanceCheckIn(),
    /** Null while Substances never counted toward the streak; with dated periods once it did, as a checklist's that joined. */
    val rewards: ChecklistRewards? = null,
    /** What an away day asks: logging needs nothing but the phone, so it stays due unless the person says otherwise. */
    val whenAway: Dated<WhenAway> = Dated.always(WhenAway.Due),
    /** Stored choice. Read [ruleOn] so a saved weekly schedule always takes precedence. */
    val goal: Dated<SubstanceGoal> = Dated.always(SubstanceGoal.Logging),
    /** Under staying away, whether a day with nothing logged is kept; a logging goal never reads it. */
    val exceptionsOnly: Dated<Boolean> = Dated.always(true),
    val mo: TrackerMoPolicy = TrackerMoPolicy(),
    /**
     * The name a person gave the view, shown as typed. Null until they do: the view is then called
     * by the app's own word, which follows the app's language as no stored text could.
     */
    val label: String? = null,
    val icon: ViewIcon = DefaultSubstancesIcon,
    val hue: ViewHue = DefaultSubstancesHue,
    /** A seven-day goal only needs an explicit count alongside older statistics-only counters. */
    val stayAwayTargets: Dated<Map<String, StayAwayPlan>> = Dated.always(emptyMap()),
) {
    init {
        label?.let(::requireLabel)
        val ownIds = own.map { it.id }
        require(ownIds.toSet().size == ownIds.size) { "Two own substances share an ID." }
        require(ownIds.none { SubstanceKind.fromId(it) != null }) { "An own substance cannot take a catalogue ID." }
        require(tracked.all { substance(it) != null }) { "Only a known substance can be tracked." }
        require(stayingAway.current.all { it in tracked }) { "Only a tracked substance can be one to stay away from." }
        require(stayingAway.revisions.all { revision -> revision.value.all { substance(it) != null } }) { "A stance names known substances." }
        require(!stayAwayTargets.everWith(stayingAway) { schedules, ids ->
            schedules.any { (id, plan) -> id !in ids || (plan.isDaily && plan.fixed.isNotEmpty()) }
        }) { "A schedule must name a substance stayed away from and specify weekdays or a weekly count." }
        // Logging joined the streak after periods existed, so it is never in without a dated start.
        require(rewards?.periods != null || rewards == null) { "Substances' streak has dated periods." }
        // The goal and its rule exist only beside a bank; without one no day was ever judged by them.
        require(rewards != null || (goal == Dated.always(SubstanceGoal.Logging) && exceptionsOnly == Dated.always(true))) { "Without a bank there is no goal." }
        require(whenAway.revisions.all { it.value == WhenAway.Due || it.value == WhenAway.Excused }) { "Substances supports only due or excused holidays." }
    }

    /** Every substance that can be named, the catalogue in its order and the person's own after it. */
    val all: List<Substance>
        get() = SubstanceKind.entries + own

    val trackedSubstances: List<Substance>
        get() = all.filter { it.id in tracked }

    fun substance(id: String): Substance? = SubstanceKind.fromId(id) ?: own.firstOrNull { it.id == id }

    fun isTracked(id: String): Boolean = id in tracked

    /** Older logging-only setups also kept days-without statistics. Those counters are not daily goals. */
    fun isStayingAway(id: String): Boolean = id in stayingAway.current

    private fun weeklyIds(
        stored: SubstanceGoal,
        counters: Set<String>,
        schedules: Map<String, StayAwayPlan>,
    ): Set<String> = if (rewards != null && stored == SubstanceGoal.Logging) schedules.keys else counters

    val weeklyGoalIds: Set<String>
        get() = weeklyIds(goal.current, stayingAway.current, stayAwayTargets.current)

    val goalWhenEnabled: SubstanceGoal
        get() = if (weeklyGoalIds.isEmpty()) SubstanceGoal.Logging else SubstanceGoal.StayingAway

    fun stayAwayTarget(id: String): StayAwayPlan? =
        if (id in weeklyGoalIds) stayAwayTargets.current[id] ?: StayAwayPlan.Daily else null

    /** Candidates on the recorded day. A flexible target also depends on earlier records this week. */
    fun stayingAwayOn(date: LocalDate): Set<String> {
        val schedules = stayAwayTargets.on(date)
        val ids = weeklyIds(goal.on(date), stayingAway.on(date), schedules)
        if (schedules.isEmpty()) return ids
        return ids.filterTo(mutableSetOf()) { id ->
            val target = schedules[id]
            target == null || target.flexible > 0 || date.dayOfWeek in target.fixed
        }
    }

    /** Early versions saved weekday schedules independently of the logging choice. */
    internal fun ruleOn(date: LocalDate): SubstanceGoal =
        if (stayAwayTargets.on(date).isNotEmpty()) SubstanceGoal.StayingAway else goal.on(date)

    fun countsTowardStreakOn(date: LocalDate): Boolean = rewards?.takesPartOn(date) == true

    /** A weekly goal stays active on rest days so the bank is visible even when nothing is due. */
    fun goalOn(date: LocalDate): SubstanceGoal? {
        if (!countsTowardStreakOn(date)) return null
        return ruleOn(date).takeIf { it == SubstanceGoal.Logging || stayingAway.on(date).isNotEmpty() }
    }

    companion object {
        /**
         * What tracker state 18 and older meant without saying so: the three everyone had, and none
         * of their own. Every substance tracked before a person could choose otherwise is one they
         * stay away from, so its days without stay.
         */
        val Legacy = SubstanceKind.Legacy.mapTo(LinkedHashSet()) { it.id }.let { three -> SubstanceSettings(tracked = three, stayingAway = Dated.always(three)) }
    }
}

/** With no weekly goals, daily logging is an explicit opt-in. */
enum class SubstanceGoal(val storageId: String) {
    /** Any record keeps the day, a use or "none"; what was logged is never read. */
    Logging("logging"),

    /** Each weekly goal judges days without use. A use only costs a day when it conflicts with the goal. */
    StayingAway("stayingAway"),
    ;

    companion object {
        fun fromStorageId(storageId: String): SubstanceGoal? = entries.firstOrNull { it.storageId == storageId }
    }
}

/**
 * The check-in reminder: once a day at [at], in the three forms a checkpoint's time has, asking
 * whether there is anything to log for yesterday ([substanceAskedDay]). It stays quiet once that
 * day is logged.
 */
data class SubstanceCheckIn(
    val remind: Boolean = false,
    val at: CheckpointTime = DefaultCheckInTime,
)

/** The look Substances wore while it was fixed, which a stored choice without one still wears. */
val DefaultSubstancesIcon: ViewIcon = ViewIcon.Science
val DefaultSubstancesHue: ViewHue = ViewHue.Pink

/**
 * The flavors offered for Substances: every motif but the pills. He holds them up, pleased, once
 * a day is logged, and pills are among what a person may be staying away from here. Stored
 * settings may still hold any motif, as they always could, so this limits the choice and refuses
 * nothing.
 */
val SubstanceMotifs: List<MoMotif> = MoMotif.entries - MoMotif.Pills

/** After waking, as the check-in asks about yesterday, which is over by then. */
val DefaultCheckInTime: CheckpointTime = CheckpointTime.AfterWake(30)
