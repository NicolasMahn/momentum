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

/** The words a unit's numbers stand in, each a whole phrase, since a language may bend the unit inside it. */
internal class DistanceWords(
    @param:StringRes val distance: Int,
    @param:StringRes val speed: Int,
    /** What the time per distance is called, over its number. */
    @param:StringRes val timePer: Int,
    /** That time in full, on its own: "7:05 min per km". */
    @param:StringRes val pace: Int,
    /** The speed bars' tallest. */
    @param:StringRes val barsTop: Int,
    /** The time per distance beside another recording's. */
    @param:StringRes val faster: Int,
    @param:StringRes val slower: Int,
    @param:StringRes val samePace: Int,
)

internal val DistanceUnit.words: DistanceWords
    get() = when (this) {
        DistanceUnit.Kilometers -> KilometerWords
        DistanceUnit.Miles -> MileWords
    }

private val KilometerWords = DistanceWords(
    distance = R.string.activity_route_kilometers,
    speed = R.string.activity_route_speed,
    timePer = R.string.activity_route_stat_pace,
    pace = R.string.activity_route_pace_kilometer,
    barsTop = R.string.activity_route_bars_top,
    faster = R.string.activity_route_faster,
    slower = R.string.activity_route_slower,
    samePace = R.string.activity_route_same_pace,
)

private val MileWords = DistanceWords(
    distance = R.string.activity_route_miles,
    speed = R.string.activity_route_speed_miles,
    timePer = R.string.activity_route_stat_pace_miles,
    pace = R.string.activity_route_pace_mile,
    barsTop = R.string.activity_route_bars_top_miles,
    faster = R.string.activity_route_faster_miles,
    slower = R.string.activity_route_slower_miles,
    samePace = R.string.activity_route_same_pace_miles,
)

/** A clock: "12:04" below an hour, "1:02:03" from one on. */
internal fun formatClock(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = seconds % 3600 / 60
    val rest = seconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(Locale.ROOT, hours, minutes, rest) else "%d:%02d".format(Locale.ROOT, minutes, rest)
}
