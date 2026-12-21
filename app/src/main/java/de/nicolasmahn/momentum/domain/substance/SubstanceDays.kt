package de.nicolasmahn.momentum.domain.substance

import java.time.LocalDate

/** The check-in asks about a finished habit day, regardless of which goal is active. */
fun substanceAskedDay(today: LocalDate): LocalDate = today.minusDays(1)

fun canSayNoSubstanceOn(day: LocalDate, today: LocalDate): Boolean = day < today

/**
 * A weekly plan owns the day of the behaviour. A logging-only streak owns the next day's
 * check-in. Switching to logging must not judge the last weekly record a second time.
 */
fun SubstanceSettings.recordDayForStreak(day: LocalDate): LocalDate? = when (ruleOn(day)) {
    SubstanceGoal.StayingAway -> day
    SubstanceGoal.Logging -> substanceAskedDay(day).takeUnless { goalOn(it) == SubstanceGoal.StayingAway }
}

/** At a change of rule a record can be outside both goals, but it can never count twice. */
fun SubstanceSettings.streakDayForRecord(record: LocalDate): LocalDate? {
    val next = record.plusDays(1)
    if (recordDayForStreak(next) == record) return next
    return record.takeIf { recordDayForStreak(it) == it }
}
