package de.nicolasmahn.momentum.feature.mo

import de.nicolasmahn.momentum.domain.mo.MoOccasion
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min

/*
 * How his fire burns, which is how he feels. An act says that already with his face and his colours, so the fire is read from
 * the pose, in one place, and goes over from one mood to the next.
 */

/** How his fire burns: a mood in a handful of numbers, 1 being an ordinary day. [MoTempers] names the ones he has. */
internal data class MoTemper(
    /**
     * How fast. His fire is a function of time, so another pace is not a faster fire but another moment of it. An act therefore
     * keeps one, the mean of all its moods, and what has to change within an act is a [flutter].
     */
    val pace: Float = 1f,
    /** How high his tall flame stands, as a share of its length at rest. */
    val tall: Float = 1f,
    /** How far his tall flame moves by itself, to either side and up and down. At 0 its tip stands still, for something balanced on it. */
    val swing: Float = 1f,
    /** How many small flames stand round him, up to [MoFlames.PLACES]. A part of one is a small one. */
    val tongues: Float = MoFlames.PLACES.toFloat(),
    /** How high the small flames grow. */
    val lick: Float = 1f,
    /** How far the end of his tall flame hangs over: at 1 it is a short hook to the right, and at -1 to the left. */
    val hang: Float = 0f,
    /** How far his tall flame lies over from its root, limp: at 1 all of it on his right side, and at -1 on his left. */
    val flop: Float = 0f,
    /** How bright the light deep in his belly is, from 0 to 1. */
    val bright: Float = 1f,
    /** How much his flames tremble, from 0 to 1. */
    val flutter: Float = 0f,
    /** How thick his flames stay on the way to their tips. */
    val plump: Float = 1f,
)

internal object MoTempers {
    val Calm = MoTemper()

    /** An ordinary day with small flames that stay low and on him, where they would grow into what is beside him. */
    val Tame = MoTemper(lick = 0.52f)

    /** At his best: he stands tall and full, and takes his time. */
    val Proud = MoTemper(pace = 1.05f, tall = 1.06f, lick = 1.1f, plump = 1.2f)

    /** Joy: everything in him leaps. */
    val Merry = MoTemper(pace = 1.3f, tall = 1.04f, swing = 1.1f, lick = 1.15f)

    /** Cross, and still holding it in. */
    val Cross = MoTemper(pace = 1.3f, swing = 0.8f, lick = 1.1f, bright = 0.95f, flutter = 0.3f)

    /** Anger: fast and wild, with no time to swing. */
    val Raging = MoTemper(pace = 1.9f, tall = 1.03f, swing = 0.75f, lick = 1.25f, bright = 0.9f, flutter = 0.8f)

    /** Fear: he makes himself small and trembles. */
    val Shy = MoTemper(pace = 1.4f, tall = 0.78f, swing = 0.4f, tongues = 5f, lick = 0.6f, bright = 0.7f, flutter = 1f)

    /** Unwell: slow, limp and swaying like a ship. */
    val Queasy = MoTemper(pace = 0.6f, tall = 0.92f, swing = 1.2f, tongues = 5f, lick = 0.65f, hang = 0.3f, bright = 0.6f)

    /** Down: he burns, but nothing in him wants to. */
    val Glum = MoTemper(pace = 0.75f, tall = 0.93f, swing = 0.7f, tongues = 6f, lick = 0.75f, hang = 0.12f, bright = 0.85f)

    /** Nearly asleep. */
    val Drowsy = MoTemper(pace = 0.65f, tall = 0.84f, swing = 0.6f, tongues = 5f, lick = 0.65f, hang = 0.18f, bright = 0.9f, plump = 1.3f)

    /** Asleep: low, round and slow, a fire that somebody has banked for the night. */
    val Asleep = MoTemper(pace = 0.45f, tall = 0.72f, swing = 0.5f, tongues = 3f, lick = 0.42f, hang = 0.25f, bright = 0.8f, plump = 1.35f)

    /** Dying down: his tall flame hangs over and hardly moves, and the small ones do not get far. */
    val Tired = Calm.dyingDown()

    /** Out: what is left of him has the shape of a flame and stands still. */
    val Out = MoTemper(pace = 0f, swing = 0f, tongues = 0f, hang = 1f)
}

/** What is left of this mood in a Mo who dies down. */
private fun MoTemper.dyingDown(): MoTemper = copy(
    // His tip needs its full length to hang clear of him.
    pace = 0.55f * pace, tall = 1f, swing = 0.35f * min(swing, 1f), tongues = min(tongues, 2f), lick = 0.8f * lick, hang = 1f - abs(flop),
    bright = 0.75f * bright, flutter = 0.5f * flutter, plump = min(plump, 1f),
)

/**
 * This temper with his tall flame flopped over, all the way at a [far] of 1, to the right at a [side] of 1 and to the left at -1.
 * The small flames are out of its way before it comes down on them.
 */
internal fun MoTemper.flopped(far: Float, side: Float = 1f): MoTemper {
    val over = far.coerceIn(0f, 1f)
    return copy(
        flop = side * over, hang = mix(hang, 0f, over), tall = mix(tall, 1f, over), plump = mix(plump, 1f, over),
        tongues = mix(tongues, 0f, ease(over / 0.6f)), swing = mix(swing, 0.4f, over),
    )
}

/** This temper with his tip standing still, for an act that puts something on it from outside, where nothing can follow it. */
internal fun MoTemper.balancing(): MoTemper = copy(swing = 0f, flutter = 0f)

/**
 * How he burns in [pose]. An act that wants another fire than his face says names a [MoPose.temper], and nothing else decides
 * it. [occasion] is the act's, and [atHisBest] is a Mo who blazes.
 */
internal fun temperOf(kind: MoBodyKind, pose: MoPose, occasion: MoOccasion? = null, atHisBest: Boolean = false): MoTemper {
    if (kind == MoBodyKind.Droplet || kind == MoBodyKind.Husk) return MoTempers.Out
    val mood = pose.temper ?: strongMood(pose, occasion)
    return when {
        kind == MoBodyKind.Low -> (mood ?: MoTempers.Calm).dyingDown()
        mood != null -> mood
        pose.brows.kind == MoBrowKind.Worried && pose.mouth.isDown -> MoTempers.Glum
        atHisBest || occasion == MoOccasion.Proud -> MoTempers.Proud
        else -> MoTempers.Calm
    }
}

/** A mood that shows in any fire, also in one that dies down. The first that fits is his. */
private fun strongMood(pose: MoPose, occasion: MoOccasion?): MoTemper? = when {
    pose.palette == MoPalettes.Rage || pose.brows.kind == MoBrowKind.Glaring -> MoTempers.Raging
    pose.palette == MoPalettes.Queasy || pose.bothEyes { it.shape == MoEyeShape.Spiral || it.shape == MoEyeShape.Cross } -> MoTempers.Queasy
    // Eyes he presses shut in anger are not asleep.
    pose.brows.kind == MoBrowKind.Angry -> MoTempers.Cross
    pose.bothEyes { it.isAsleep } -> MoTempers.Asleep.takeIf { occasion in Nights } ?: MoTempers.Drowsy
    pose.palette == MoPalettes.Pale || pose.bothEyes { it.isStartled } -> MoTempers.Shy
    pose.bothEyes { it.isAsleep || it.lidDrop >= HEAVY_LID } -> MoTempers.Drowsy
    pose.palette == MoPalettes.Golden -> MoTempers.Proud
    pose.bothEyes { it.isBeaming } || pose.mouth == MoMouth.Beam || (pose.mouth as? MoMouth.Grin)?.let { it.open > 0.5f } == true -> MoTempers.Merry
    occasion == MoOccasion.Sickly -> MoTempers.Queasy
    occasion == MoOccasion.Sleepy -> MoTempers.Drowsy
    else -> null
}

/** Whether he sleeps in an act for this [occasion], if only with one eye. */
internal fun MoPose.isHalfAsleep(occasion: MoOccasion?): Boolean = occasion in Nights && (leftEye.isAsleep || rightEye.isAsleep)

/** Whether he is cross, or worse. */
internal val MoPose.isAngry: Boolean get() = palette == MoPalettes.Rage || brows.kind == MoBrowKind.Glaring || brows.kind == MoBrowKind.Angry

private inline fun MoPose.bothEyes(are: (MoEye) -> Boolean): Boolean = are(leftEye) && are(rightEye)

internal val MoEye.isAsleep get() = shape == MoEyeShape.Shut || shape == MoEyeShape.Round && open < 0.15f
private val MoEye.isStartled get() = shape == MoEyeShape.Round && iris < 0.58f
private val MoEye.isBeaming get() = shape == MoEyeShape.Happy || shape == MoEyeShape.Star || shape == MoEyeShape.Heart
private val MoMouth.isDown get() = this is MoMouth.Frown || this == MoMouth.Wavy || this == MoMouth.Pout

/** When shut eyes are sleep. By day they are a moment he enjoys. */
private val Nights = setOf(MoOccasion.Sleepy, MoOccasion.Morning, MoOccasion.Lazy)

private const val HEAVY_LID = 0.42f

/**
 * How he burns all through an act. His face may change from one frame to the next, and a fire never does: it goes over within
 * half a second. So [moodAt] is asked a few times a second and a soft curve runs through the answers. That keeps his fire a
 * function of the time alone, as everything about him is.
 */
internal class MoTemperCourse(private val moodAt: (Float) -> MoTemper) {
    private val pace by lazy { List(PACE_ASKED) { moodAt(it * PACE_EVERY).pace }.average().toFloat() }

    /** The answers around the moment that was drawn last, for the next one mostly needs the same. */
    private var asked = Asked(-1, emptyList())

    fun at(t: Float): MoTemper {
        val steps = t / EVERY
        val step = floor(steps).toInt()
        val moods = asked.takeIf { it.step == step }
            ?: Asked(step, List(4) { moodAt(((step - 1 + it) * EVERY).coerceAtLeast(0f)) }).also { asked = it }
        val u = steps - step
        val left = 1f - u
        return blended(
            moods.answers,
            floatArrayOf(left * left * left / 6f, (3f * u * u * u - 6f * u * u + 4f) / 6f, (3f * left * left * left - 6f * left * left + 4f) / 6f, u * u * u / 6f),
        ).copy(pace = pace)
    }

    private class Asked(val step: Int, val answers: List<MoTemper>)

    private companion object {
        /** In seconds. A change takes two of them. */
        const val EVERY = 0.25f

        /** Long enough for the longest acts. */
        const val PACE_ASKED = 24
        const val PACE_EVERY = 0.7f
    }
}

private fun blended(moods: List<MoTemper>, shares: FloatArray): MoTemper {
    if (moods.all { it == moods[0] }) return moods[0]
    fun of(number: (MoTemper) -> Float): Float {
        var sum = 0f
        for (index in moods.indices) sum += shares[index] * number(moods[index])
        return sum
    }
    return MoTemper(
        tall = of(MoTemper::tall), swing = of(MoTemper::swing), tongues = of(MoTemper::tongues), lick = of(MoTemper::lick), hang = of(MoTemper::hang), flop = of(MoTemper::flop),
        bright = of(MoTemper::bright), flutter = of(MoTemper::flutter), plump = of(MoTemper::plump),
    )
}
