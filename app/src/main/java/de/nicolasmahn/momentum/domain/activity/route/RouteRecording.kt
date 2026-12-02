package de.nicolasmahn.momentum.domain.activity.route

/**
 * One fix as the phone reports it: where, how sure (metres), and when. [speedMetersPerSecond] is
 * the speed the GPS measures by itself, from the satellites' signals and not from where it was
 * before, or null where the phone gives none: it stays near zero while a position jumps about.
 */
data class LocationFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val timeMillis: Long,
    val speedMetersPerSecond: Float? = null,
) {
    /** Whether the phone's own speed says it is not moving. */
    val saysStanding: Boolean get() = speedMetersPerSecond != null && speedMetersPerSecond < Route.MovingMetersPerSecond
}

/**
 * A recording under way, of the activity [activityId], started at [startedAtMillis]: the route so
 * far, and its pauses. It is plain data so the recorder can keep it in a file and pick it up again
 * after the system stopped the app.
 *
 * It is made a few seconds before it starts ([hasStarted]), so the phone can find GPS before the
 * clock runs: until then no fix is kept and no time counts.
 */
data class RouteRecording(
    val activityId: String,
    val startedAtMillis: Long,
    val route: Route = Route.Empty,
    /** When the pause under way began, or null while the recording runs. */
    val pausedAtMillis: Long? = null,
    /** How long the pauses it came back from lasted, together. */
    val pausedMillis: Long = 0,
    /** Whether the next kept point begins a new stretch: true after a resume, so no step spans the pause. */
    val stretchEnded: Boolean = false,
    /** Fixes refused in a row as too far from the last point; enough of them say the last point was the wrong one. */
    val jumpsInARow: Int = 0,
    /**
     * The last fix taken in, kept or not, and not itself a jump. A jump is judged against it, where
     * and when it was: after a long stop the last kept point is old, and a wrong fix would look
     * reachable from it. It only steers the judging, so the recorder's file leaves it out.
     */
    val lastSeen: RoutePoint? = null,
    /** The seconds of the last fix taken in at all, refused ones included: a spike of two fixes is judged a second apart, not two. */
    val lastFixSecondsIn: Long? = null,
) {
    val paused: Boolean get() = pausedAtMillis != null

    /** Whether its clock runs at [timeMillis], or it still waits for its start. */
    fun hasStarted(timeMillis: Long): Boolean = timeMillis >= startedAtMillis

    /** The seconds left at [timeMillis] until it starts, counted as a countdown says them: 10 down to 1, and 0 once it has. */
    fun secondsToStart(timeMillis: Long): Long = ((startedAtMillis - timeMillis + 999) / 1000).coerceAtLeast(0)

    /** This recording starting at [timeMillis], for a person who does not wait the countdown out; one that has started stays as it is. */
    fun startingAt(timeMillis: Long): RouteRecording = if (hasStarted(timeMillis)) this else copy(startedAtMillis = timeMillis)

    /** The seconds since the start at [timeMillis], pauses included: when a point was, on the route's own clock. */
    fun secondsIn(timeMillis: Long): Long = ((timeMillis - startedAtMillis) / 1000).coerceAtLeast(0)

    /**
     * The seconds it has run at [timeMillis]: since the start, without its pauses. This is the
     * time the clock shows and the entry keeps. It runs whether or not the phone finds GPS and
     * whether or not the person moves; a wait at a red light counts unless they pause.
     */
    fun runSeconds(timeMillis: Long): Long = (((pausedAtMillis ?: timeMillis) - startedAtMillis - pausedMillis) / 1000).coerceAtLeast(0)

    /** The route as an entry keeps it once the recording ends at [timeMillis]: with the time it ran. */
    fun finished(timeMillis: Long): Route = route.copy(seconds = runSeconds(timeMillis))

    /**
     * This recording with [fix] kept where it says something: not while paused, not when the phone
     * is unsure by more than [MaxAccuracyMeters], not before the last point, not when reaching it
     * would have taken more than [MaxMetersPerSecond], which no one runs or cycles, and not when
     * it lies closer to the last point than the phone is sure of, or than [MinStepMeters]. GPS
     * wanders within its accuracy while a person stands still, and those wanders are dropped.
     * When the person moves on, the first fix outside that circle is kept, and the step to it is
     * a slow one, which adds no distance. The first fix after a start or a resume is kept however
     * near: it begins a stretch, and no step leads to it.
     *
     * Indoors and between houses a position also jumps farther than the phone admits, and such a
     * jump would count as a few fast metres. The phone's own speed does not jump with it: while it
     * says the phone stands ([LocationFix.saysStanding]), a fix is dropped up to
     * [StandingBelievedMeters] from the last point. Farther away the position is believed over
     * the speed, so a phone whose speed is wrong still records, in longer steps.
     *
     * A jump is usually one wrong fix, and is dropped. But when [JumpsToReanchor] fixes in a row
     * are too far, the last point was the wrong one, such as a stale first fix from where the
     * phone was last: the route goes on from here in a new stretch, so nothing is measured across
     * the gap, and a lone point the jump left behind is dropped.
     */
    fun taking(fix: LocationFix): RouteRecording {
        if (paused || fix.accuracyMeters > MaxAccuracyMeters || fix.timeMillis < startedAtMillis) return this
        val point = RoutePoint.of(fix.latitude, fix.longitude, secondsIn(fix.timeMillis))
        val last = route.stretches.lastOrNull()?.lastOrNull()
        // Time runs forward across stretches too, whatever the clock did meanwhile.
        if (last != null && point.secondsIn < last.secondsIn) return this
        if (last != null && !stretchEnded) {
            val previous = lastSeen ?: last
            val seconds = (point.secondsIn - maxOf(previous.secondsIn, lastFixSecondsIn ?: previous.secondsIn)).coerceAtLeast(1)
            if (metersBetween(previous, point) > MaxMetersPerSecond * seconds) {
                if (jumpsInARow + 1 < JumpsToReanchor) return copy(jumpsInARow = jumpsInARow + 1, lastFixSecondsIn = point.secondsIn)
                val kept = Route(route.stretches.filterNot { it.size == 1 && it.single() == last })
                return copy(route = kept.adding(point, newStretch = true), stretchEnded = false, jumpsInARow = 0, lastSeen = point, lastFixSecondsIn = point.secondsIn)
            }
            // Inside the circle: it agrees with the last point, so jumps before it were stray ones.
            // The circle of a phone that says it stands is as wide as that word is believed.
            val circle = if (fix.saysStanding) StandingBelievedMeters else maxOf(MinStepMeters, fix.accuracyMeters.toDouble())
            if (metersBetween(last, point) < circle) {
                return copy(jumpsInARow = 0, lastSeen = point, lastFixSecondsIn = point.secondsIn)
            }
            // A step within one second measures no time, so its metres would count for nothing: the
            // next point, a second on, measures them instead.
            if (point.secondsIn == last.secondsIn) return copy(jumpsInARow = 0, lastSeen = point, lastFixSecondsIn = point.secondsIn)
        }
        return copy(route = route.adding(point, newStretch = stretchEnded), stretchEnded = false, jumpsInARow = 0, lastSeen = point, lastFixSecondsIn = point.secondsIn)
    }

    /** Paused at [timeMillis]. One paused before it started starts there, paused, so no pause reaches back before its start. */
    fun pausing(timeMillis: Long): RouteRecording =
        if (paused) this else startingAt(timeMillis).copy(pausedAtMillis = timeMillis, stretchEnded = true)

    fun resuming(timeMillis: Long): RouteRecording {
        val since = pausedAtMillis ?: return this
        return copy(pausedAtMillis = null, pausedMillis = pausedMillis + (timeMillis - since).coerceAtLeast(0))
    }

    companion object {
        const val MaxAccuracyMeters = 25f
        const val MinStepMeters = 5.0

        /** Farther than a position wanders indoors, and near enough that a wrong speed costs a route only its finer turns. */
        const val StandingBelievedMeters = 50.0

        /** About 108 km/h: faster than anyone on foot or by bike, slower than most GPS jumps. */
        const val MaxMetersPerSecond = 30.0

        const val JumpsToReanchor = 3
    }
}
