package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropMoon
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropSnow
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoRageBelly
import de.nicolasmahn.momentum.core.ui.theme.MoRageMiddle
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoEyeShape
import de.nicolasmahn.momentum.feature.mo.MoHold
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPalettes
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.angerMark
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.fading
import de.nicolasmahn.momentum.feature.mo.flameTongue
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.seen
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.smoke
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/*
 * The first acts, one for each kind of moment, written as the pattern for all the others: start
 * from moIdle, change only what the act is about, keep every motion a function of t, and draw
 * props from the rig so they follow his hands.
 */

/** Overdue: the tantrum. Red, flaring, glaring, teeth gritted, both fists shaking, feet stamping, spitting fire. */
private object Tantrum : MoAct("angry_tantrum", MoOccasion.Angry, intensity = MoIntensity.Strong) {
    /** From one stamp to the next, in seconds. His flame shoots up out of every one of them. */
    private const val STAMP = 0.62f

    /** How high the foot on his [side] is, from 0 to 1: up with a swing, down in a slam, the other foot next. */
    private fun raised(t: Float, side: Float): Float {
        val step = cycle(t, 2f * STAMP, offset = if (side < 0f) 0f else 0.5f) * 2f
        return ease((step - 0.15f) / 0.55f) * (1f - ease((step - 0.84f) / 0.16f))
    }

    private fun stamping(raised: Float) = MoLeg(lift = 14f * raised, swing = 3f * raised, roll = 12f * raised)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        // Over the foot that stays down: only the foot slams, he himself rocks from one to the other.
        val weight = wave(t, 2f * STAMP)
        val fists = MoArm(Offset(32f + wave(t, 0.11f) * 3f, -58f), bend = 0.9f)
        return moIdle(t, energy = 2.2f).copy(
            palette = MoPalettes.Rage,
            flare = 16f + 16f * pulse(t, STAMP),
            shake = wave(t, 0.085f) * 1.8f,
            legs = MoLegs(stamping(raised(t, -1f)), stamping(raised(t, 1f))),
            hips = Offset(3f * weight, 0f),
            tilt = 1.5f * weight,
            leftEye = MoEye(lid = 1f, iris = 0.56f, gaze = Offset(0.6f, 0.5f)),
            rightEye = MoEye(lid = 1f, iris = 0.56f, gaze = Offset(-0.6f, 0.5f)),
            brows = MoBrows(MoBrowKind.Angry),
            mouth = MoMouth.Gritted,
            leftArm = fists,
            rightArm = fists,
            blinks = false,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val side = if (v.chance(50)) 1f else -1f
        angerMark(rig.temple(side), 0.85f + 0.15f * pulse(t, STAMP))
        // Tongues of fire spit off his tip and burn away, over and over.
        for (index in 0..2) {
            val rise = cycle(t, 1.3f, offset = index * 0.33f)
            val at = rig.tip + Offset((index - 1) * 44f, 20f - rise * 78f)
            flameTongue(at, 8f * (1f - rise), MoRageMiddle, MoRageBelly)
        }
    }

    override val sparkles get() = false
}

/** Everything is done: he juggles sparks, and his face goes up and over with them. */
private object JugglingSparks : MoAct("happy_juggling_sparks", MoOccasion.Happy) {
    private const val LAP = 2.4f

    private fun count(v: MoVariant) = 3 + v.pick(2)

    /** How far round spark [share] of the way through the pattern is. The first frame has one at its highest. */
    private fun round(t: Float, share: Float = 0f) = cycle(t, LAP, offset = 0.25f + share)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val turn = round(t) * 2f * PI.toFloat()
        val look = Offset(-cos(turn) * 0.8f, -abs(sin(turn)))
        val beat = LAP / count(v)
        fun throwing(at: Float) = MoArm(Offset(30f, -18f - 14f * pulse(at, beat)), bend = 0.5f, inFront = false)
        return moIdle(t, energy = 1.4f).copy(
            leftEye = MoEye(gaze = look),
            rightEye = MoEye(gaze = look),
            mouth = MoMouth.Grin(open = 0.8f),
            leftArm = throwing(t),
            rightArm = throwing(t + 1.2f),
            facing = 18f * look.x,
            nod = -8f - 14f * look.y * look.y,
            // He bounces under every throw and leans after the spark he watches.
            hips = Offset(4f * look.x, -4f * pulse(t, beat)),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val colour = v.of(listOf(MoPropGold, MoPropOrange, MoPropYellow), salt = 1)
        val total = count(v)
        for (index in 0 until total) {
            val lap = round(t, share = index.toFloat() / total) * 2f
            val returning = lap >= 1f
            val flight = if (returning) lap - 1f else lap
            val from = if (returning) rig.rightHand else rig.leftHand
            val to = if (returning) rig.leftHand else rig.rightHand
            val base = from + (to - from) * flight
            val crest = rig.tip.y - if (returning) 16f else 43f
            val arc = 4f * flight * (1f - flight)
            val at = Offset(base.x, base.y - 8f - (base.y - crest) * arc)
            // Bigger than the ones that hang about a happy Mo, with a hot core: these are things he throws.
            sparkle(at, 21f, 1f, colour)
            sparkle(at, 9f, 1f, MoPropWhite)
        }
    }

    override val sparkles get() = false
}

/** A task with the food motif is open: he stares down at his empty bowl, drooling, one hand on his belly, and as it rumbles he looks up at us and begs. */
private object EmptyBowl : MoAct("hungry_empty_bowl", MoOccasion.Hungry, intensity = MoIntensity.Mild) {
    private const val PERIOD = 6f

    /** How far his feet are turned to the bowl: they stay so when he looks at us. */
    private const val STANDS = -0.35f
    private val bowl = Offset(CENTRE - 118f, FEET)

    /** From 0, his face down to the bowl, to 1, his face up to us. */
    private fun begging(t: Float) = track(cycle(t, PERIOD), 0.44f to 0f, 0.52f to 1f, 0.8f to 1f, 0.9f to 0f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val figure = MoBodies.of(body)
        val low = body == MoBodyKind.Low
        val begging = begging(t)
        val facing = mix(if (low) -30f else -36f, -12f, begging)
        val eye = MoEye(gaze = mix(Offset(-0.6f, 0.7f), Offset(0.25f, 0f), begging), lid = -0.35f, scale = 1f + 0.05f * begging)
        val onHisBelly = figure.seen(Offset(CENTRE + 42f, figure.shoulderY + if (low) 22f else 34f), half = 12f, facing).at
        return moIdle(t, energy = 0.7f).copy(
            // Far enough from the bowl to look down into it.
            offset = Offset(26f, 0f),
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 4f * begging),
            mouth = MoMouth.Drool,
            rightArm = MoArm(figure.reachTo(onHisBelly, 1f, facing), bend = 0.4f, inFront = true, thumb = 0.2f),
            legs = MoLegs(turned = STANDS),
            facing = facing,
            nod = (if (low) 5f else 13f) * (1f - begging),
            tilt = -3f,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val (face, ledge) = v.of(listOf(MoPropTeal to MoPropTealDark, MoPropSky to MoPropBlueDark, MoPropPink to MoPropPinkDark))
        // Its inside is a shade of the bowl, not ink: on the dark a black inside looks like a piece missing.
        standingBowl(bowl, face, ledge, filling = ledge)
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        bellyRumble(rig, t, begging(t))
    }

    override val ownsTheFloor get() = true
}

/** A task with the book motif is open: his eyes have drifted apart, his tongue is out, and his face goes round after a fly, always a little late. */
private object FollowingAFly : MoAct("dumb_following_a_fly", MoOccasion.Dumb, intensity = MoIntensity.Mild) {
    private fun angle(t: Float, v: MoVariant) = t * 2.1f + if (v.chance(50)) PI.toFloat() else 0f

    /** How far behind the fly his face is. */
    private const val SLOW = 0.7f

    private fun fly(angle: Float, tip: Offset): Offset {
        return tip + Offset(cos(angle) * 58f, -36f + sin(angle * 2f) * 16f)
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val angle = angle(t, v)
        return moIdle(t, energy = 0.6f).copy(
            // The eyes chase the fly, but never quite together.
            leftEye = MoEye(gaze = Offset(cos(angle), -0.9f), iris = 0.6f),
            rightEye = MoEye(gaze = Offset(cos(angle - 1.1f), -0.2f), iris = 0.6f),
            brows = MoBrows(MoBrowKind.Raised, skew = 7f),
            mouth = MoMouth.TongueOut,
            leftArm = MoArm.Down.copy(inFront = false),
            rightArm = MoArm.Down.copy(inFront = false),
            facing = 20f * cos(angle - SLOW),
            nod = -24f,
            tilt = 4f * sin(angle),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        // The loops it has just flown, as a dotted line, which is what says it buzzes.
        for (dot in 1..5) drawCircle(MoPropSilver.copy(alpha = 0.8f - dot * 0.13f), 2.4f, fly(angle(t - 0.07f - dot * 0.07f, v), rig.tip))
        val at = fly(angle(t, v), rig.tip)
        val flap = abs(wave(t, 0.07f))
        // Its body is a light grey: a black fly on the dark is a pair of wings.
        for (side in listOf(-1f, 1f)) {
            withTransform({ rotate(side * (28f + 16f * flap), at) }) {
                oval(at + Offset(side * 12f, -5f), 11f, 6f, MoPropSky.copy(alpha = 0.85f))
            }
        }
        oval(at, 8.5f, 10f, MoPropGreyDark)
        oval(at + Offset(0f, 2f), 8f, 1.6f, MoPropInk)
        for (side in listOf(-1f, 1f)) drawCircle(MoPropRed, 4.8f, at + Offset(side * 4.8f, -8f))
    }
}

/** No freeze and the day is running out: pale, tiny pupils, hands on his cheeks, knees knocking. */
private object KnockingKnees : MoAct("scared_knocking_knees", MoOccasion.Scared, intensity = MoIntensity.Strong) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val knock = wave(t, 0.34f)
        val cheek = MoArm(Offset(-32f, 4f), bend = 0.45f, thumb = 0f)
        val gaze = Offset(if (v.chance(50)) 0.65f else -0.65f, -0.4f)
        return moIdle(t, energy = 0.5f).copy(
            palette = MoPalettes.Pale,
            leftEye = MoEye(iris = 0.3f, scale = 1.06f, gaze = gaze),
            rightEye = MoEye(iris = 0.3f, scale = 1.06f, gaze = gaze),
            brows = MoBrows(MoBrowKind.Worried, lift = 5f),
            mouth = MoMouth.Zigzag,
            leftArm = cheek,
            rightArm = cheek,
            armsInFront = true,
            legs = MoLegs(knocking(knock, toe = 1f), knocking(-knock, toe = -1f)),
            hips = Offset(3f * knock, 0f),
            shake = wave(t, 0.06f) * 1.6f,
            squash = -0.03f,
            blinks = false,
        )
    }

    /** One of two legs that take turns to knock against each other, toes turned in. */
    private fun knocking(knock: Float, toe: Float): MoLeg {
        val up = knock.coerceAtLeast(0f)
        return MoLeg(lift = 6f * up, swing = 6f - 10f * up, toe = toe, roll = -14f * up)
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        for (index in 0..3) {
            val side = if (index % 2 == 0) -1f else 1f
            coldSweat(if (side < 0f) rig.leftEye else rig.rightEye, side, cycle(t, 1f, offset = 0.2f + index * 0.25f))
        }
    }
}

/** Late at night: asleep on his feet, with a snore bubble that grows and pops, under a moon. */
private object SnoreBubble : MoAct("sleepy_snore_bubble", MoOccasion.Sleepy) {
    /** How far into a breath the bubble pops, and how much of the breath its drops fly. */
    private const val POP = 0.86f
    private const val SPLASH = 0.09f

    private fun breath(t: Float) = cycle(t, 3.4f, offset = 0.6f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose = moIdle(t, energy = 0.4f).copy(
        leftEye = MoEye(shape = MoEyeShape.Shut),
        rightEye = MoEye(shape = MoEyeShape.Shut),
        mouth = MoMouth.Oh(size = 5f + 2f * pulse(breath(t), 1f)),
        tilt = 5f + 2f * pulse(breath(t), 1f),
        squash = 0.03f * pulse(breath(t), 1f) - 0.015f,
        blinks = false,
    )

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val moon = Offset(if (v.chance(50)) 230f else 0f, 46f)
        drawCircle(MoPropMoon, 26f, moon)
        drawCircle(MoPropGrey.copy(alpha = 0.35f), 6f, moon + Offset(-8f, -6f))
        drawCircle(MoPropGrey.copy(alpha = 0.35f), 4f, moon + Offset(9f, 8f))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        // The bubble swells with each breath out and pops at the top of it.
        val breath = breath(t)
        val size = 27f * breath.coerceAtMost(POP)
        val at = rig.mouth + Offset(2f + size * 0.92f, 4f - size * 0.18f)
        if (breath < POP) {
            // Nearly solid: over his yellow cheek a thinner blue turns green.
            drawCircle(MoPropSky.copy(alpha = 0.85f), size, at)
            drawCircle(MoPropMoon, size * 0.22f, at + Offset(-size * 0.4f, -size * 0.4f))
        } else if (breath < POP + SPLASH) {
            val flown = (breath - POP) / SPLASH
            for (index in 0..5) {
                val angle = index * PI.toFloat() / 3f + 0.4f
                drawCircle(MoPropSky, 6.5f * (1f - flown * flown), at + Offset(cos(angle), sin(angle)) * (size * 0.8f + 18f * flown))
            }
        }
    }

    override val sparkles get() = false
}

/**
 * Past the hour he should be asleep: tucked in and breathing slowly, which says "so should you".
 * The pattern for every act in bed: [bedBehind], [moInBed], then [bedBlanket] in front.
 */
private object TuckedIn : MoAct("sleepy_bed_tucked_in", MoOccasion.Sleepy, intensity = MoIntensity.Strong) {
    /** Where his fingers hang over the hem of the blanket, which rises with his breath. */
    private fun atTheHem(t: Float, side: Float) = Offset(CENTRE + side * 60f, BED_LINE - 3f * pulse(t, BED_BREATH_SECONDS) - 3f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val inBed = moInBed(t, body, tilt = if (v.chance(50)) 4f else -4f)
        fun holding(side: Float) = MoArm(inBed.reachTo(atTheHem(t, side), side, MoBodies.of(body)), bend = 0.3f, hold = MoHold.Over)
        return inBed.copy(
            leftEye = MoEye(shape = MoEyeShape.Shut),
            rightEye = MoEye(shape = MoEyeShape.Shut),
            mouth = MoMouth.Smile(width = 9f, depth = 6f),
            leftArm = holding(-1f),
            rightArm = holding(1f),
            blinks = false,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val side = if (v.chance(50, salt = 1)) 1f else -1f
        val moon = Offset(CENTRE + side * 118f, 44f)
        drawCircle(MoPropMoon, 24f, moon)
        drawCircle(MoPropGrey.copy(alpha = 0.35f), 5f, moon + Offset(-7f, -5f))
        sparkle(Offset(CENTRE - side * 112f, 70f), 7f, 1f + 0.3f * pulse(t, 2.6f), MoPropMoon)
        sparkle(Offset(CENTRE - side * 64f, 28f), 5f, 1f + 0.3f * pulse(t + 1.1f, 3.1f), MoPropMoon)
        bedBehind()
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        bedBlanket(t, v)
    }

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

/** Nothing going on: he whistles a tune and watches the notes float away, and once in a while he looks at us as if nothing had happened. */
private object Whistling : MoAct("idle_whistling", MoOccasion.Idle, intensity = MoIntensity.Mild) {
    /** One beat of his tune, in seconds: a note leaves and his foot taps on each. */
    private const val BEAT = 0.9f

    /** How often he looks at us: every eight beats. */
    private const val PERIOD = 8f * BEAT

    private fun innocent(t: Float) = track(cycle(t, PERIOD), 0.6f to 0f, 0.66f to 1f, 0.84f to 1f, 0.91f to 0f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val innocent = innocent(t)
        val eye = MoEye(gaze = mix(Offset(0.5f, -0.4f + 0.3f * sin(t * 0.9f)), Offset(-0.3f, 0f), innocent), lidDrop = 0.25f * (1f - innocent))
        return moIdle(t).copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (innocent > 0.5f) MoBrows(MoBrowKind.Raised, lift = 5f) else MoBrows(),
            mouth = MoMouth.Whistle,
            leftArm = MoArm.Hip,
            legs = MoLegs(right = MoLeg(roll = 24f * twitch(t, BEAT, beat = 0.5f))),
            facing = mix(30f, 14f, innocent),
            nod = -10f * (1f - innocent),
            tilt = 2f * wave(t, 2f * BEAT),
            // The notes have to get past him.
            offset = Offset(-14f, 0f),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val colour = v.of(listOf(MoPropTeal, MoPropPink, MoPropYellow, MoPropSky), salt = 2)
        for (index in 0..2) {
            val rise = cycle(t, 3f * BEAT, offset = index / 3f)
            // They leave his lips small, go out under his eye, and drift up beside him.
            val lips = rig.mouth + Offset(20f, 2f)
            val beside = Offset(CENTRE + 134f + rise * 14f + sin(rise * 6f + index) * 5f, rig.body.mouth.y - 10f - rise * 150f)
            val head = Offset(mix(lips.x, beside.x, ease(rise / 0.22f)), mix(lips.y, beside.y, ease(rise / 0.35f)))
            val size = mix(0.4f, 1f, ease(rise / 0.22f))
            // Each keeps its colour until just before it is gone: half faded it is lost in the dark.
            val fade = colour.copy(alpha = ease(rise * 12f) * (1f - ease((rise - 0.8f) / 0.2f)))
            withTransform({ scale(size, size, head) }) {
                oval(head, 7f, 5.5f, fade)
                limb(head + Offset(6f, 0f), head + Offset(6f, -22f), fade, 3.5f)
                limb(head + Offset(6f, -22f), head + Offset(15f, -17f), fade, 3.5f)
            }
        }
    }
}

/** Cold: he hugs what is left of his fire, shivering, with tears that keep coming. */
private object HuggingTheCore : MoAct("cold_hugging_the_core", MoOccasion.Cold, setOf(MoBodyKind.Droplet)) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose = moIdle(t, energy = 0f).copy(
        leftEye = MoEye(gaze = Offset(0f, -0.7f), tear = cycle(t, 3.4f)),
        rightEye = MoEye(gaze = Offset(0f, -0.7f), tear = cycle(t, 3.4f, offset = 0.5f)),
        brows = MoBrows(MoBrowKind.Worried),
        mouth = MoMouth.Frown(),
        leftArm = coldHug,
        rightArm = coldHug,
        armsInFront = true,
        shake = wave(t, 0.11f) * 1.6f,
    )

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        smoke(rig.tip + Offset(28f, 8f), cycle(t, v.between(3.2f, 4.4f)))
    }
}

/** A Husk: nothing moves but his spark, and a moth that has come to look at it. */
private object MothAtTheSpark : MoAct("out_moth_at_the_spark", MoOccasion.Out, setOf(MoBodyKind.Husk)) {
    private val spark = Offset(CENTRE, 390f)

    /** As big as fits between his shut mouth and the spark, so that it covers neither. */
    private const val SIZE = 0.66f

    /** One fore wing: narrow at the shoulder and wide at the tip, as a moth's is. */
    private fun foreWing() = Path().apply {
        moveTo(2f, -9f)
        quadraticTo(18f, -27f, 34f, -23f)
        quadraticTo(38f, -8f, 27f, 5f)
        quadraticTo(14f, 9f, 2f, 5f)
        close()
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose = MoPose()

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val (wing, marking) = v.of(listOf(MoPropCream to MoPropSand, MoPropSand to MoPropWood, MoPropMoon to MoPropGold), salt = 1)
        // Round the hollow in a narrow figure of eight that passes just above the spark: it cannot leave
        // it alone. Any wider or higher, and it is a moth that has landed on his face.
        val angle = t * 1.3f + if (v.chance(50)) PI.toFloat() else 0f
        val swing = cos(angle)
        val at = Offset(CENTRE + swing * 52f, 366f + 22f * swing * swing + 6f * sin(2f * angle) + 2f * wave(t, 0.9f))
        val spread = 0.55f + 0.45f * abs(wave(t, 0.22f))
        // A moth always has its head toward the light.
        val toSpark = spark - at
        val facing = Math.toDegrees(atan2(toSpark.y, toSpark.x).toDouble()).toFloat() + 90f
        withTransform({ translate(at.x, at.y); rotate(facing, Offset.Zero); scale(SIZE, SIZE, Offset.Zero) }) {
            for (side in listOf(-1f, 1f)) {
                withTransform({ scale(side * spread, 1f, Offset.Zero) }) {
                    oval(Offset(12f, 12f), 12f, 12f, marking)
                    drawPath(foreWing(), wing)
                    drawCircle(marking, 5.5f, Offset(21f, -8f))
                    drawCircle(MoPropWoodDark, 2.4f, Offset(21f, -8f))
                }
                curve(Offset(side * 2f, -14f), Offset(side * 4f, -22f), Offset(side * 12f, -25f), wing, 2.5f)
            }
            oval(Offset(0f, 2f), 5f, 15f, MoPropWoodDark)
            drawCircle(MoPropWoodDark, 6f, Offset(0f, -12f))
        }
    }
}

/** Frozen by a freeze: he is in the ice, so only the world can move. A snowflake keeps falling past. */
private object SnowOnTheIce : MoAct("frozen_snow_on_the_ice", MoOccasion.Frozen, MoBodyKind.entries.toSet()) {
    private const val FLAKES = 8

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose = frozenRest(body).copy(
        leftEye = MoEye(iris = 0.5f),
        rightEye = MoEye(iris = 0.5f),
        mouth = MoMouth.Oh(size = 6f),
    )

    override fun DrawScope.foreground(t: Float, v: MoVariant, picture: Rect) {
        val colour = v.of(listOf(MoPropSnow, MoPropMoon))
        for (index in 0 until FLAKES) {
            val fall = cycle(t, 5.5f, offset = index * 0.375f)
            val x = picture.left + picture.width * (index + 0.5f) / FLAKES + sin(fall * 5f + index) * 12f
            val y = picture.top + 8f + fall * (FEET - picture.top - 16f)
            // Of one size in the picture, however much of the world a smaller Mo's shows.
            val radius = (11f + index % 3 * 2f) * picture.width / 320f
            fading(ease(5f * sin(fall * PI.toFloat())), Rect(Offset(x, y), radius * 1.2f)) { snowflake(Offset(x, y), radius, colour) }
        }
    }

    override val sparkles get() = false
}

/** A triumph: golden, star-eyed, leaping with both arms up. The act of his biggest days. */
internal object Triumph : MoAct("proud_triumph", MoOccasion.Proud, intensity = MoIntensity.Strong) {
    private const val LEAP = 0.74f

    /** The share of a leap he is on the floor for, from landing through his knees to the next one. */
    private const val LANDED = 0.3f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val lap = cycle(t, LEAP)
        val flight = ((lap - LANDED) / (1f - LANDED)).coerceAtLeast(0f)
        val leap = 4f * flight * (1f - flight)
        val crouch = sin(PI.toFloat() * (lap / LANDED).coerceAtMost(1f))
        val reach = MoArm(Offset(34f + wave(t, 0.37f) * 8f, -66f), bend = 0.3f)
        return moIdle(t, energy = 2f).copy(
            palette = MoPalettes.Golden,
            leftEye = MoEye(shape = MoEyeShape.Star),
            rightEye = MoEye(shape = MoEyeShape.Star),
            mouth = MoMouth.Beam,
            leftArm = reach,
            rightArm = reach,
            legs = MoLeg(lift = 8f * leap, swing = 7f * leap, roll = -26f * leap).both(),
            offset = Offset(0f, -28f * leap),
            squash = 0.04f * leap - 0.07f * crouch,
            flare = 18f * leap,
            blinks = false,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val colour = v.of(listOf(MoPropGold, MoPropYellow, MoPropOrange), salt = 1)
        // Each leap throws three of them, between those of the last: one after another they would circle him as if he
        // were dizzy. They fan out over the tip of his flame, because across his own golden face they would be lost.
        for (index in 0..5) {
            val out = cycle(t - LANDED * LEAP, 2f * LEAP, offset = index % 2 / 2f)
            val angle = PI.toFloat() * (index + 0.5f) / 6f
            sparkle(rig.tip + Offset(cos(angle) * (50f + out * 64f), 60f - sin(angle) * (52f + out * 36f)), 18f * (1f - out * out), ease(out * 12f), colour)
        }
    }

    override val sparkles get() = false
}

/** Relief after a bad day: eyes squeezed shut in joy, tears rolling, hugging himself. */
internal object TearsOfJoy : MoAct("happy_tears_of_joy", MoOccasion.Happy, intensity = MoIntensity.Strong) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose = moIdle(t, energy = 1.2f).copy(
        leftEye = MoEye(shape = MoEyeShape.Happy, tear = cycle(t, 1.9f)),
        rightEye = MoEye(shape = MoEyeShape.Happy, tear = cycle(t, 1.9f, offset = 0.5f)),
        mouth = MoMouth.Grin(open = 0.6f + 0.3f * pulse(t, 0.9f)),
        leftArm = MoArm(Offset(-58f, 30f), bend = -0.5f, thumb = 0.2f),
        rightArm = MoArm(Offset(-58f, 30f), bend = -0.5f, thumb = 0.2f),
        armsInFront = true,
        tilt = (if (v.chance(50)) 3f else -3f) + 2f * wave(t, 1.8f),
        squash = 0.02f * pulse(t, 0.9f),
    )
}

internal val coreActs: List<MoAct> = listOf(
    Tantrum,
    JugglingSparks,
    EmptyBowl,
    FollowingAFly,
    KnockingKnees,
    SnoreBubble,
    TuckedIn,
    Whistling,
    HuggingTheCore,
    MothAtTheSpark,
    SnowOnTheIce,
    Triumph,
    TearsOfJoy,
)
