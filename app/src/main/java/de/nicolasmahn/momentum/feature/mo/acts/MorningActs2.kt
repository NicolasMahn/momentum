package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropBrown
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropMoon
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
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
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.fading
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.fromWorld
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.puff
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.seen
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.steam
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * More mornings: a flame that is his own kettle, and a flame that gets the sun up by hand.
 */

/** Eased progress of [p] through the window from [from] to [to]: 0 before it, 1 after it. */
private fun ramp(p: Float, from: Float, to: Float): Float = ease((p - from) / max(to - from, 0.001f))

/** He hugs a mug to his belly and looks into it until it boils, sips, beams at us, finds it cooling, and warms it up again. */
private object HisOwnKettle : MoAct("morning_his_own_kettle", MoOccasion.Morning, intensity = MoIntensity.Mild) {
    private const val PERIOD = 6f

    /** How hot the drink is: full while he hugs it, thin after the sip, back to full by the wrap. */
    private fun warmth(p: Float) = 1f - 0.5f * ramp(p, 0.26f, 0.34f) + 0.5f * ramp(p, 0.80f, 1f)

    private fun sip(p: Float) = ramp(p, 0.30f, 0.37f) * (1f - ramp(p, 0.45f, 0.53f))

    /** Where the mug rides: low on his belly, a clear span of face above it, clear of the floor below. */
    private fun mugY(body: MoBodyKind) = if (body == MoBodyKind.Low) 388f else 381f

    /** The low body is smaller all over, and so is the mug it can hold. */
    private fun mugScale(body: MoBodyKind) = if (body == MoBodyKind.Low) 0.82f else 1f

    /** How far the mug travels to reach his lips while he holds his head straight. They sit lower on the low body. */
    private fun sipLift(body: MoBodyKind) = if (body == MoBodyKind.Low) 28f else 36f

    /** How far he turns aside with it, in degrees, and how far before him he holds it then, which leaves his mouth clear of its steam. */
    private const val ASIDE = 18f
    private const val BEFORE_HIM = 52f

    /** The side he is turned to with his mug, and off which it boils over. */
    private fun side(v: MoVariant) = if (v.chance(50, salt = 2)) -1f else 1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = cycle(t, PERIOD)
        val w = warmth(p)
        val q = sip(p)
        val low = body == MoBodyKind.Low
        val atUs = ramp(p, 0.51f, 0.59f) * (1f - ramp(p, 0.76f, 0.86f))
        val pleased = if (low) 0f else atUs
        val aside = side(v) * (1f - atUs)
        val facing = ASIDE * aside
        val nod = mix(5f * (1f - atUs), -9f, q)
        // One warm flare that straddles the wrap, as he hugs the mug close again.
        val hug = (p - 0.8f).mod(1f) / 0.3f
        val flare = if (hug < 1f) 0.5f - 0.5f * cos(hug * 2f * PI.toFloat()) else 0f
        val idle = moIdle(t, energy = 0.6f)
        val eye = when {
            q > 0.4f -> MoEye(shape = MoEyeShape.Shut)
            else -> MoEye(lidDrop = 0.45f - 0.15f * pleased, gaze = Offset(0f, 0.8f * (1f - atUs)))
        }
        // It comes up to where his lips are by then.
        val shape = MoBodies.of(body)
        val lips = shape.seen(shape.mouth, half = 6f, facing, nod).at
        val hugged = Offset(CENTRE + BEFORE_HIM * mugScale(body) * aside, mugY(body) - 3f * w)
        val mug = mix(hugged, Offset(lips.x, hugged.y - sipLift(body) + lips.y - shape.mouth.y), q)
        fun hold(side: Float) = MoArm(shape.reachTo(mug + Offset(side * 37f * mugScale(body), 2f), side, facing), bend = 0.3f + 0.15f * w)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            mouth = when {
                q > 0.9f -> MoMouth.Hidden
                low -> MoMouth.Smile(12f, 8f)
                else -> MoMouth.Smile(15f + 3f * pleased, 12f + 3f * pleased)
            },
            leftArm = hold(-1f),
            rightArm = hold(1f),
            armsInFront = true,
            facing = facing,
            nod = nod,
            flare = 8f * flare,
            squash = idle.squash + 0.015f * w,
            tilt = 2f * wave(t, 3f),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = cycle(t, PERIOD)
        val w = warmth(p)
        // Never his own yellow: a mug the colour of his belly would vanish into it.
        val (mug, mugDark) = v.of(
            listOf(MoPropTeal to MoPropTealDark, MoPropPink to MoPropPinkDark, MoPropBlue to MoPropBlueDark, MoPropPurple to MoPropPurpleDark),
            salt = 1,
        )
        val side = side(v)
        val c = (rig.leftHand + rig.rightHand) / 2f + Offset(0f, -2f)
        val scale = mugScale(rig.body.kind)
        val width = 62f * scale
        val height = 46f * scale

        // It has no handle: under his hand there would be loose ends of one.
        chunk(c, width, height, mug, mugDark, corner = 10f * scale, drop = 5f)
        if (v.chance(50, salt = 4)) block(c + Offset(0f, 5f * scale), width, 9f * scale, v.of(listOf(MoPropCream, MoPropWhite), salt = 6), corner = 0f)
        // A pale ring of rim around the dark drink, so the opening never reads as a second mouth.
        val rim = c + Offset(0f, -height * 0.41f)
        oval(rim, width * 0.42f, 6.5f * scale, MoPropCream)
        oval(rim, width * 0.42f - 5f * scale, 4f * scale, MoPropBrown)
        if (v.chance(30, salt = 5)) {
            // The tag hangs over the lip and down the outside. Drawn across the
            // mug's face it would read as a label painted on the cup instead of a tea bag.
            val swing = wave(t, 3f) * 1.5f
            val tag = c + Offset(side * (width * 0.5f + 8f * scale) + swing, -height * 0.12f)
            limb(rim + Offset(side * width * 0.4f, 0f), tag, MoPropCream, 2.5f)
            block(tag + Offset(0f, 6f * scale), 9f * scale, 11f * scale, MoPropCream, corner = 2f)
        }

        grip(rig, -1f)
        grip(rig, 1f)

        // It stands on the mug itself, too short to reach his mouth and off to the far side of it when he is
        // turned, and is gone while he sips.
        val rising = if (rig.body.kind == MoBodyKind.Low) 19f else 30f
        steam(rim + Offset(0.4f * rig.facing, 0f), t, strength = w * (1f - sip(p)), height = rising, strands = 2 + v.pick(2, salt = 3))

        // His flare brings it to the boil, and two puffs get away: they swing wide of his cheek, low enough to
        // pass under his eye, and climb beside his face, where they are seen against the night.
        for (index in 0..1) {
            val boil = ((p - 0.84f).mod(1f) - 0.09f * index) / 0.36f
            if (boil <= 0f || boil >= 1f) continue
            val at = Offset(mix(rim.x + side * 20f, CENTRE + side * 112f, ease(boil * 2.4f)) + side * 14f * boil, rim.y - 6f - 137f * boil * ease(1.6f * boil))
            val size = (12f + 11f * boil) * (1f - 0.25f * index) * scale
            fading(ramp(boil, 0f, 0.1f) * (1f - ramp(boil, 0.7f, 1f)), Rect(at, size * 2f)) { puff(at, size, MoPropWhite) }
        }
    }

    override val sparkles get() = false
}

/** Bleary but determined, he hauls a little sun up its pole; one big yawn, and it slides back down. */
private object HoistingTheSun : MoAct("morning_hoisting_the_sun", MoOccasion.Morning) {
    private const val PERIOD = 6.6f
    private const val HAULING = 0.48f
    private const val PULL = 0.4f

    /** How far he stands aside, so that his fist and the sun have room between him and the pole. */
    private const val ASIDE = 26f

    /** The top of the pole, where the pulley sits. */
    private const val PULLEY_Y = 34f

    private fun side(v: MoVariant) = v.of(listOf(-1f, 1f), salt = 1)
    private fun hauls(v: MoVariant) = 2 + v.pick(2, salt = 4)

    // Near enough that the ray tips and their round stroke stay inside the view box on the mirrored side.
    private fun poleX(v: MoVariant) = CENTRE + side(v) * 138f

    /** The sun hangs on a short arm towards him, where there is room for it to be big. */
    private fun sunX(v: MoVariant) = poleX(v) - side(v) * 20f

    /** His own strand of the rope, a hand's width nearer to him than the sun's. */
    private fun ropeX(v: MoVariant) = sunX(v) - side(v) * 12f

    private fun sunCentre(t: Float, v: MoVariant) = Offset(sunX(v), 236f - 156f * sunHeight(cycle(t, PERIOD), hauls(v)))

    /** Which haul he is on, and how far into it, while [p] is in the hauling part of the loop. */
    private fun haul(p: Float, n: Int): Pair<Int, Float> {
        val at = (p / HAULING * n).coerceIn(0f, n - 0.001f)
        return at.toInt() to at - at.toInt()
    }

    /** How far the pull of one haul has come: the sun only climbs while his hand goes down. */
    private fun pulled(x: Float) = ease(x / PULL)

    /** How hard he is pulling right now, from 0 to 1, whichever haul it belongs to. */
    private fun effort(p: Float, n: Int): Float {
        val (_, x) = haul(p, n)
        return when {
            p < HAULING && x < PULL -> sin(x / PULL * PI.toFloat())
            p >= 0.80f && p < 0.92f -> sin((p - 0.80f) / 0.12f * PI.toFloat())
            else -> 0f
        }
    }

    /** His hand on the rope: 0 high, 1 low. The slip drags it up past where he usually grips. */
    private fun hand(p: Float, n: Int): Float = when {
        p < HAULING -> {
            val (index, x) = haul(p, n)
            val regrip = ease((x - PULL) / (1f - PULL))
            // After the last haul he keeps his hand down: the sun is up and he holds it there.
            if (x < PULL) pulled(x) else 1f - regrip * if (index == n - 1) 0.2f else 1f
        }
        p < 0.62f -> 0.8f
        p < 0.80f -> 0.8f - 1.1f * ramp(p, 0.62f, 0.72f)
        p < 0.92f -> -0.3f + 1.3f * ramp(p, 0.80f, 0.92f)
        else -> 1f - ramp(p, 0.92f, 1f)
    }

    /** How far the falling sun has him off the floor: it is heavier than he is, until he digs in again. */
    private fun hoisted(p: Float): Float = ramp(p, 0.63f, 0.73f) * (1f - ramp(p, 0.80f, 0.86f))

    /** How high the sun is, from 0 at the foot of the pole to 1 under the pulley. */
    private fun sunHeight(p: Float, n: Int): Float = when {
        p < HAULING -> haul(p, n).let { (index, x) -> 0.5f + 0.5f * (index + pulled(x)) / n }
        p < 0.60f -> 1f
        p < 0.72f -> ((p - 0.60f) / 0.12f).let { 1f - 0.7f * it * it }
        p < 0.80f -> ((p - 0.72f) / 0.08f).let { 0.3f + 0.07f * abs(sin(it * 2f * PI.toFloat())) * (1f - it) }
        else -> 0.3f + 0.2f * ramp(p, 0.80f, 0.92f)
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = cycle(t, PERIOD)
        val n = hauls(v)
        val s = side(v)
        val effort = effort(p, n)
        val yawn = ramp(p, 0.47f, 0.53f) * (1f - ramp(p, 0.57f, 0.62f))
        val startled = p >= 0.62f && p < 0.80f
        // Up there is his work. Only the yawn is for us, and the rope that runs away pulls him back round.
        val atWork = 1f - ramp(p, 0.42f, 0.49f) * (1f - ramp(p, 0.595f, 0.645f))
        val dropped = ramp(p, 0.62f, 0.72f) * (1f - ramp(p, 0.80f, 0.92f))
        val hoisted = hoisted(p)
        // High on the rope he stands on his toes for it, as he does for the yawn.
        val tiptoe = max(1f - ramp(hand(p, n), 0f, 0.6f), yawn)

        val bleary = MoEye(lidDrop = 0.28f, gaze = Offset(s * 0.9f, -1f))
        val eye = when {
            yawn > 0.25f -> MoEye(shape = MoEyeShape.Shut)
            startled -> MoEye(iris = 0.5f, gaze = Offset(s * 0.9f, -1f + 1.6f * ramp(p, 0.62f, 0.72f)))
            else -> bleary
        }
        // The free arm leaves his hip for a stretch while he yawns.
        val free = MoArm(Offset(-6f + 32f * yawn, 30f - 86f * yawn), bend = 0.75f - 0.45f * yawn, inFront = true)
        val idle = moIdle(t, energy = 0.7f)
        val pose = idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = when {
                startled -> MoBrows(MoBrowKind.Raised, lift = 5f)
                yawn > 0.25f -> MoBrows()
                else -> MoBrows(MoBrowKind.Flat)
            },
            mouth = when {
                yawn > 0.05f -> MoMouth.Yawn(open = yawn)
                startled -> MoMouth.Oh(7f)
                effort > 0.45f -> MoMouth.Gritted
                else -> MoMouth.Flat(12f)
            },
            flare = 5f * effort + 10f * yawn,
            // Each pull is all of his weight: up on his toes for the grip, then back and down with the rope.
            // His feet stay half turned to the pole, also while the rest of him comes round to yawn.
            legs = MoLeg(roll = -28f * tiptoe, swing = -4f * hoisted).both().copy(turned = s * 0.3f),
            hips = Offset(-s * 5f * effort, 4f * effort - 6f * tiptoe),
            squash = idle.squash - 0.03f * effort + 0.03f * yawn,
            // Off the floor he swings in under the hand he hangs by.
            tilt = -s * (4f * effort + 7f * hoisted),
            offset = Offset(-s * ASIDE, -16f * hoisted),
            facing = s * 45f * atWork,
            nod = mix(-8f, mix(-22f, 5f, dropped), atWork),
            blinks = p < 0.58f || p >= 0.82f,
        )
        val shape = MoBodies.of(body)
        val fist = Offset(ropeX(v), shape.shoulderY - 40f + 48f * hand(p, n) - 16f * hoisted)
        val hauling = MoArm(pose.reachTo(fist, s, shape), bend = 0.4f, inFront = false)
        return if (s < 0f) pose.copy(leftArm = hauling, rightArm = free) else pose.copy(leftArm = free, rightArm = hauling)
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = side(v)
        val x = poleX(v)
        floorShadow(x, 16f, MoPropShadow)
        // Steel rather than silver: the pole is scenery, and the sun and the rope should lead the eye.
        block(Offset(x, (PULLEY_Y + FEET) / 2f), 10f, FEET - PULLEY_Y, MoPropSteel, corner = 5f)
        chunk(Offset(x, FEET - 7f), 30f, 14f, MoPropGrey, MoPropGreyDark, corner = 6f)
        // One bob per loop, so the cloud is where it started when the act wraps.
        if (v.chance(40, salt = 5)) puff(Offset(x - s * 64f, 48f + wave(t, PERIOD) * 2f), 16f, MoPropWhite)
        // The arm the sun hangs from, and the far strand of the rope running down to it.
        limb(Offset(x, PULLEY_Y), Offset(sunX(v), PULLEY_Y), MoPropGreyDark, 6f)
        limb(Offset(sunX(v), PULLEY_Y + 2f), sunCentre(t, v), MoPropSand, 4f)
        drawCircle(MoPropGreyDark, 9f, Offset(sunX(v), PULLEY_Y))
        drawCircle(MoPropSilver, 4f, Offset(sunX(v), PULLEY_Y))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = cycle(t, PERIOD)
        val s = side(v)
        val mitten = if (s < 0f) rig.leftHand else rig.rightHand
        // The pulley stays where it is, whatever he does at the other end of the rope.
        val top = pose(t, v, rig.body.kind).fromWorld(Offset(ropeX(v), PULLEY_Y + 4f), rig.body)
        val grip = mitten + Offset(0f, -7f)
        limb(top, grip, MoPropSand, 5f)
        chunk(mitten, 38f, 11f, MoPropWood, MoPropWoodDark, corner = 5f, drop = 4f)
        val swing = wave(t, 1.1f) * 4f
        curve(mitten + Offset(0f, 9f), mitten + Offset(swing * 0.3f, 22f), mitten + Offset(swing, 32f), MoPropSand, 4f)
        grip(rig, s)

        // While it slips, dashes run up the rope towards the pulley.
        val slip = (p - 0.60f) / 0.12f
        if (slip > 0f && slip < 1f) {
            val rope = top - grip
            val along = rope / max(rope.getDistance(), 1f)
            for (index in 0..2) {
                val run = (slip * 2f + index / 3f).mod(1f)
                val at = grip + rope * (0.1f + 0.7f * run)
                limb(at, at + along * 12f, MoPropWoodDark.copy(alpha = sin(slip * PI.toFloat()) * (1f - run)), 3.5f)
            }
        }
    }

    /** The sun rides in front of everything, so his flame never swallows it on the way down. */
    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val (sun, core) = v.of(listOf(MoPropGold to MoPropYellow, MoPropYellow to MoPropMoon, MoPropOrange to MoPropGold), salt = 2)
        val rays = if (v.chance(50, salt = 3)) 6 else 8
        val centre = sunCentre(t, v)
        // One ray's spacing per loop, so the turning rays wrap without a jump.
        val turn = cycle(t, PERIOD) * 2f * PI.toFloat() / rays
        for (index in 0 until rays) {
            val a = turn + index * 2f * PI.toFloat() / rays
            fun at(angle: Float, r: Float) = (centre.x + cos(angle) * r) to (centre.y + sin(angle) * r)
            // Stubby rays on a fat disc: a sun, and not a star.
            shape(sun, at(a - 0.3f, 26f), at(a, 36f), at(a + 0.3f, 26f))
        }
        drawCircle(sun, 28f, centre)
        drawCircle(core, 19f, centre)
    }

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

internal val morningActs2: List<MoAct> = listOf(
    HisOwnKettle,
    HoistingTheSun,
)
