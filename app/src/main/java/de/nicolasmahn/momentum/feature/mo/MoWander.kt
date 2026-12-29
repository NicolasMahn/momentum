package de.nicolasmahn.momentum.feature.mo

import de.nicolasmahn.momentum.domain.mo.moHash
import kotlin.math.floor

/*
 * Chance that can be asked again. What is alive in him never comes round, and still every moment of it follows from a [seed]
 * and the time, so a picture of him can be drawn twice and a test can look at any second of his life.
 */

/** Something between -1 and 1 that is another for every [seed], [salt] and [count], and always the same for the same three. */
internal fun chance(seed: Int, salt: Int, count: Int): Float = moHash((seed * 1_000_003L + salt) * 1_000_003L + count).mod(2001) / 1000f - 1f

/**
 * A number that wanders for ever, softly and without a rhythm, and passes a new place each time [at] grows by one. It stays
 * between about -1 and 1. At 0 and before it is 0: everything of his begins in his resting pose, whatever comes of it later.
 */
internal fun wander(seed: Int, salt: Int, at: Float): Float {
    if (at <= 0f) return 0f
    val place = floor(at).toInt()
    val u = at - place
    fun mark(number: Int) = if (number <= 0) 0f else chance(seed, salt, number)
    val before = mark(place - 1)
    val from = mark(place)
    val to = mark(place + 1)
    val after = mark(place + 2)
    // Through every mark without stopping at one, or he would halt in time with them.
    return from + 0.5f * u * (to - before + u * (2f * before - 5f * from + 4f * to - after + u * (3f * (from - to) + after - before)))
}
