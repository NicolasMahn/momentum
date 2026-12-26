package de.nicolasmahn.momentum.domain.activity.route

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One position on a route, [secondsIn] seconds after its recording started. Coordinates are kept
 * to five decimals, about a metre, which is all a phone's GPS knows and what storage keeps: a
 * route measures the same live as it does once saved.
 */
data class RoutePoint private constructor(val latitude: Double, val longitude: Double, val secondsIn: Long) {
    companion object {
        fun of(latitude: Double, longitude: Double, secondsIn: Long): RoutePoint {
            require(latitude in -90.0..90.0 && longitude in -180.0..180.0) { "A position lies on the globe." }
            require(secondsIn >= 0) { "A point is at or after the start." }
            return RoutePoint(roundToFix(latitude), roundToFix(longitude), secondsIn)
        }

        /** A coordinate in the units storage keeps, hundred-thousandths of a degree. */
        fun fixUnits(degrees: Double): Long = (degrees * FixUnitsPerDegree).roundToLong()

        fun fromFixUnits(units: Long): Double = units / FixUnitsPerDegree

        private fun roundToFix(degrees: Double): Double = fromFixUnits(fixUnits(degrees))

        private const val FixUnitsPerDegree = 1e5
    }
}

/**
 * Where a person went during one recording: its stretches, each the points between a start or a
 * resume and the next pause, in time order. Nothing is measured across a pause, so standing at a
 * crossing with the recording paused adds neither distance nor time.
 *
 * [seconds] is how long the recording ran, from Start to Finish without the pauses: the time a
 * stopwatch would show, whatever the GPS found. A recording still under way keeps that clock
 * itself ([RouteRecording.runSeconds]), and its route so far says 0.
 *
 * The distance, the pace and the speed are derived here and nowhere else, so a route reads the
 * same on every screen, and a better rule applies to every route alike.
 */
data class Route(val stretches: List<List<RoutePoint>>, val seconds: Long = 0) {
    init {
        require(stretches.none { it.isEmpty() }) { "A stretch holds at least one point." }
        val times = stretches.flatten().map { it.secondsIn }
        require(times.zipWithNext().all { (earlier, later) -> earlier <= later }) { "A route's points are in time order." }
        require(seconds >= 0) { "A recording's time is not negative." }
    }

    val points: List<RoutePoint> get() = stretches.flatten()

    val isEmpty: Boolean get() = stretches.isEmpty()

    /**
     * The metres of the moving steps: between consecutive points of a stretch, covered at least at
     * [MovingMetersPerSecond]. A slower step is GPS wandering around someone standing still.
     */
    val distanceMeters: Double get() = steps().filter { it.isMoving }.sumOf { it.meters }

    /** This route with [point] added to its last stretch, or to a new one after a pause ([newStretch]). */
    fun adding(point: RoutePoint, newStretch: Boolean): Route = copy(
        stretches = if (newStretch || stretches.isEmpty()) stretches + listOf(listOf(point)) else stretches.dropLast(1) + listOf(stretches.last() + point),
    )

    /**
     * The route's speed over the time its recording ran, as at most [maxBars] bars of one round
     * length each ([SpeedBars.sliceSeconds]): the stretches in a row, without the pauses between
     * them. A bar is what the moving steps covered in its slice, as a speed, so standing still is
     * a gap and the bars add up to the distance. Null before there are two bars to show.
     *
     * [seconds] is the time the recording ran, which a recording under way gives as its clock so
     * far: the time since the last point stands at the end as gaps, so the bars go on while a
     * person stands.
     */
    fun speedBars(maxBars: Int = SpeedBars.Most, seconds: Long = this.seconds): SpeedBars? {
        val timed = timedSteps()
        val total = maxOf(timed.lastOrNull()?.ends ?: 0L, seconds)
        val slice = SpeedSliceSeconds.firstOrNull { total <= it * maxBars } ?: SpeedSliceSeconds.last()
        val count = ((total + slice - 1) / slice).toInt()
        if (count < 2) return null
        val meters = DoubleArray(count)
        for ((step, begins, ends) in timed) {
            if (!step.isMoving) continue
            // A step that crosses a slice's end gives each slice its share of the metres, by time.
            for (index in (begins / slice).toInt()..((ends - 1) / slice).toInt()) {
                val shared = minOf(ends, (index + 1) * slice) - maxOf(begins, index * slice)
                meters[index] += step.meters * shared / step.seconds
            }
        }
        // The last slice may be cut short by the route's end, and is measured over what there was of it.
        return SpeedBars(slice, meters.mapIndexed { index, covered -> covered / minOf(slice, total - index * slice) * 3.6 })
    }

    /**
     * The route cut every [every] metres, in order: whole splits, then what was left at the end if
     * it is far enough to measure. A split takes the time from one mark to the next, standing still
     * included and pauses not. The wait for the first position and after the last belongs to none.
     */
    fun splits(every: Double): List<RouteSplit> {
        require(every >= MeasurableMeters) { "A split is long enough to measure." }
        val splits = mutableListOf<RouteSplit>()
        var covered = 0.0
        var splitBegan = 0.0
        val timed = timedSteps()
        for ((step, begins, ends) in timed) {
            if (!step.isMoving) continue
            // A long step can hold several marks; each is passed at its share of the step's time.
            while (covered + step.meters >= (splits.size + 1) * every) {
                val passed = begins + (ends - begins) * ((splits.size + 1) * every - covered) / step.meters
                splits += RouteSplit(every, passed - splitBegan)
                splitBegan = passed
            }
            covered += step.meters
        }
        val rest = covered - splits.size * every
        return if (rest >= MeasurableMeters) splits + RouteSplit(rest, timed.last().ends - splitBegan) else splits
    }

    /** Every step with when it began and ended, on a clock that skips the pauses. */
    private fun timedSteps(): List<TimedStep> {
        var offset = 0L
        return stretches.flatMap { stretch ->
            val start = stretch.first().secondsIn
            stretch.zipWithNext { from, to ->
                TimedStep(Step(metersBetween(from, to), to.secondsIn - from.secondsIn), offset + from.secondsIn - start, offset + to.secondsIn - start)
            }.also { offset += stretch.last().secondsIn - start }
        }
    }

    private data class TimedStep(val step: Step, val begins: Long, val ends: Long)

    private fun steps(): List<Step> = stretches.flatMap(::steps)

    private fun steps(stretch: List<RoutePoint>): List<Step> = stretch.zipWithNext { from, to ->
        Step(meters = metersBetween(from, to), seconds = to.secondsIn - from.secondsIn)
    }

    /**
     * A step moved when it was covered at least at [MovingMetersPerSecond], within [LongestGapSeconds].
     * A longer gap had no fix at all: a tunnel is passed sooner, so it is a stop indoors, whatever
     * the distance across it says.
     */
    private data class Step(val meters: Double, val seconds: Long) {
        val isMoving: Boolean get() = seconds in 1..LongestGapSeconds && meters / seconds >= MovingMetersPerSecond
    }

    companion object {
        val Empty = Route(emptyList())

        /** Slower than a slow walk is standing about with the phone, not moving. */
        const val MovingMetersPerSecond = 0.5

        const val LongestGapSeconds = 120L
    }
}

/** One piece of a route: how far it went and the seconds it took. */
data class RouteSplit(val meters: Double, val seconds: Double) {
    val secondsPerKilometer: Double get() = seconds * 1_000 / meters
}

/**
 * The seconds of the fastest [count] whole splits in a row, or null for a route with fewer. Read
 * from the splits a person sees as bars, so the fastest kilometre is always one of those bars.
 */
fun List<RouteSplit>.fastest(count: Int, every: Double): Double? =
    filter { it.meters >= every }.windowed(count).minOfOrNull { row -> row.sumOf(RouteSplit::seconds) }

/** A route's speed as bars, each over [sliceSeconds] in a row and in km/h, in the order they were run. */
data class SpeedBars(val sliceSeconds: Long, val kilometersPerHour: List<Double>) {
    /** The tallest bar, or 0 where nothing moved. */
    val top: Double get() = kilometersPerHour.maxOrNull() ?: 0.0

    companion object {
        /** The most bars a chart holds; a longer recording's bars each stand for more time. */
        const val Most = 30

        /** A recording's bars before there are any: of the shortest length, which its first ones will have. */
        val None = SpeedBars(SpeedSliceSeconds.first(), emptyList())
    }
}

/** The lengths a bar's slice may have: round ones, so "a bar every 30 s" can be said. */
private val SpeedSliceSeconds = listOf(10L, 15L, 30L, 60L, 120L, 300L, 600L, 900L, 1800L, 3600L)

/** Metres between two points along the globe's surface (haversine), close enough for anything on foot or by bike. */
fun metersBetween(from: RoutePoint, to: RoutePoint): Double {
    val lat1 = Math.toRadians(from.latitude)
    val lat2 = Math.toRadians(to.latitude)
    val dLat = lat2 - lat1
    val dLon = Math.toRadians(to.longitude - from.longitude)
    val h = sin(dLat / 2).let { it * it } + cos(lat1) * cos(lat2) * sin(dLon / 2).let { it * it }
    return 2 * EarthRadiusMeters * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

private const val EarthRadiusMeters = 6_371_008.8

/**
 * Seconds a kilometre took over [seconds], or null before the route went far enough to say: what
 * a runner reads. A cyclist reads [kilometersPerHour] instead; both come from the same two numbers.
 */
fun Route.secondsPerKilometer(seconds: Long = this.seconds): Long? =
    distanceMeters.takeIf { it >= MeasurableMeters && seconds > 0 }?.let { (seconds * 1000 / it).roundToLong() }

/** The speed over [seconds]. Nothing covered yet is standing still, so there is always one to show. */
fun Route.kilometersPerHour(seconds: Long = this.seconds): Double = if (seconds > 0) distanceMeters / seconds * 3.6 else 0.0

/** Below this, a pace says more about GPS noise than about the person. */
private const val MeasurableMeters = 50.0

/**
 * The speed at [secondsIn] on the route's own clock, for a recording still running: what its last
 * stretch covered over the [SpeedWindowSeconds] before then. No point that recent is standing
 * still, or no GPS, and reads 0.
 */
fun Route.kilometersPerHourAt(secondsIn: Long): Double {
    val stretch = stretches.lastOrNull() ?: return 0.0
    val first = stretch.indexOfFirst { it.secondsIn >= secondsIn - SpeedWindowSeconds }
    if (first < 0) return 0.0
    // The step that led into the window belongs to it, so one recent point still has a speed.
    val window = stretch.subList((first - 1).coerceAtLeast(0), stretch.size)
    val seconds = window.last().secondsIn - window.first().secondsIn
    return if (seconds > 0) window.zipWithNext(::metersBetween).sum() / seconds * 3.6 else 0.0
}

/** Long enough to smooth a GPS spike away, short enough to follow a sprint. */
const val SpeedWindowSeconds = 10L
