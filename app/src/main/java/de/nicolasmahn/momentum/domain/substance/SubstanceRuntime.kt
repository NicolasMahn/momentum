package de.nicolasmahn.momentum.domain.substance

import de.nicolasmahn.momentum.domain.SubstancesTrackerRef
import de.nicolasmahn.momentum.domain.TrackerEvaluationContext
import de.nicolasmahn.momentum.domain.TrackerRuntimeProvider
import de.nicolasmahn.momentum.domain.WholeDay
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
            val substances = state.substances
            val visible = shown(SubstancesTrackerRef)
            val plan = SubstancePlan(substances, records, daysOff, visible, today)
            val actions = (state.substanceLogs.map { it.dateKey to it.timestampMillis } + state.substanceNoneDays.map { it.dateKey to it.timestampMillis })
                .groupBy({ it.first }, { it.second }).mapValues { (_, times) -> times.max() }.datedActions(substances::streakDayForRecord)
            // Recording an exception is never a completion to celebrate.
            val asked = actions.filterKeys { day -> !plan.assumesWithoutEntry(day) && plan.kept(day) }
            // A required answer can finish today's task without giving today a second result.
            val answered = substanceAskedDay(today).takeIf { day ->
                day in asked && substances.goalOn(day) == SubstanceGoal.StayingAway &&
                    visible(day) && !daysOff.isSick(day) && !plan.excused(day) &&
                    substances.goalOn(today) != null && !daysOff.isSick(today) && !plan.counts(today)
            }
            add(TrackerObservation(
                SubstancesTrackerRef, actions.keys.minOrNull(), asked,
                ObservationTarget.Daily(plan::kept, excusedOn = plan::excused),
                visibleOn = visible,
                countsOn = { day -> visible(day) && plan.counts(day) && !plan.awaitingCheckIn(day) },
                participatesInMood = substances.mo.enabled,
                progressPolicy = TrackerProgressPolicy.RecordedParts,
                answeredCheckInFor = answered,
                asksWhileExcused = { true },
                // Outside the streak Home can show a real check-in, but never an assumed one.
                partKeptOn = { _, day -> (substances.countsTowardStreakOn(day) || plan.logged(day)) && plan.kept(day) },
                owedPartsOn = { day -> if (plan.logged(day)) emptyList() else listOf(WholeDay) },
                assumedOn = { day -> plan.assumesWithoutEntry(day) && plan.kept(day) && !plan.logged(day) },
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

private fun SubstanceSettings.trackerReward(
    records: MoRecordIndex,
    visibility: Dated<Boolean>,
    holidays: HolidaySchedule,
    today: LocalDate,
): TrackerReward? {
    val bank = rewards ?: return null
    val plan = SubstancePlan(this, records, holidays, visibility::on, today)
    return dailyTrackerReward(
        SubstancesTrackerRef, today, bank::rulesOn, bank.periods?.firstOrNull()?.from, visibility,
        openOn = { day -> if (plan.kept(day)) 0 else 1 },
        takesPartOn = { day -> bank.takesPartOn(day) && plan.counts(day) },
        // A scheduled rest day keeps the bank and Mo's history visible, even with nothing due.
        bankShownOn = { day -> visibility.on(day) && goalOn(day) != null },
        excusedOn = plan::excused,
        awaitingCheckIn = substanceAskedDay(today).takeIf(plan::awaitingCheckIn),
    )
}

/** One day can have several targets, but at most one gap. Each weekly target spends its own free days. */
private class SubstancePlan(
    private val settings: SubstanceSettings,
    private val records: MoRecordIndex,
    private val holidays: HolidaySchedule,
    private val visible: (LocalDate) -> Boolean,
    private val today: LocalDate,
) {
    private enum class Result { Idle, Kept, Gap, AwaitingCheckIn }

    private val results = mutableMapOf<LocalDate, Result>()

    fun counts(day: LocalDate): Boolean = result(day) != Result.Idle
    fun kept(day: LocalDate): Boolean = result(day) == Result.Kept
    fun awaitingCheckIn(day: LocalDate): Boolean = result(day) == Result.AwaitingCheckIn
    fun logged(day: LocalDate): Boolean = settings.recordDayForStreak(day)?.let(records::isSubstancesLogged) == true

    fun excused(day: LocalDate): Boolean = settings.recordDayForStreak(day)?.let {
        holidays.isHoliday(it) && settings.whenAway.on(it) == WhenAway.Excused
    } == true

    fun assumesWithoutEntry(day: LocalDate): Boolean =
        settings.ruleOn(day) == SubstanceGoal.StayingAway && settings.exceptionsOnly.on(day)

    private fun result(day: LocalDate): Result = results.getOrPut(day) {
        val record = settings.recordDayForStreak(day) ?: return@getOrPut Result.Idle
        if (record != day) {
            return@getOrPut if (records.isSubstancesLogged(record)) Result.Kept else Result.Gap
        }
        // "None" is only possible once the day is over. Leave the following check-in open
        // until answered or until the next habit day starts, without moving the gap.
        val requiresConfirmation = !settings.exceptionsOnly.on(day)
        val needsEntry = requiresConfirmation && !records.isSubstancesLogged(day)
        if (needsEntry && day >= today) return@getOrPut Result.Idle
        var result = Result.Idle
        for (id in settings.stayingAwayOn(day)) {
            val standing = when {
                flexibleTarget(id, day) != null -> weeklyStanding(id, day)
                avoided(id, day) -> WeekStanding.Done
                else -> WeekStanding.Gap
            }
            when (standing) {
                WeekStanding.Gap -> return@getOrPut if (needsEntry && day == substanceAskedDay(today)) Result.AwaitingCheckIn else Result.Gap
                WeekStanding.Done -> if (!requiresConfirmation || day < today) result = Result.Kept
                WeekStanding.Free, WeekStanding.Extra -> Unit
            }
        }
        result
    }

    private fun avoided(id: String, day: LocalDate): Boolean =
        (settings.exceptionsOnly.on(day) || records.isSubstancesLogged(day)) && !records.isSubstanceUsedOn(day, setOf(id))

    private fun flexibleTarget(id: String, day: LocalDate): StayAwayPlan? =
        settings.stayAwayTargets.on(day)[id]?.takeIf { !it.isDaily && it.flexible > 0 && day.dayOfWeek !in it.fixed }

    /** Fixed days never consume the flexible allowance, even when both goals fall in one week. */
    private fun weeklyStanding(id: String, day: LocalDate): WeekStanding {
        val allowance = WeekAllowance()
        for (offset in day.dayOfWeek.value - 1 downTo 0) {
            val date = day.minusDays(offset.toLong())
            val target = flexibleTarget(id, date) ?: continue
            if (settings.goalOn(date) != SubstanceGoal.StayingAway || !visible(date)) continue
            if (holidays.isSick(date) || excused(date)) continue
            val standing = allowance.take(avoided(id, date), target.flexible, size = DaysPerWeek - target.fixed.size)
            if (date == day) return standing
        }
        return WeekStanding.Free
    }
}
