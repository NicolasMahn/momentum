package de.nicolasmahn.momentum.feature.mo

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import de.nicolasmahn.momentum.core.ui.theme.MoIceShine
import de.nicolasmahn.momentum.core.ui.theme.MoSlateGloss
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.feature.mo.acts.bodyKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * What only a living Mo has and no picture of him: a fire that burns on whatever he is up to, and somebody who can tap him.
 * An act says what he does and knows nothing of this. What he feels is laid over the pose it gives him, so he can be tapped
 * in every act there is, and goes on with it a moment later.
 */

/** Where a finger met him. */
internal enum class MoSpotTouched { Belly, LeftEye, RightEye, Flame, Feet, Beside }

/** How he takes being tapped, which is a matter of how he is at that moment. */
internal enum class MoManner {
    /** Awake and well: it tickles. */
    Ticklish,

    /** He dies down: somebody is there, and for a moment he burns up. */
    Low,
    Angry,
    Asleep,
    Cold,
    Husk,

    /** Inside the ice nothing moves. One can only knock. */
    Frozen,
}

/** A Mo on the screen, from when he appears until he is gone. [seed] sets him apart from every other time he was there. */
internal class MoLife(val seed: Int) {
    /** How long his fire has been burning, in seconds of its own. It burns on when he turns to something else. */
    var burnt = 0f
        private set

    /** How far his fire is up, from 0 to 1, because of a finger. */
    var heat = 0f
        private set
    private var fuel = 0f

    private val squash = Spring(rounds = 3.1f, damping = 0.28f)
    private val tilt = Spring(rounds = 2.1f, damping = 0.3f)
    private val sway = Spring(rounds = 1.5f, damping = 0.26f)

    /** How far his tall flame is pressed down, as a share of its length. */
    private val pressed = Spring(rounds = 2.3f, damping = 0.24f)

    /** How hard he shakes with laughter or anger, and how far into it he is. */
    private var shakes = 0f
    private var shaken = 0f

    private val face = MoFeltFace()
    private var taps = 0
    private var inARow = 0
    private var sinceTap = Float.MAX_VALUE
    private val sparks = mutableListOf<Spark>()

    /** Lets [seconds] go by, in which his fire burns at [pace]. */
    fun pass(seconds: Float, pace: Float) {
        burnt += seconds * pace * (1f + 0.5f * heat)
        sinceTap += seconds
        if (sinceTap > FORGETS) inARow = 0
        fuel *= exp(-seconds / 0.55f)
        heat += (fuel - heat) * (1f - exp(-seconds / 0.06f))
        shakes *= exp(-seconds / 0.4f)
        shaken += seconds
        for (spring in listOf(squash, tilt, sway, pressed)) spring.pass(seconds)
        face.pass(seconds)
        sparks.forEach { it.pass(seconds) }
        sparks.removeAll { it.isGone }
    }

    /**
     * Somebody taps [spot] of him, which is [at] on him as he stands upright. His design space has it where [placed] puts it,
     * for he may lean or lie in bed.
     */
    fun tap(spot: MoSpotTouched, manner: MoManner, at: Offset, kind: MoBodyKind, placed: (Offset) -> Offset = { it }) {
        val luck = chance(seed, 90, ++taps)
        if (spot == MoSpotTouched.Beside) {
            if (manner == MoManner.Ticklish || manner == MoManner.Low || manner == MoManner.Angry) face.show(MoFelt.LooksThere, at)
            return
        }
        sinceTap = 0f
        inARow++
        // He gives way to the finger, so he leans to the side it did not come from.
        val away = (-(at.x - CENTRE) / 80f).coerceIn(-1f, 1f)
        val soft = when (manner) {
            MoManner.Ticklish, MoManner.Angry -> 1f
            MoManner.Low, MoManner.Asleep -> 0.75f
            MoManner.Cold -> 0.45f
            MoManner.Husk, MoManner.Frozen -> 0f
        }
        if (spot == MoSpotTouched.Flame) {
            pressed.push(0.34f * soft)
            sway.push(34f * soft * if (abs(away) < 0.1f) luck else away)
            squash.push(-0.05f * soft)
        } else {
            // One who is cross rears up at it.
            squash.push((if (manner == MoManner.Angry) 0.1f else -0.115f) * soft)
            tilt.push(4.5f * soft * away)
            sway.push(24f * soft * away)
        }
        fuel = min(fuel + if (manner == MoManner.Asleep) 0.5f else 0.8f, 1.2f)
        face.show(felt(spot, manner, luck), at)
        shakes = when (manner) {
            MoManner.Ticklish -> if (spot == MoSpotTouched.Belly || spot == MoSpotTouched.Feet) min(shakes + 0.55f, 1.3f) else shakes
            MoManner.Angry -> 1.4f
            MoManner.Husk, MoManner.Frozen -> 1f
            else -> shakes
        }
        throwSparks(manner, at, flamesOf(kind).first().low, placed)
    }

    private fun felt(spot: MoSpotTouched, manner: MoManner, luck: Float): MoFelt? = when (manner) {
        MoManner.Ticklish -> when {
            inARow >= TOO_MANY -> MoFelt.Dizzy
            spot == MoSpotTouched.LeftEye -> MoFelt.LeftEyeHit
            spot == MoSpotTouched.RightEye -> MoFelt.RightEyeHit
            spot == MoSpotTouched.Flame -> MoFelt.LooksUp
            // The first one he does not see coming.
            inARow == 1 && luck > -0.2f -> MoFelt.Startled
            else -> MoFelt.Giggles
        }
        MoManner.Low -> MoFelt.Hopes
        MoManner.Angry -> MoFelt.Snaps
        MoManner.Asleep -> if (spot == MoSpotTouched.LeftEye || spot != MoSpotTouched.RightEye && luck < 0f) MoFelt.LeftEyePeeks else MoFelt.RightEyePeeks
        MoManner.Cold -> MoFelt.Pleads
        MoManner.Husk, MoManner.Frozen -> null
    }

    private fun throwSparks(manner: MoManner, finger: Offset, body: MoBall, placed: (Offset) -> Offset) {
        val kind = when (manner) {
            MoManner.Ticklish, MoManner.Angry, MoManner.Low -> SparkKind.Flame
            MoManner.Husk -> SparkKind.Ash
            MoManner.Frozen -> SparkKind.Ice
            MoManner.Asleep, MoManner.Cold -> return
        }
        val many = if (manner == MoManner.Angry) 7 else if (manner == MoManner.Low) 2 else 5
        val middle = Offset(CENTRE, FEET - body.z)
        // They leap off his edge, most of them on the side of the finger. Across his face they would be crumbs.
        val side = ((finger.x - CENTRE) / body.r).coerceIn(-1f, 1f)
        repeat(many) { number ->
            fun luck(salt: Int) = chance(seed, 100 + 10 * number + salt, taps)
            val round = PI.toFloat() * (0.5f - 0.2f * side + 0.46f * ((number + 0.5f + 0.3f * luck(0)) / many * 2f - 1f))
            val way = Offset(cos(round), -sin(round))
            val from = if (kind == SparkKind.Flame) middle + way * (0.86f * body.r) else finger
            sparks += Spark(kind, placed(from), way * (290f + 90f * luck(1)), size = 11f + 3.5f * luck(2), life = 0.7f + 0.18f * luck(3))
        }
        while (sparks.size > MOST_SPARKS) sparks.removeAt(0)
    }

    /** What is left of [pose] while he feels something. */
    fun felt(pose: MoPose): MoPose {
        val laughs = shakes * sin(TAU * 7.2f * shaken)
        return face.on(pose, laughing = min(shakes, 1f)).copy(
            squash = pose.squash + squash.at + 0.02f * laughs,
            tilt = pose.tilt + tilt.at,
            sway = pose.sway + sway.at,
            shake = pose.shake + 1.3f * laughs,
        )
    }

    /** And how his fire burns then. It has gone up when nothing more is felt than the warmth of a finger. */
    fun felt(temper: MoTemper): MoTemper = if (temper.swing == 0f) temper else temper.copy(
        tall = temper.tall * (1f + 0.13f * heat) * (1f - pressed.at),
        lick = temper.lick * (1f + 0.2f * heat),
        // One who dies down lifts his flame for a moment, and it sinks again.
        hang = temper.hang * (1f - 0.5f * heat.coerceAtMost(1f)),
        flutter = max(temper.flutter, 0.4f * heat),
        bright = min(temper.bright + 0.2f * heat, 1f),
    )

    /** How far a thing that cannot give way is shaken by a knock, in his design units. */
    val knock: Float get() = 2.2f * shakes * sin(TAU * 11f * shaken)

    /** How far the light of a knock has come across the ice, or null when there is none. */
    val glint: Float? get() = (sinceTap / 0.55f).takeIf { it < 1f }

    /** The little flames that leap off him. They come from his sides and his back, so all of him stands before them. */
    fun DrawScope.flamesOff(palette: MoPalette) = sparks(palette) { it == SparkKind.Flame }

    /** What a knock breaks off him, or off the ice around him. */
    fun DrawScope.crumbs() = sparks(MoPalettes.Ash) { it != SparkKind.Flame }

    private inline fun DrawScope.sparks(palette: MoPalette, of: (SparkKind) -> Boolean) = sparks.forEach { spark ->
        if (!of(spark.kind)) return@forEach
        val left = 1f - spark.age / spark.life
        val size = spark.size * ease(spark.age / 0.06f) * min(1f, 1.8f * left)
        when (spark.kind) {
            SparkKind.Flame -> flameTongue(spark.at + Offset(0f, size), size, palette.outer, palette.belly)
            SparkKind.Ash -> oval(spark.at, 0.42f * size, 0.36f * size, MoSlateGloss)
            SparkKind.Ice -> sparkle(spark.at, size, 1f, MoIceShine)
        }
    }

    private enum class SparkKind { Flame, Ash, Ice }

    private class Spark(val kind: SparkKind, var at: Offset, var way: Offset, val size: Float, val life: Float) {
        var age = 0f
            private set
        val isGone get() = age >= life

        fun pass(seconds: Float) {
            age += seconds
            // Fire rises, and what is burnt out or frozen falls.
            val pull = if (kind == SparkKind.Flame) -130f else 520f
            way = way * exp(-2.6f * seconds) + Offset(0f, pull * seconds)
            at += way * seconds
        }
    }

    private companion object {
        const val TAU = 2f * PI.toFloat()

        /** After so many seconds a tap is no longer one of a row. */
        const val FORGETS = 1.6f

        /** So many in a row are too many. */
        const val TOO_MANY = 7
        const val MOST_SPARKS = 24
    }
}

/** Something that gives way and swings back: so many [rounds] a second, and with less each time by its [damping]. */
private class Spring(rounds: Float, private val damping: Float) {
    private val fast = 2f * PI.toFloat() * rounds
    var at = 0f
        private set
    private var speed = 0f

    /** Pushes it, so that from rest it would go about as [far]. A row of pushes does not add up to more than one and a half. */
    fun push(far: Float) {
        val most = 1.5f * abs(far) * fast
        speed = (speed + far * fast).coerceIn(-max(most, abs(speed)), max(most, abs(speed)))
    }

    fun pass(seconds: Float) {
        // In steps, or a frame that came late would throw it out of its course.
        var left = seconds
        while (left > 0f) {
            val step = min(left, 1f / 240f)
            speed += (-fast * fast * at - 2f * damping * fast * speed) * step
            at += speed * step
            left -= step
        }
    }
}

/** What he shows when he is tapped. Each lasts [seconds], and [then] another may follow. */
internal enum class MoFelt(val seconds: Float, val then: MoFelt? = null) {
    Giggles(0.95f),
    Startled(0.3f, then = Giggles),
    LeftEyeHit(0.75f),
    RightEyeHit(0.75f),
    LooksUp(0.85f),
    LooksThere(0.8f),
    Dizzy(1.9f),
    Hopes(1.5f),
    Snaps(0.8f),
    LeftEyePeeks(1.3f),
    RightEyePeeks(1.3f),
    Pleads(1.6f),
}

/** His face while he feels something. It goes over from what the act has him look like and back in a blink, for eyes have no way in between. */
private class MoFeltFace {
    private var now: MoFelt? = null
    private var next: MoFelt? = null
    private var isTurning = false
    private var age = 0f
    private var finger = Offset.Zero

    /** How far his eyes are open, as a share of what the face has them. */
    private var lids = 1f

    fun show(felt: MoFelt?, at: Offset) {
        if (felt == null) return
        finger = at
        if (felt == now) age = 0f
        next = felt
        isTurning = felt != now
    }

    fun pass(seconds: Float) {
        age += seconds
        now?.let {
            if (!isTurning && age > it.seconds) {
                next = it.then
                isTurning = true
            }
        }
        if (!isTurning) {
            lids = min(lids + seconds / OPENS, 1f)
            return
        }
        lids -= seconds / SHUTS
        if (lids > 0f) return
        lids = 0f
        now = next
        age = 0f
        isTurning = false
    }

    fun on(pose: MoPose, laughing: Float): MoPose {
        if (now == null && lids == 1f) return pose
        val felt = now ?: return pose.copy(leftEye = pose.leftEye.shutTo(lids), rightEye = pose.rightEye.shutTo(lids))
        val shown = felt.on(pose, finger, laughing)
        // A mouth that an act has put something on or in front of is not his to use.
        val mouth = if (pose.mouth == MoMouth.Hidden) pose.mouth else shown.mouth
        return shown.copy(leftEye = shown.leftEye.shutTo(lids), rightEye = shown.rightEye.shutTo(lids), mouth = mouth, blinks = false)
    }

    private fun MoEye.shutTo(share: Float) = if (shape == MoEyeShape.Happy || shape == MoEyeShape.Shut) this else copy(open = open * share)

    private fun MoFelt.on(pose: MoPose, finger: Offset, laughing: Float): MoPose {
        fun looks(from: MoEye = MoEye()): MoPose {
            fun gaze(x: Float) = ((finger - Offset(CENTRE + x, 290f)) / 90f).let { it / max(it.getDistance(), 1f) }
            return pose.copy(leftEye = from.copy(gaze = gaze(-40f)), rightEye = from.copy(gaze = gaze(40f)), brows = MoBrows())
        }
        return when (this) {
            MoFelt.Giggles -> pose.copy(brows = MoBrows(), mouth = MoMouth.Grin(open = 0.4f + 0.55f * laughing)).eyes(MoEye(shape = MoEyeShape.Happy))
            MoFelt.Startled -> looks(MoEye(iris = 0.56f, scale = 1.06f)).copy(brows = MoBrows(MoBrowKind.Raised, lift = 4f), mouth = MoMouth.Oh(9f))
            MoFelt.LeftEyeHit, MoFelt.RightEyeHit -> {
                val open = looks()
                val isLeft = this == MoFelt.LeftEyeHit
                open.copy(
                    leftEye = if (isLeft) MoEye(open = 0f) else open.leftEye,
                    rightEye = if (isLeft) open.rightEye else MoEye(open = 0f),
                    brows = MoBrows(MoBrowKind.Worried), mouth = MoMouth.Wavy,
                )
            }
            MoFelt.LooksUp -> pose.copy(brows = MoBrows(MoBrowKind.Raised, lift = 3f), mouth = MoMouth.Oh(8f)).eyes(MoEye(gaze = Offset(0f, -1f)))
            MoFelt.LooksThere -> looks().copy(brows = pose.brows)
            MoFelt.Dizzy -> pose.copy(brows = MoBrows(MoBrowKind.Worried), mouth = MoMouth.Wavy).eyes(MoEye(shape = MoEyeShape.Spiral))
            MoFelt.Hopes -> pose.copy(brows = MoBrows(MoBrowKind.Raised), mouth = MoMouth.Smile(13f, 11f)).eyes(MoEye(iris = 0.84f, gaze = Offset(0f, -0.25f)))
            // He stays as cross as he is. A finger on him is one thing more.
            MoFelt.Snaps -> looks(pose.leftEye.copy(shape = MoEyeShape.Round, open = 1f, lidDrop = 0f, lid = max(pose.leftEye.lid, 0.8f), iris = 0.5f)).copy(brows = MoBrows(MoBrowKind.Glaring), mouth = MoMouth.Gritted)
            MoFelt.LeftEyePeeks -> pose.copy(leftEye = MoEye(lidDrop = 0.5f), mouth = MoMouth.Flat(11f))
            MoFelt.RightEyePeeks -> pose.copy(rightEye = MoEye(lidDrop = 0.5f), mouth = MoMouth.Flat(11f))
            MoFelt.Pleads -> pose.copy(brows = MoBrows(MoBrowKind.Worried, lift = 2f), mouth = MoMouth.Smile(9f, 8f)).eyes(MoEye(iris = 0.86f))
        }
    }

    private companion object {
        /** In seconds. */
        const val SHUTS = 0.05f
        const val OPENS = 0.1f
    }
}

/** How this Mo takes being tapped while he holds himself as in [pose]. */
internal fun MoLook.mannerIn(pose: MoPose?): MoManner = when {
    frozen -> MoManner.Frozen
    pose == null -> MoManner.Husk
    state == MoState.Cold -> MoManner.Cold
    pose.isAsleep(playingScene?.act?.occasion) -> MoManner.Asleep
    angry || pose.isAngry -> MoManner.Angry
    state == MoState.Dimming -> MoManner.Low
    else -> MoManner.Ticklish
}

/** What of a Mo who holds himself as in [pose] lies at [point] of his design space, and where on him that is when he stands upright. */
internal fun MoLook.spotAt(point: Offset, pose: MoPose?): Pair<MoSpotTouched, Offset> {
    val body = MoBodies.of(state.bodyKind())
    val at = pose?.fromWorld(point, body) ?: point
    val round = flamesOf(state.bodyKind()).first()
    val eye = 1.15f * body.eyeRadius
    fun isOn(x: Float, look: MoEye?): Boolean {
        if (pose == null || look?.shape != MoEyeShape.Round) return false
        return (at - body.seen(Offset(x, body.eyeY), body.eyeRadius, pose.facing, pose.nod).at).getDistance() < eye
    }
    val aside = abs(at.x - CENTRE)
    return when {
        isOn(body.leftEyeX, pose?.leftEye) -> MoSpotTouched.LeftEye
        isOn(body.rightEyeX, pose?.rightEye) -> MoSpotTouched.RightEye
        at.y > FEET + FINGER || at.y < body.top - FINGER -> MoSpotTouched.Beside
        at.y > body.bottom -> if (aside < round.low.r) MoSpotTouched.Feet else MoSpotTouched.Beside
        at.y > FEET - round.high.z - 0.5f * round.high.r -> if (aside < round.halfWidthAt(FEET - at.y) + FINGER) MoSpotTouched.Belly else MoSpotTouched.Beside
        aside < round.high.r + FINGER -> MoSpotTouched.Flame
        else -> MoSpotTouched.Beside
    } to at
}

/** So far beside him a finger still means him, for it covers what it points at. */
private const val FINGER = 20f
