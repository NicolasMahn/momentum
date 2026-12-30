package de.nicolasmahn.momentum.domain.mo

import java.time.LocalDate
import kotlin.math.roundToInt

/** Mo's heat in percent: 100 is full fire, 0 is burnt out. */
internal const val FullHeat = 100

/** Where a Mo nobody has a history with begins. */
internal const val StartingHeat = 60

/** A full day warms him by this much and an empty one cools him by as much, so each empty day costs him a whole state. */
private const val DayHeat = 25

/** The most heat the day that ended a streak leaves him: he is dimming at once, however bright he was. */
private const val HeatAfterLostStreak = 50

/**
 * His heat once a day is finished. It moves by the share of the day's tasks that held, in a
 * straight line with half of them leaving him as he was, so what one task weighs depends on how
 * many there are. A null [heldShare] is a day that asked nothing.
 */
internal fun heatAfterDay(heat: Int, heldShare: Double?, endedStreak: Boolean): Int {
    val moved = (heat + dayHeat(heldShare)).coerceIn(0, FullHeat)
    return if (endedStreak) minOf(moved, HeatAfterLostStreak) else moved
}

/** What a day with this share of its tasks held adds to his heat, or takes from it. */
internal fun dayHeat(share: Double?): Int =
    if (share == null) 0 else ((2 * share - 1) * DayHeat).roundToInt()

/** The days that ended a running streak. A further miss with no streak left to lose is not one. */
internal fun MoStreak.daysThatEndedIt(): Set<LocalDate> = buildSet {
    var running = false
    history.forEach { (date, mark) ->
        when (mark) {
            MoDayMark.Perfect -> running = true
            MoDayMark.Missed -> {
                if (running) add(date)
                running = false
            }
            else -> Unit
        }
    }
}
