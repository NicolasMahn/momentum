package de.nicolasmahn.momentum.domain.activity.route

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteTest {
    private val start = 1_700_000_000_000L

    /** A fix [meters] north of the start line, [seconds] in, as sure as a phone outdoors is. */
    private fun north(meters: Double, seconds: Long, accuracy: Float = 5f, speed: Float? = null) =
        LocationFix(Origin.latitude + meters / MetersPerDegreeLatitude, Origin.longitude, accuracy, start + seconds * 1000, speed)

    private fun recorded(vararg fixes: LocationFix): RouteRecording =
        fixes.fold(RouteRecording("act_run", start)) { recording, fix -> recording.taking(fix) }

    /** The moment [seconds] after the recording started. */
    private fun at(seconds: Long): Long = start + seconds * 1000

    @Test
    fun aRunMeasuresItsDistanceAndHowFastItWasOverTheTimeItRan() {
        // One kilometre north in 300 seconds: a 5:00 pace, 12 km/h.
        val recording = recorded(*(0..100).map { north(it * 10.0, it * 3L) }.toTypedArray())
        val route = recording.finished(at(300))
        assertEquals(1000.0, route.distanceMeters, 2.0)
        assertEquals(300L, route.seconds)
        assertEquals(300L, route.secondsPerKilometer())
        assertEquals(12.0, route.kilometersPerHour(), 0.05)
    }

    @Test
    fun theClockRunsFromTheStartAndStandsOnlyWhilePaused() {
        // No fix ever comes, as indoors: the time still counts.
        val recording = RouteRecording("act_run", start)
        assertEquals(75L, recording.runSeconds(at(75)))
        val paused = recording.pausing(at(80))
        assertEquals(80L, paused.runSeconds(at(200)))
        val resumed = paused.resuming(at(200))
        assertEquals(90L, resumed.runSeconds(at(210)))
        // A second pause adds to the first, and the finished route keeps the time it ran.
        val pausedAgain = resumed.pausing(at(210))
        assertEquals(90L, pausedAgain.finished(at(500)).seconds)
        assertEquals(95L, pausedAgain.resuming(at(300)).runSeconds(at(305)))
    }

    @Test
    fun fixesThatShareASecondKeepTheirDistance() {
        // A steady ride at 8 m/s, its fixes 980 ms and 1020 ms apart, so some fall in the same second.
        val fixes = (0..20).map { index ->
            val millis = index / 2 * 2000L + if (index % 2 == 1) 980L else 0L
            LocationFix(Origin.latitude + millis * 0.008 / MetersPerDegreeLatitude, Origin.longitude, 5f, start + 10 + millis)
        }
        val route = fixes.fold(RouteRecording("act_run", start)) { recording, fix -> recording.taking(fix) }.route
        assertEquals(160.0, route.distanceMeters, 3.0)
    }

    @Test
    fun aRecordingWaitsForItsStartAndNothingCountsBeforeIt() {
        // Made ten seconds ahead, so the phone finds GPS first: no time and no fix counts until then.
        val waiting = RouteRecording("act_run", at(10))
        assertEquals(false, waiting.hasStarted(at(4)))
        assertEquals(6L, waiting.secondsToStart(at(4)))
        assertEquals(1L, waiting.secondsToStart(start + 9_400))
        assertEquals(0L, waiting.runSeconds(at(4)))
        assertTrue(waiting.taking(LocationFix(Origin.latitude, Origin.longitude, 5f, at(4))).route.isEmpty)
        assertEquals(true, waiting.hasStarted(at(10)))
        assertEquals(0L, waiting.secondsToStart(at(12)))
        assertEquals(5L, waiting.runSeconds(at(15)))

        // Started by hand, it runs from that moment; once it runs, the moment stays.
        val early = waiting.startingAt(at(4))
        assertEquals(3L, early.runSeconds(at(7)))
        assertEquals(early, early.startingAt(at(6)))

        // Paused before its start, it starts there, paused, and no pause reaches back before it.
        val held = waiting.pausing(at(3))
        assertEquals(0L, held.runSeconds(at(60)))
        assertEquals(20L, held.resuming(at(60)).runSeconds(at(80)))
    }

    @Test
    fun standingStillAddsNoDistance() {
        // 500 m at 10 m every 3 s, two minutes at a crossing while GPS wanders by a few metres, 500 m more.
        val out = (0..50).map { north(it * 10.0, it * 3L) }
        val wander = (1..40).map { north(500.0 + (it % 3), 150L + it * 3) }
        val back = (1..50).map { north(500.0 + it * 10.0, 270L + it * 3) }
        val route = recorded(*(out + wander + back).toTypedArray()).route
        // The first step out of the wait is slow, so it is no moving step, and its 10 m go with the wait.
        assertEquals(990.0, route.distanceMeters, 2.0)

        // A phone left on a bench drifts slowly: kept points, but no distance.
        val drifting = recorded(north(0.0, 0), north(100.0, 30), north(106.0, 60), north(112.0, 90)).route
        assertEquals(100.0, drifting.distanceMeters, 1.0)
    }

    /**
     * Indoors a position jumps farther than the phone admits, at a speed a cyclist could reach.
     * The phone's own speed does not jump with it, and while that says standing, nothing is kept.
     */
    @Test
    fun aPositionThatJumpsWhileThePhoneSaysItStandsAddsNoDistance() {
        // Five minutes on a chair: every seven seconds the position jumps 20 to 39 m away and back.
        fun sitting(speed: Float?) = recorded(
            *(0..300L).map { second -> north(if (second % 7 == 3L) 20.0 + second % 20 else (second % 3).toDouble(), second, accuracy = 8f, speed = speed) }.toTypedArray(),
        ).route
        assertEquals(0.0, sitting(speed = 0f).distanceMeters, 0.0)
        assertEquals(1, sitting(speed = 0.2f).points.size)
        // The same fixes without a speed are what a jumping position does to a route on its own.
        assertTrue(sitting(speed = null).distanceMeters > 300.0)

        // Moving, the speed says so, and the route is what it was without one.
        fun jog(speed: Float?) = recorded(*(0..300L).map { north(it * 3.0, it, speed = speed) }.toTypedArray()).route
        assertEquals(jog(speed = null), jog(speed = 3f))
    }

    /** A phone whose speed says standing while it is carried away is believed only so far: the route goes on, in longer steps. */
    @Test
    fun aPhoneThatSaysItStandsWhileItMovesStillRecords() {
        val walk = recorded(*(0..600L).map { north(it * 1.4, it, speed = 0f) }.toTypedArray()).route
        assertEquals(840.0, walk.distanceMeters, 60.0)
    }

    @Test
    fun aSteadyJogUnderPoorGpsKeepsItsDistance() {
        // Two minutes at 2 m/s, a fix a second, the phone sure only to 23 m.
        val jog = recorded(*(0..120).map { north(it * 2.0, it.toLong(), accuracy = 23f) }.toTypedArray()).route
        assertEquals(240.0, jog.distanceMeters, 25.0)
    }

    @Test
    fun aWalkUnderPoorGpsKeepsItsDistance() {
        // Ten minutes at 1.4 m/s, a fix a second, the phone sure only to 15 m.
        val walk = recorded(*(0..600).map { north(it * 1.4, it.toLong(), accuracy = 15f) }.toTypedArray()).route
        assertEquals(840.0, walk.distanceMeters, 16.0)
    }

    @Test
    fun aLongGapWithoutAnyFixAddsNoDistance() {
        // Four minutes without a fix, 150 m on: a stop indoors, not a run through a tunnel.
        val gap = recorded(north(0.0, 0), north(30.0, 10), north(180.0, 250), north(210.0, 260)).route
        assertEquals(60.0, gap.distanceMeters, 1.0)
        // A minute through an underpass still counts.
        val underpass = recorded(north(0.0, 0), north(30.0, 10), north(180.0, 70)).route
        assertEquals(180.0, underpass.distanceMeters, 1.0)
    }

    @Test
    fun aFastRideUnderPoorGpsIsNotMistakenForJumps() {
        // A minute at 12 m/s, a fix a second, the phone sure only to 25 m.
        val ride = recorded(*(0..60).map { north(it * 12.0, it.toLong(), accuracy = 25f) }.toTypedArray()).route
        assertEquals(1, ride.stretches.size)
        assertEquals(720.0, ride.distanceMeters, 30.0)
    }

    @Test
    fun aLongRoadRideUnderPoorGpsKeepsItsDistance() {
        // Ten minutes at 8 m/s, a fix a second, the phone sure only to 25 m.
        val ride = recorded(*(0..600).map { north(it * 8.0, it.toLong(), accuracy = 25f) }.toTypedArray()).route
        assertEquals(1, ride.stretches.size)
        assertEquals(4800.0, ride.distanceMeters, 96.0)
    }

    @Test
    fun aSpikeOfTwoFixesIsDropped() {
        // A phone lying still reports 0, 55, 55, 0, 0 m a second apart.
        val still = recorded(north(0.0, 0), north(55.0, 1), north(55.0, 2), north(0.0, 3), north(0.0, 4)).route
        assertEquals(0.0, still.distanceMeters, 0.0)
        assertEquals(1, still.points.size)
    }

    @Test
    fun aSlowClimbKeepsItsDistance() {
        val climb = recorded(*(0..100).map { north(it * 0.6, it.toLong()) }.toTypedArray()).route
        // Every step of it is moving, from the start to the last point kept.
        val lastSeconds = climb.points.last().secondsIn
        assertTrue(lastSeconds >= 85)
        assertEquals(lastSeconds * 0.6, climb.distanceMeters, 3.0)
    }

    @Test
    fun aWrongFixAfterAStopIsStillAJump() {
        // 85 s standing, then one fix 1 km off, then the true fixes walking on.
        val stand = (1..85).map { north(30.0 + (it % 2), 10L + it) }
        val route = recorded(north(0.0, 0), north(30.0, 10), *stand.toTypedArray(), north(1030.0, 96), north(40.0, 97), north(50.0, 98)).route
        // The outlier is refused; the slow step out of the stop adds nothing, the 10 m after it do.
        assertEquals(40.0, route.distanceMeters, 2.0)
        assertTrue(route.points.none { it.latitude > 48.78 })
    }

    @Test
    fun aMultipathFixAtACrossingIsDropped() {
        // Walk 100 m, wait 30 s, one fix 150 m off, walk on 100 m.
        val walk = (0..20).map { north(it * 5.0, it * 4L) }
        val wait = (1..30).map { north(100.0, 80L + it) }
        val on = (1..20).map { north(100.0 + it * 5.0, 111L + it * 4) }
        val route = recorded(*(walk + wait).toTypedArray(), north(250.0, 111, accuracy = 15f), *on.toTypedArray()).route
        assertEquals(1, route.stretches.size)
        assertEquals(195.0, route.distanceMeters, 6.0)
    }

    @Test
    fun aResumedFixBeforeTheLastPointIsNotKept() {
        val resumed = recorded(north(0.0, 0), north(30.0, 10)).pausing(at(12)).resuming(at(14)).taking(north(40.0, 5))
        assertEquals(listOf(0L, 10L), resumed.route.points.map { it.secondsIn })
    }

    @Test
    fun wanderingWithinTheFixesAccuracyIsNotMovement() {
        // Standing still with a phone sure only to 12 m: fixes jump 6 to 10 m each second.
        val wander = (1..30).map { north(if (it % 2 == 0) 0.0 else 6.0 + it % 5, it.toLong(), accuracy = 12f) }
        val standing = recorded(north(0.0, 0, accuracy = 12f), *wander.toTypedArray()).route
        assertEquals(0.0, standing.distanceMeters, 0.0)
    }

    @Test
    fun theFirstFixAfterAResumeBeginsTheNewStretchWhereverItIs() {
        val resumed = recorded(north(0.0, 0), north(100.0, 30)).pausing(at(31)).resuming(at(32)).taking(north(101.0, 33))
        assertEquals(listOf(listOf(0L, 30L), listOf(33L)), resumed.route.stretches.map { stretch -> stretch.map { it.secondsIn } })
    }

    @Test
    fun nothingIsMeasuredAcrossAPause() {
        val beforePause = recorded(north(0.0, 0), north(300.0, 90))
        val paused = beforePause.pausing(at(90))
        // Fixes while paused are not kept; after the resume the first point starts a new stretch.
        val resumed = paused.taking(north(400.0, 120)).resuming(at(600)).taking(north(2000.0, 600)).taking(north(2300.0, 690))
        assertEquals(2, resumed.route.stretches.size)
        assertEquals(600.0, resumed.route.distanceMeters, 2.0)
        assertEquals(180L, resumed.runSeconds(at(690)))
    }

    @Test
    fun unsureAndImpossibleFixesAreNotKept() {
        val recording = recorded(
            north(0.0, 0),
            north(50.0, 10, accuracy = 40f),
            // 2 km in 10 s is a GPS jump, not a sprint.
            north(2000.0, 20),
            north(30.0, 30),
        )
        assertEquals(listOf(0L, 30L), recording.route.points.map { it.secondsIn })
    }

    @Test
    fun aWrongFirstFixDoesNotHoldTheRecordingHostage() {
        // The first fix is where the phone last was, 9 km away; every true fix after it looks like a jump.
        val recording = recorded(north(9000.0, 0), north(0.0, 2), north(10.0, 4), north(20.0, 6), north(30.0, 8), north(40.0, 10))
        // After three jumps in a row the route starts again from the true fixes, without the stale one.
        assertEquals(listOf(6L, 8L, 10L), recording.route.points.map { it.secondsIn })
        assertEquals(20.0, recording.route.distanceMeters, 1.0)

        // One wrong fix in the middle of a run is just dropped.
        val run = recorded(north(0.0, 0), north(10.0, 3), north(5000.0, 6), north(20.0, 9), north(30.0, 12))
        assertEquals(listOf(0L, 3L, 9L, 12L), run.route.points.map { it.secondsIn })
        assertEquals(1, run.route.stretches.size)
    }

    @Test
    fun aRouteTooShortToMeasureHasASpeedButNoPace() {
        val route = recorded(north(0.0, 0), north(20.0, 8)).route
        assertNull(route.secondsPerKilometer(seconds = 8))
        assertEquals(9.0, route.kilometersPerHour(seconds = 8), 0.1)
        // Nothing covered, or no time yet, is standing still.
        assertTrue(Route.Empty.isEmpty)
        assertEquals(0.0, Route.Empty.kilometersPerHour(seconds = 100), 0.0)
        assertEquals(0.0, route.kilometersPerHour(seconds = 0), 0.0)
    }

    @Test
    fun theSpeedNowFollowsTheLastSecondsAndStandingStillReadsZero() {
        // A minute at 2 m/s, then a sprint of ten seconds at 6 m/s.
        val jog = (0..60).map { north(it * 2.0, it.toLong()) }
        val sprint = (1..10).map { north(120.0 + it * 6.0, 60L + it) }
        assertEquals(7.2, recorded(*jog.toTypedArray()).route.kilometersPerHourAt(60), 0.4)
        val route = recorded(*(jog + sprint).toTypedArray()).route
        // The step that led into the ten seconds is still in them, so the sprint reads a little under its 21.6 km/h.
        assertEquals(20.0, route.kilometersPerHourAt(70), 2.0)
        // Twenty seconds without a point: standing, or no GPS.
        assertEquals(0.0, route.kilometersPerHourAt(90), 0.0)
        assertEquals(0.0, Route.Empty.kilometersPerHourAt(5), 0.0)
    }

    @Test
    fun theSplitsAreWholeKilometresAndWhatWasLeft() {
        // A kilometre in 400 s, one in 300 s, and 400 m more at that speed. Finished a minute later, standing.
        val slow = (0..100).map { north(it * 10.0, it * 4L) }
        val fast = (1..140).map { north(1000.0 + it * 10.0, 400L + it * 3L) }
        val splits = recorded(*(slow + fast).toTypedArray()).finished(at(880)).splits(1_000.0)

        assertEquals(listOf(1000.0, 1000.0, 400.0), splits.map { Math.round(it.meters / 10) * 10.0 })
        assertEquals(400.0, splits[0].seconds, 3.0)
        assertEquals(300.0, splits[1].seconds, 3.0)
        // The minute standing at the end belongs to no kilometre, so the last one is as fast as it was run.
        assertEquals(300.0, splits[2].secondsPerKilometer, 6.0)

        assertEquals(300.0, splits.fastest(1, 1_000.0)!!, 3.0)
        assertEquals(700.0, splits.fastest(2, 1_000.0)!!, 4.0)
        // Only whole kilometres make a best: there are not three of them.
        assertNull(splits.fastest(3, 1_000.0))
    }

    @Test
    fun aPauseCostsASplitNothingAndAShortRestIsNoSplit() {
        val before = (0..50).map { north(it * 10.0, it * 3L) }
        // Paused at 500 m for ten minutes, then on for 520 m from the same place.
        val paused = recorded(*before.toTypedArray()).pausing(at(150)).resuming(at(750))
        val after = (0..52).map { north(500.0 + it * 10.0, 750L + it * 3L) }
        val splits = after.fold(paused) { recording, fix -> recording.taking(fix) }.finished(at(906)).splits(1_000.0)

        // Twenty metres over the kilometre are too few to say how fast they were.
        assertEquals(1, splits.size)
        assertEquals(300.0, splits.single().seconds, 4.0)
        assertTrue(Route.Empty.splits(1_000.0).isEmpty())
    }

    @Test
    fun theSpeedBarsShowAStopAsAGapAndAddUpToTheDistance() {
        // Two minutes at 2 m/s, a minute standing with the GPS wandering, two minutes at 3 m/s.
        val slow = (0..120).map { north(it * 2.0, it.toLong()) }
        val wait = (1..60).map { north(240.0 + it % 3, 120L + it) }
        val fast = (1..120).map { north(240.0 + it * 3.0, 180L + it) }
        val route = recorded(*(slow + wait + fast).toTypedArray()).route
        val bars = requireNotNull(route.speedBars())
        assertEquals(10L, bars.sliceSeconds)
        assertEquals(30, bars.kilometersPerHour.size)
        assertEquals(7.2, bars.kilometersPerHour[5], 1.0)
        assertEquals(0.0, bars.kilometersPerHour[15], 0.5)
        assertEquals(10.8, bars.kilometersPerHour[25], 1.0)
        assertEquals(route.distanceMeters, bars.kilometersPerHour.sum() / 3.6 * bars.sliceSeconds, 1.0)

        // A longer route takes longer slices rather than more bars, and a pause is not in them.
        val long = (0..600).map { north(it * 2.0, it.toLong()) }
        val paused = recorded(*long.toTypedArray()).pausing(at(600)).resuming(at(900)).let { resumed ->
            (0..600).fold(resumed) { recording, step -> recording.taking(north(1200.0 + step * 2.0, 900L + step)) }
        }.route
        val longBars = requireNotNull(paused.speedBars())
        assertEquals(60L, longBars.sliceSeconds)
        assertEquals(20, longBars.kilometersPerHour.size)
        assertTrue(longBars.kilometersPerHour.all { it in 6.0..8.5 })

        // A few seconds are no chart yet.
        val begun = recorded(north(0.0, 0), north(20.0, 8)).route
        assertNull(begun.speedBars())

        // A recording under way gives its clock: the time since its last point stands at the end as gaps.
        val sitting = requireNotNull(begun.speedBars(seconds = 65))
        assertEquals(7, sitting.kilometersPerHour.size)
        assertEquals(7.2, sitting.kilometersPerHour.first(), 0.1)
        assertTrue(sitting.kilometersPerHour.drop(1).all { it == 0.0 })
        // Before any fix the clock alone makes the bars, all of them gaps.
        assertNull(Route.Empty.speedBars(seconds = 8))
        assertEquals(listOf(0.0, 0.0, 0.0), requireNotNull(Route.Empty.speedBars(seconds = 25)).kilometersPerHour)
    }

    private companion object {
        val Origin = RoutePoint.of(48.7758, 9.1829, 0)
        const val MetersPerDegreeLatitude = 111_195.0
    }
}
