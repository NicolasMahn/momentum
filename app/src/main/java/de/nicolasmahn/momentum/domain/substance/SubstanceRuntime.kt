package de.nicolasmahn.momentum.domain.substance

import de.nicolasmahn.momentum.domain.SubstancesTrackerRef
import de.nicolasmahn.momentum.domain.TrackerEvaluationContext
import de.nicolasmahn.momentum.domain.TrackerRuntimeProvider
import de.nicolasmahn.momentum.domain.checklist.Dated
import de.nicolasmahn.momentum.domain.checklist.DaysPerWeek
import de.nicolasmahn.momentum.domain.checklist.WeekAllowance
import de.nicolasmahn.momentum.domain.checklist.WeekStanding
import de.nicolasmahn.momentum.domain.checklist.WhenAway
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.mo.MoContentKey
import de.nicolasmahn.momentum.domain.mo.MoRecordIndex
import de.nicolasmahn.momentum.domain.mo.MoViewKind
import de.nicolasmahn.momentum.domain.mo.ObservationTarget
import de.nicolasmahn.momentum.domain.mo.TrackerObservation
import de.nicolasmahn.momentum.domain.mo.TrackerProgressPolicy
import de.nicolasmahn.momentum.domain.mo.datedActions
import de.nicolasmahn.momentum.domain.mo.rulesOn
import de.nicolasmahn.momentum.domain.reward.TrackerReward
import de.nicolasmahn.momentum.domain.reward.dailyTrackerReward
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import java.time.LocalDate

/** This kind derives runtime policy from its typed configuration and factual records. */
internal object SubstanceRuntime : TrackerRuntimeProvider {
    override fun rewards(context: TrackerEvaluationContext): List<TrackerReward> = with(context) {
        listOfNotNull(state.substances.trackerReward(records, visibility.visibilityOf(DashboardFeature.Substances), daysOff, today))
    }

    override fun observations(context: TrackerEvaluationContext): List<TrackerObservation> = with(context) {
        buildList {
            // Each due day reads the record it judges, through the substances' own rule of days; an
            // action counts on the due day that judges its record.
            val substances = state.substances
            val visible = shown(SubstancesTrackerRef)
            val plan = SubstancePlan(substances, records, daysOff, visible)
            val substanceActions = (state.substanceLogs.map { it.dateKey to it.timestampMillis } + state.substanceNoneDays.map { it.dateKey to it.timestampMillis })
                .groupBy({ it.first }, { it.second }).mapValues { (_, times) -> times.max() }.datedActions(::substanceJudgmentDayFor)
            // Under "only log uses" a day is kept with or without a record, so a record there is
            // nothing Mo acts out: whether one was made must never change what he does.
            val asked = substanceActions.filterKeys { day ->
                val recorded = substanceRecordJudgedOn(day)
                plan.counts(recorded) && !(substances.goal.on(recorded) == SubstanceGoal.StayingAway && substances.exceptionsOnly.on(recorded))
            }
            add(TrackerObservation(
                SubstancesTrackerRef, substanceActions.keys.minOrNull(), asked,
                ObservationTarget.Daily(
                    { day -> plan.kept(substanceRecordJudgedOn(day)) },
                    excusedOn = { day -> substanceRecordJudgedOn(day).let { daysOff.isHoliday(it) && substances.whenAway.on(it) == WhenAway.Excused } },
                ),
                visibleOn = visible,
                countsOn = { day -> visible(day) && plan.counts(substanceRecordJudgedOn(day)) },
                participatesInMood = substances.mo.enabled,
                progressPolicy = TrackerProgressPolicy.RecordedParts,
                // Outside the streak Home can show a real check-in, but never an assumed one.
                partKeptOn = { _, day ->
                    val recorded = substanceRecordJudgedOn(day)
                    (substances.countsTowardStreakOn(day) || records.isSubstancesLogged(recorded)) && plan.kept(recorded)
                },
                assumedOn = { day ->
                    substanceRecordJudgedOn(day).let { recorded ->
                        substances.goal.on(recorded) == SubstanceGoal.StayingAway &&
                            substances.exceptionsOnly.on(recorded) && plan.kept(recorded) &&
                            !records.isSubstancesLogged(recorded)
                    }
                },
                checkpoint = de.nicolasmahn.momentum.domain.checklist.Checkpoint(
                    id = de.nicolasmahn.momentum.domain.checklist.DayCheckpointId,
                    at = substances.checkIn.at,
                    remind = substances.checkIn.remind,
                ),
                label = substances.label,
                content = MoContentKey(MoViewKind.Checklist, substances.mo.motif),
            ))
        }
    }
}

/**
 * Participation, the bank's rules and whether it is shown belong to the due day; whether the day
 * is kept, asks anything or is excused belongs to the record it judges, read by that record's own
 * goal and stance.
 */
private fun SubstanceSettings.trackerReward(
    records: MoRecordIndex,
    visibility: Dated<Boolean>,
    holidays: HolidaySchedule,
    today: LocalDate,
): TrackerReward? {
    val bank = rewards ?: return null
    val plan = SubstancePlan(this, records, holidays, visibility::on)
    return dailyTrackerReward(
        SubstancesTrackerRef, today, bank::rulesOn, bank.periods?.firstOrNull()?.from, visibility,
        openOn = { day -> if (plan.kept(substanceRecordJudgedOn(day))) 0 else 1 },
        takesPartOn = { day -> bank.takesPartOn(day) && plan.counts(substanceRecordJudgedOn(day)) },
        // A scheduled rest day keeps the bank and Mo's history visible, even with nothing due.
        bankShownOn = { day ->
            val recorded = substanceRecordJudgedOn(day)
            visibility.on(day) && bank.takesPartOn(day) && hasGoalOn(recorded)
        },
        excusedOn = { day -> substanceRecordJudgedOn(day).let { holidays.isHoliday(it) && whenAway.on(it) == WhenAway.Excused } },
    )
}

/** One day can have several targets, but at most one gap. Each weekly target spends its own free days. */
private class SubstancePlan(
    private val settings: SubstanceSettings,
    private val records: MoRecordIndex,
    private val holidays: HolidaySchedule,
    private val visible: (LocalDate) -> Boolean,
) {
    private enum class Result { Idle, Kept, Gap }

    private val results = mutableMapOf<LocalDate, Result>()

    fun counts(day: LocalDate): Boolean = result(day) != Result.Idle
    fun kept(day: LocalDate): Boolean = result(day) == Result.Kept

    private fun result(day: LocalDate): Result = results.getOrPut(day) {
        if (settings.goal.on(day) == SubstanceGoal.Logging) {
            return@getOrPut if (records.isSubstancesLogged(day)) Result.Kept else Result.Gap
        }
        var result = Result.Idle
        for (id in settings.stayingAwayOn(day)) {
            val target = settings.stayAwayTargets.on(day)[id]
            val standing = when {
                target != null && day.dayOfWeek !in target.fixed -> weeklyStanding(id, day)
                avoided(id, day) -> WeekStanding.Done
                else -> WeekStanding.Gap
            }
            when (standing) {
                WeekStanding.Gap -> return@getOrPut Result.Gap
                WeekStanding.Done -> result = Result.Kept
                WeekStanding.Free, WeekStanding.Extra -> Unit
            }
        }
        result
    }

    private fun avoided(id: String, day: LocalDate): Boolean =
        (settings.exceptionsOnly.on(day) || records.isSubstancesLogged(day)) && !records.isSubstanceUsedOn(day, setOf(id))

    /** Walk only the recorded week so far. The Sunday record is still judged in that week on Monday. */
    private fun weeklyStanding(id: String, day: LocalDate): WeekStanding {
        val allowance = WeekAllowance()
        for (offset in day.dayOfWeek.value - 1 downTo 0) {
            val date = day.minusDays(offset.toLong())
            val target = settings.stayAwayTargets.on(date)[id] ?: continue
            if (target.flexible == 0 || date.dayOfWeek in target.fixed) continue
            val due = substanceJudgmentDayFor(date)
            if (settings.goal.on(date) != SubstanceGoal.StayingAway || !settings.countsTowardStreakOn(due) || !visible(due)) continue
            if (holidays.isSick(due) || (holidays.isHoliday(date) && settings.whenAway.on(date) == WhenAway.Excused)) continue
            val standing = allowance.take(avoided(id, date), target.flexible, size = DaysPerWeek - target.fixed.size)
            if (date == day) return standing
        }
        return WeekStanding.Free
    }
}
