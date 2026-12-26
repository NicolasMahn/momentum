package de.nicolasmahn.momentum.feature.logactivity.route

import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.format.DateStyle
import de.nicolasmahn.momentum.core.format.dateText
import de.nicolasmahn.momentum.core.text.UiText
import de.nicolasmahn.momentum.core.text.joinedBy
import de.nicolasmahn.momentum.core.text.uiText
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.activity.ActivityEntry
import de.nicolasmahn.momentum.domain.activity.DistanceUnit
import de.nicolasmahn.momentum.domain.activity.route.Route
import de.nicolasmahn.momentum.domain.activity.route.RouteSplit
import de.nicolasmahn.momentum.domain.activity.route.fastest
import de.nicolasmahn.momentum.domain.activity.route.secondsPerKilometer
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.roundToLong

/** One recorded route with the entry it belongs to. Its numbers are walked once, however many places show them. */
internal class RecordedRoute(val entry: ActivityEntry, val route: Route) {
    val meters: Double by lazy { route.distanceMeters }
    val seconds: Long get() = route.seconds
    val secondsPerKilometer: Long? by lazy { route.secondsPerKilometer() }

    fun splits(unit: DistanceUnit): List<RouteSplit> = route.splits(unit.meters)

    /** Entries are values, so two readings of one entry are the same recording. */
    override fun equals(other: Any?): Boolean = other is RecordedRoute && other.entry == entry
    override fun hashCode(): Int = entry.hashCode()
}

/** Every recorded route of the activity, newest first. */
internal fun AppState.recordedRoutesOf(activityId: String): List<RecordedRoute> = activityEntries
    .filter { it.activityId == activityId }
    .mapNotNull { entry -> entry.route?.let { RecordedRoute(entry, it) } }
    .sortedByDescending { it.entry.timestampMillis }

internal fun AppState.recordedRoute(entryId: String): RecordedRoute? =
    activityEntries.firstOrNull { it.id == entryId }?.let { entry -> entry.route?.let { RecordedRoute(entry, it) } }

/**
 * A recording beside the one before it of the same activity: how much further it went, in the
 * unit's hundredths, and how many seconds more each kilometre or mile took. Both are differences
 * of the numbers as they are shown, so a person who subtracts them gets the same.
 */
internal data class RouteComparison(
    val previous: RecordedRoute,
    val unit: DistanceUnit,
    val further: BigDecimal,
    val slowerBy: Long,
)

/**
 * This recording beside the last one before it that went far enough to measure, or null for the
 * first. Distance and time per kilometre are always told together: a short run is easily a fast one.
 */
internal fun AppState.comparisonOf(recorded: RecordedRoute, unit: DistanceUnit): RouteComparison? {
    val pace = recorded.secondsPerKilometer ?: return null
    val previous = recordedRoutesOf(recorded.entry.activityId)
        .firstOrNull { it.entry.timestampMillis < recorded.entry.timestampMillis && it.secondsPerKilometer != null } ?: return null
    return RouteComparison(
        previous = previous,
        unit = unit,
        further = shownDistance(recorded.meters, unit) - shownDistance(previous.meters, unit),
        slowerBy = secondsPer(unit, pace) - secondsPer(unit, requireNotNull(previous.secondsPerKilometer)),
    )
}

/** A distance as it is shown, to the hundredth, for sums and differences of what a person reads. */
internal fun shownDistance(meters: Double, unit: DistanceUnit): BigDecimal =
    BigDecimal(meters / unit.meters).setScale(DistanceDecimals, RoundingMode.HALF_EVEN)

internal fun distanceText(meters: Double, unit: DistanceUnit): UiText = distanceText(shownDistance(meters, unit), unit)

internal fun distanceText(distance: BigDecimal, unit: DistanceUnit): UiText =
    uiText(unit.words.distance, UiText.Number(distance.toDouble(), decimals = DistanceDecimals))

/** "9.85 km · 1:11:35", as a recording is said in one line. */
internal fun RecordedRoute.summary(unit: DistanceUnit): UiText =
    listOf(distanceText(meters, unit), UiText.Verbatim(formatClock(seconds))).joinedBy(" · ")

/** "0.37 km further, 6 s per km faster": facts beside each other, with no word on which of them is better. */
internal fun RouteComparison.text(): UiText {
    val distance = when (further.signum()) {
        0 -> uiText(R.string.activity_route_same_distance)
        1 -> uiText(R.string.activity_route_further, distanceText(further, unit))
        else -> uiText(R.string.activity_route_shorter, distanceText(further.negate(), unit))
    }
    val pace = if (slowerBy == 0L) uiText(unit.words.samePace) else uiText(if (slowerBy < 0) unit.words.faster else unit.words.slower, secondsText(abs(slowerBy)))
    return listOf(distance, pace).joinedBy(", ")
}

/** Which recording it is compared with, so the numbers can be checked: "Compared with Fri 22 Jan, 9.48 km". */
internal fun RouteComparison.reference(): UiText =
    uiText(R.string.activity_route_compared, dateText(previous.entry.dateKey, DateStyle.WeekdayDayMonth), distanceText(previous.meters, unit))

/** "6 s" below a minute, and "1:05 min" from one on. */
private fun secondsText(seconds: Long): UiText =
    if (seconds < 60) uiText(R.string.activity_route_seconds, seconds.toInt()) else uiText(R.string.activity_route_pace, formatClock(seconds))

/** The fastest [count] whole kilometres or miles in a row, in seconds, or null for a route with fewer. */
internal fun RecordedRoute.fastestSeconds(count: Int, unit: DistanceUnit): Long? = splits(unit).fastest(count, unit.meters)?.roundToLong()
