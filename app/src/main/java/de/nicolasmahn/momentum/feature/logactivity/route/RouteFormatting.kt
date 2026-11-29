package de.nicolasmahn.momentum.feature.logactivity.route

import androidx.annotation.StringRes
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.format.formatFixedDecimals
import de.nicolasmahn.momentum.domain.activity.DistanceUnit
import java.util.Locale
import kotlin.math.roundToLong

/** A distance in [unit] with two decimals in [locale]'s style, "2.31" or "2,31": a runner reads ten metres. */
internal fun formatDistance(meters: Double, unit: DistanceUnit, locale: Locale): String = formatFixedDecimals(meters / unit.meters, DistanceDecimals, locale)

/** A distance shows a hundredth of its unit, wherever it stands. */
internal const val DistanceDecimals = 2

/** A speed in [unit] an hour with one decimal, "18.4" or "18,4". */
internal fun formatSpeed(kilometersPerHour: Double, unit: DistanceUnit, locale: Locale): String =
    formatFixedDecimals(kilometersPerHour * 1_000 / unit.meters, 1, locale)

/** The seconds one of [unit] took, from the seconds a kilometre took. */
internal fun secondsPer(unit: DistanceUnit, secondsPerKilometer: Long): Long = (secondsPerKilometer * unit.meters / 1_000).roundToLong()

/** The words a unit's numbers stand in: a distance, a speed, what the time per distance is called, and the bars' tallest. */
internal class DistanceWords(@param:StringRes val distance: Int, @param:StringRes val speed: Int, @param:StringRes val timePer: Int, @param:StringRes val barsTop: Int)

internal val DistanceUnit.words: DistanceWords
    get() = when (this) {
        DistanceUnit.Kilometers -> DistanceWords(R.string.activity_route_kilometers, R.string.activity_route_speed, R.string.activity_route_stat_pace, R.string.activity_route_bars_top)
        DistanceUnit.Miles -> DistanceWords(R.string.activity_route_miles, R.string.activity_route_speed_miles, R.string.activity_route_stat_pace_miles, R.string.activity_route_bars_top_miles)
    }

/** A clock: "12:04" below an hour, "1:02:03" from one on. */
internal fun formatClock(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = seconds % 3600 / 60
    val rest = seconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(Locale.ROOT, hours, minutes, rest) else "%d:%02d".format(Locale.ROOT, minutes, rest)
}
