package de.nicolasmahn.momentum.feature.statistics

import de.nicolasmahn.momentum.core.time.CalendarWeeksWindow
import de.nicolasmahn.momentum.core.time.isValidDateKey
import de.nicolasmahn.momentum.core.time.parseDateKey
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.substance.Substance

/** What a day says of the substances that count. A day nobody logged is a state of its own and never one without. */
internal enum class SubstanceDayMark {
    /** The day was logged, with none of them. */
    Without,

    WithUse,
    NotLogged,

    /** Before the first record, today while it holds none, or a day still to come. */
    Nothing,
}

internal data class SubstanceCalendarDay(
    val dateKey: String,
    val mark: SubstanceDayMark,
    /** The IDs of everything used that day, whether it counts or not. */
    val used: Set<String>,
)

/** One substance's days with a use, beside the same number of days before the range. */
internal data class SubstanceUse(
    val substance: Substance,
    val days: Int,
    /** Null where the records do not reach back that far, which would make fewer look like less. */
    val daysBefore: Int?,
)

internal data class SubstanceStatistics(
    val days: List<SubstanceCalendarDay>,
    /** The substances the days are about, when those are not all that are tracked: the ones stayed away from. */
    val only: List<Substance>?,
    val uses: List<SubstanceUse>,
    /** The days the range has so far, which is how many the comparison before it spans. */
    val span: Int,
) {
    val without: Int = days.count { it.mark == SubstanceDayMark.Without }
    val withUse: Int = days.count { it.mark == SubstanceDayMark.WithUse }
    val notLogged: Int = days.count { it.mark == SubstanceDayMark.NotLogged }
    val logged: Int get() = without + withUse

    /** The logged days with nothing at all, where [without] is only about what counts. */
    val none: Int = days.count { it.mark == SubstanceDayMark.Without && it.used.isEmpty() }
}

/**
 * The range's days read for what a person stays away from, or for everything they track where that
 * is nothing. A day with only another substance is one without, as the streak reads it too.
 */
internal fun AppState.substanceStatistics(window: CalendarWeeksWindow): SubstanceStatistics {
    val awayFrom = substances.trackedSubstances.filter { substances.isStayingAway(it.id) }
    // By ID even where these are all that are tracked: the log may still hold one tracked before.
    val counted = awayFrom.takeIf { it.isNotEmpty() }?.mapTo(mutableSetOf()) { it.id }
    val usedOn = substanceLogs.groupBy({ it.dateKey }) { it.substanceId }.mapValues { (_, ids) -> ids.toSet() }
    val used = substanceLogs.filter { counted == null || it.substanceId in counted }.mapTo(mutableSetOf()) { it.dateKey }
    val logged = substanceLogs.mapTo(mutableSetOf()) { it.dateKey } + substanceNoneDays.map { it.dateKey }
    val first = logged.filter(::isValidDateKey).minOrNull()
    val today = window.visibleDateKeys.max()
    val span = window.visibleDateKeys.size
    val start = requireNotNull(parseDateKey(window.dateKeys.first()))
    val before = List(span) { start.minusDays(it + 1L).toString() }

    return SubstanceStatistics(
        days = window.dateKeys.map { key ->
            val happened = key in window.visibleDateKeys
            SubstanceCalendarDay(
                dateKey = key,
                mark = when {
                    !happened -> SubstanceDayMark.Nothing
                    key in used -> SubstanceDayMark.WithUse
                    key in logged -> SubstanceDayMark.Without
                    first == null || key < first || key == today -> SubstanceDayMark.Nothing
                    else -> SubstanceDayMark.NotLogged
                },
                used = usedOn[key].orEmpty(),
            )
        },
        only = awayFrom.takeIf { it.isNotEmpty() && it.size < substances.trackedSubstances.size },
        uses = substances.trackedSubstances.map { substance ->
            val own = substanceLogs.filter { it.substanceId == substance.id }.mapTo(mutableSetOf()) { it.dateKey }
            SubstanceUse(
                substance = substance,
                days = window.visibleDateKeys.count { it in own },
                daysBefore = if (first != null && first <= before.last()) before.count { it in own } else null,
            )
        },
        span = span,
    )
}
