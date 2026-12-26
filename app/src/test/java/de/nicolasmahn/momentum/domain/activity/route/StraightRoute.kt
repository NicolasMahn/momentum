package de.nicolasmahn.momentum.domain.activity.route

import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** A route straight north at one steady speed, with a point every ten metres. */
internal fun straightRoute(kilometers: Double, secondsPerKilometer: Long): Route {
    val steps = (kilometers * 100).roundToInt().coerceAtLeast(1)
    val points = (0..steps).map { step ->
        val done = kilometers * step / steps
        RoutePoint.of(48.0 + done / KilometersPerDegree, 9.0, (done * secondsPerKilometer).roundToLong())
    }
    return Route(listOf(points), seconds = (kilometers * secondsPerKilometer).roundToLong())
}

private const val KilometersPerDegree = 111.1950802
