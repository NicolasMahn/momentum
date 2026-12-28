package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropMoon
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellowDark
import de.nicolasmahn.momentum.core.ui.theme.MoSpark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.FEET
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBody
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoEyeShape
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPalettes
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.fromWorld
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.polyline
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.stance
import de.nicolasmahn.momentum.feature.mo.swung
import de.nicolasmahn.momentum.feature.mo.turnedBy
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Happy, part one: a day with everything done, which he spends playing, mostly with toys and once
 * with his own fire.
 */

private const val TURN = 2f * PI.toFloat()

/** One beat of a longer cycle: 0 before [from], 1 after [to], eased in between. */
private fun span(x: Float, from: Float, to: Float): Float = ease((x - from) / (to - from))

/** A bump from 0 up to 1 and back while [x] crosses [from]..[to], and 0 outside it. */
private fun bump(x: Float, from: Float, to: Float): Float =
    if (x > from && x < to) sin((x - from) / (to - from) * PI.toFloat()) else 0f

/** How high he is in a jump that leaves the floor at [from] and lands at [to]: 1 at its top, and 0 outside it. */
private fun leap(x: Float, from: Float, to: Float): Float {
    val p = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return 4f * p * (1f - p)
}

/**
 * His legs as they stand in [pose], for hiding whatever passes behind them. The kit says where they
 * are but keeps their outline to itself, so this repeats how thick a leg and how big a foot is.
 */
private fun legs(body: MoBody, pose: MoPose): Path = Path().apply {
    fun outline(corners: List<Offset>) {
        val points = corners.map { pose.fromWorld(it, body) }
        moveTo(points.first().x, points.first().y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }
    for (foot in stance(body, pose).feet) {
        val along = foot.ankle - foot.hip
        val across = Offset(along.y, -along.x) / along.getDistance() * 15f
        outline(listOf(foot.hip + across, foot.ankle + across, foot.ankle - across, foot.hip - across))
        outline(List(24) { foot.at + Offset(19f * cos(it * TURN / 24f), 12f * sin(it * TURN / 24f)).turnedBy(foot.angle) })
    }
}

/** A stroke with square ends, for a stripe that has to stop exactly where the next one starts. */
private fun DrawScope.band(colour: Color, width: Float, points: List<Offset>) {
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
    }
    drawPath(path, colour, style = Stroke(width = width, cap = StrokeCap.Butt))
}

/** A finished day: he roasts a corn cob over his own tip, never past golden, with his face up to it all the while, and eats it off the stick. */
private object RoastedCorn : MoAct("happy_roasted_corn", MoOccasion.Happy, intensity = MoIntensity.Mild) {

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    // A third of the way in at t = 0, so the first frame is a half-golden cob over his tip.
    private fun round(t: Float, v: MoVariant) = cycle(t, v.between(5f, 7f, salt = 3), offset = 0.3f)

    /** 0 while the stick is up over his flame, 1 while its end is at his mouth. */
    private fun lowered(c: Float) = span(c, 0.60f, 0.72f) * (1f - span(c, 0.92f, 1f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val c = round(t, v)
        val side = side(v)
        val down = lowered(c)
        val facing = side * mix(18f, 10f, down)
        val figure = MoBodies.of(body)
        fun hand(out: Float, below: Float) = figure.reachTo(Offset(CENTRE + side * out, figure.shoulderY + below), side, facing)
        val overTheFlame = MoArm(hand(out = 116f, below = -60f), bend = 0.3f)
        val atTheMouth = MoArm(hand(out = 66f, below = 20f), bend = 0.5f)
        val stick = swung(overTheFlame, atTheMouth, down).copy(inFront = true)
        val chewing = c in 0.74f..0.90f
        val eye = if (c in 0.74f..0.93f) MoEye(shape = MoEyeShape.Happy) else MoEye(gaze = Offset(side * 0.4f, mix(-0.8f, 0.8f, down)))
        val idle = moIdle(t)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (down < 0.5f) MoBrows(MoBrowKind.Raised, lift = 2f) else MoBrows(),
            mouth = when {
                c < 0.60f || c >= 0.95f -> MoMouth.TongueOut
                c < 0.74f -> MoMouth.Grin(open = down)
                chewing -> MoMouth.Chew(open = 0.5f + 0.5f * wave(t, 0.28f))
                else -> MoMouth.Smile()
            },
            leftArm = if (side < 0f) stick else MoArm.Hip,
            rightArm = if (side > 0f) stick else MoArm.Hip,
            facing = facing,
            nod = mix(-20f, 3f, down),
            // He turns himself up a little while it toasts.
            flare = (5f + 3f * pulse(t, 1.1f)) * (1f - down),
            squash = idle.squash + if (chewing) 0.015f * pulse(t, 0.28f) else 0f,
            tilt = side * 2f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val c = round(t, v)
        val side = side(v)
        val down = lowered(c)
        val hand = if (side > 0f) rig.rightHand else rig.leftHand
        val peeled = v.chance(50, salt = 2)

        // Beside the tip and above it, so the tip always shows. His tip leans right of where the rig puts it.
        val overTip = rig.tip + Offset(-3f + side * 35f, -24f)
        val byMouth = rig.mouth + Offset(side * 42f, 11f)
        // It comes down in an arc round the outside of his eye, not across it.
        val outside = Offset(CENTRE + side * 160f, rig.mouth.y + 20f)
        val bitten = span(c, 0.72f, 0.80f)
        // The bare end leaves his mouth before the stick swings up, or the loop would jump at its seam.
        val inMouth = bitten * (1f - span(c, 0.88f, 0.93f))
        val at = mix(mix(mix(overTip, outside, down), mix(outside, byMouth, down), down), rig.mouth + Offset(0f, 4f), inMouth)

        val along = at - hand
        val length = along.getDistance()
        if (length > 1f) {
            // The stick shortens as it swings down because it then points at the viewer. Its end
            // always shows under his mitten, so the cob is on a stick even when it is close to his hand.
            limb(hand - along / length * 27f, at, MoPropWood, 6f)
        }

        // Gone while he chews; the fresh one pops onto the stick as it swings back up.
        val size = (1f - bitten) + span(c, 0.95f, 0.99f)
        val gold = if (c < 0.9f) ease(c / 0.6f) else 0f
        if (size > 0.02f) {
            // The cob lies along the stick, which runs into its near end.
            val angle = atan2(along.y, along.x) * 180f / PI.toFloat()
            withTransform({ rotate(angle, at) }) { cob(at, size, gold, peeled) }
        }
        // Over the leaves, which come down to his mitten on the way to his mouth.
        grip(rig, side)
    }

    /**
     * Drawn lying along +x from [at]; [gold] toasts it and [size] shrinks it while he eats. The
     * leaves folded back at its foot are what tells it from a sponge, [peeled] wide or close.
     */
    private fun DrawScope.cob(at: Offset, size: Float, gold: Float, peeled: Boolean) {
        val length = 48f * size
        val girth = 22f * size
        val centre = at + Offset(length * 0.3f, 0f)
        val foot = at - Offset(8f * size, 0f)
        for (flap in listOf(-1f, 1f)) {
            withTransform({ rotate(flap * if (peeled) 62f else 30f, foot) }) {
                oval(foot + Offset(9f * size, 0f), 16f * size, 6.5f * size, if (flap < 0f) MoPropGreen else MoPropGreenDark)
            }
        }
        chunk(centre, length, girth, MoPropYellow, MoPropYellowDark, corner = girth * 0.48f, drop = 3f)
        chunk(centre, length, girth, MoPropGold.copy(alpha = gold * 0.85f), MoPropGoldDark.copy(alpha = gold * 0.85f), corner = girth * 0.48f, drop = 3f)
        // Rows of kernels, and the toasted spots come up between them as it goes golden.
        for (row in -1..1) {
            for (k in 0..4) {
                val kernel = centre + Offset((k - 2f) * length * 0.17f + row * 2f, row * girth * 0.26f)
                drawCircle(MoPropYellowDark.copy(alpha = 0.6f), 1.8f * size, kernel)
                if ((k + row) % 3 == 0) drawCircle(MoPropWood.copy(alpha = gold * 0.8f), 2.4f * size, kernel + Offset(2f * size, 0f))
            }
        }
    }
}

/** A round streak: he crouches, shoots a spark off his tip, follows it up, jumps for joy when it bursts into a ring, and once more for us. */
private object OwnFireworks : MoAct("happy_own_fireworks", MoOccasion.Happy, intensity = MoIntensity.Strong) {
    private const val LAUNCH_SECONDS = 2.4f
    private val fistsTucked = MoArm(Offset(-4f, 26f), bend = 0.6f)
    private val colours = listOf(MoPropPink, MoPropSky, MoPropMint, MoPropGold, MoPropPurple)

    // Half way in at t = 0: the ring is already open in a corner and he is in the air, arms up.
    private fun launch(t: Float) = cycle(t, LAUNCH_SECONDS, offset = 0.5f)

    /** Which upper corner this launch bursts in; they take turns. */
    private fun corner(t: Float, v: MoVariant): Float {
        val evenLaunch = cycle(t, LAUNCH_SECONDS * 2f, offset = 0.25f) < 0.5f
        return if (evenLaunch == v.chance(50, salt = 3)) 1f else -1f
    }

    // Far enough into the corner that a full ring stays inside the frame and clear of his tip.
    private fun burst(corner: Float) = Offset(CENTRE + corner * 94f, 72f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val c = launch(t)
        val corner = corner(t, v)
        val spring = span(c, 0f, 0.05f)
        val crouch = if (c < 0.5f) 1f - spring else span(c, 0.85f, 1f)
        val cheer = span(c, 0.24f, 0.34f) * (1f - span(c, 0.76f, 0.86f))
        val leap = leap(c, 0.3f, 0.42f) + leap(c, 0.45f, 0.58f)
        // Down on bent legs before the first jump, between the two and after the second.
        val dip = bump(c, 0.24f, 0.3f) + bump(c, 0.42f, 0.45f) + bump(c, 0.58f, 0.68f)
        // The launch pulls him up on his toes.
        val tiptoe = spring * (1f - span(c, 0.12f, 0.24f))
        val foot = MoLeg(lift = 4f * leap, roll = -26f * tiptoe - 20f * leap)
        val eye = when {
            c >= 0.85f -> MoEye(shape = MoEyeShape.Shut)
            c < 0.3f -> MoEye(gaze = Offset(corner * 0.8f * (c / 0.3f), -0.9f), iris = 0.6f)
            else -> MoEye(shape = MoEyeShape.Star)
        }
        // The spark goes to the other corner every time, so in the crouch he is square on again.
        val atSpark = span(c, 0.04f, 0.16f) * (1f - span(c, 0.46f, 0.6f))
        val facing = corner * 34f * atSpark
        val figure = MoBodies.of(body)
        // His fists stay tucked through the wrap of the cycle and let go as he springs.
        val tucked = if (c < 0.5f) 1f - span(c, 0f, 0.1f) else crouch
        fun arm(side: Float): MoArm {
            val up = Offset(CENTRE + side * (figure.shoulderHalf + 32f), figure.shoulderY - 64f)
            return mix(mix(MoArm.Down, fistsTucked, tucked), MoArm(figure.reachTo(up, side, facing), bend = 0.3f), cheer)
        }
        val idle = moIdle(t, energy = 1.6f)
        return idle.copy(
            palette = MoPalettes.Golden,
            leftEye = eye,
            rightEye = eye,
            mouth = when {
                c >= 0.85f -> MoMouth.Smile(width = 12f)
                c < 0.3f -> MoMouth.Oh(size = 8f)
                else -> MoMouth.Beam
            },
            leftArm = arm(-1f),
            rightArm = arm(1f),
            legs = foot.both(),
            facing = facing,
            nod = -20f * atSpark,
            hips = Offset(0f, 7f * crouch + 5f * dip - 8f * tiptoe),
            // He gathers himself, springs, and the flame that shot up settles while the ring fades.
            squash = idle.squash + when {
                c >= 0.85f -> -0.07f * crouch
                c < 0.05f -> mix(-0.07f, 0.06f, spring)
                else -> 0.06f * (1f - span(c, 0.05f, 0.2f))
            },
            flare = when {
                c >= 0.85f -> -8f * crouch
                c < 0.05f -> mix(-8f, 26f, spring)
                else -> mix(26f, 6f, span(c, 0.05f, 0.3f)) * (1f - span(c, 0.3f, 0.85f))
            },
            offset = Offset(0f, -20f * leap),
            blinks = false,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val c = launch(t)
        if (c < 0.03f || c >= 0.3f) return
        val pose = pose(t, v, rig.body.kind)
        val corner = corner(t, v)
        // Up off the tip in a high lob, and over into the corner, which is no higher than he is when he is tall.
        val from = rig.tip + Offset(-4f, -10f)
        val over = pose.fromWorld(Offset(CENTRE + corner * 30f, -20f), rig.body)
        val to = pose.fromWorld(burst(corner), rig.body)
        fun at(progress: Float): Offset {
            val p = progress.coerceIn(0f, 1f)
            return mix(mix(from, over, p), mix(over, to, p), p)
        }
        val rise = (c - 0.03f) / 0.27f
        limb(at(rise - 0.2f), at(rise), MoSpark.copy(alpha = 0.6f), 6f)
        sparkle(at(rise), 13f, 1f, MoSpark)
    }

    // The ring belongs to the sky, not to him, so it does not hop when he does.
    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val c = launch(t)
        if (c < 0.3f) return
        val q = (c - 0.3f) / 0.7f
        val centre = burst(corner(t, v))
        val first = v.pick(colours.size, salt = 1)
        val count = 6 + 2 * v.pick(2, salt = 2)
        // Fast out of the bang and then hanging, sinking a little as it fades.
        val radius = 10f + 44f * (1f - (1f - q) * (1f - q) * (1f - q))
        val fade = 1f - q * q
        sparkle(centre, 24f, max(0f, 1f - q * 5f), MoPropMoon)
        for (index in 0 until count) {
            val angle = index * TURN / count + 0.3f
            val out = Offset(cos(angle), sin(angle))
            val colour = colours[(first + index % 2 * 2) % colours.size].copy(alpha = fade)
            val at = centre + out * radius + Offset(0f, 12f * q * q)
            limb(at - out * (radius * 0.4f * (1f - q)), at, colour.copy(alpha = fade * 0.7f), 4.5f)
            // Chunky to the end: they fade out more than they shrink.
            sparkle(at, 20f, 1f - 0.6f * q, colour)
        }
    }

    override val sparkles get() = false
}

/** A good week: a bright hoop swings round his base while his hips circle the other way, arms up out of its path. */
private object HulaHoop : MoAct("happy_hula_hoop", MoOccasion.Happy) {
    private const val TURN_SECONDS = 1.1f

    // How flat the hoop's circle looks from where we stand.
    private const val FLATTEN = 0.17f
    private const val STRIPES = 6
    private const val HOOP_WIDTH = 11f

    private val hoops = listOf(
        MoPropPink to MoPropPinkDark,
        MoPropBlue to MoPropBlueDark,
        MoPropGreen to MoPropGreenDark,
        MoPropPurple to MoPropPurpleDark,
    )

    /** Where round him the hoop touches: 0 is at his right side, a quarter turn is in front of him. */
    private fun touch(t: Float, v: MoVariant) = cycle(t, TURN_SECONDS) * TURN * if (v.chance(50, salt = 3)) 1f else -1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val a = touch(t, v)
        // His hips lead the hoop by a beat, and his tip swings the other way.
        val hips = cos(a + 0.6f)
        val showingOff = twitch(t, period = 4.4f, beat = 1.1f) > 0.5f
        val eye = if (showingOff) MoEye(gaze = Offset(0f, 0.3f)) else MoEye(shape = MoEyeShape.Happy)
        val idle = moIdle(t, energy = 1.3f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            mouth = if (showingOff) MoMouth.Grin(open = 0.7f) else MoMouth.TongueOut,
            leftArm = MoArm(Offset(34f + 4f * sin(a), -46f + 4f * cos(a)), bend = 0.6f),
            rightArm = MoArm(Offset(34f - 4f * sin(a), -46f - 4f * cos(a)), bend = 0.6f),
            // The heel his weight has left comes up.
            legs = MoLegs(MoLeg(roll = -16f * max(0f, hips)), MoLeg(roll = -16f * max(0f, -hips))),
            hips = Offset(7f * hips, 0f),
            sway = idle.sway - 10f * hips,
            squash = idle.squash + 0.01f * cos(2f * a),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val a = touch(t, v)
        val (bright, dark) = v.of(hoops, salt = 1)
        val striped = v.chance(40, salt = 2)

        // The hoop is wider than he is and hangs from the side it touches, so its centre circles him
        // on the far side of that touch, and it dips away from it.
        val waist = if (rig.body.kind == MoBodyKind.Low) 70f else 86f
        val radius = waist + 24f
        val centre = Offset(CENTRE - 20f * cos(a), rig.mouth.y + 30f + 3f * wave(t, 2.2f) - 20f * FLATTEN * sin(a))
        fun at(angle: Float) = centre + Offset(radius * cos(angle), radius * FLATTEN * sin(angle) - 8f * cos(angle - a))
        fun arc(from: Float, to: Float, steps: Int) = List(steps + 1) { at(mix(from, to, it / steps.toFloat())) }

        fun half(from: Float, colour: Color, stripe: Color) {
            polyline(colour, HOOP_WIDTH, arc(from, from + TURN / 2f, 24))
            if (!striped) return
            // The stripes travel round with the hoop. Half a turn is a whole number of stripe pairs,
            // so the wrap of the angle does not show.
            val pair = TURN / STRIPES
            val roll = (a * 0.5f).mod(pair)
            for (index in -1..STRIPES) {
                val start = max(roll + index * pair, from)
                val end = min(roll + index * pair + pair / 2f, from + TURN / 2f)
                if (end - start > 0.02f) band(stripe, HOOP_WIDTH, arc(start, end, 4))
            }
        }

        // The far half only shows where it sticks out beyond him; the near half lies across his belly.
        clipPath(rig.skin, clipOp = ClipOp.Difference) { half(TURN / 2f, dark, MoPropGrey) }
        half(0f, bright, MoPropWhite)
    }
}

/** A good week: he skips rope, hopping exactly as it passes under him, and every fourth turn he tucks both feet for a high one. */
private object SkippingRope : MoAct("happy_skipping_rope", MoOccasion.Happy) {
    private fun tempo(v: MoVariant) = v.between(0.7f, 0.95f, salt = 3)

    // Four turns make a round. Just past the top at t = 0: the rope arches high over his tip.
    private fun round(t: Float, v: MoVariant) = cycle(t, tempo(v) * 4f, offset = 0.01f)

    /** 0 with the rope straight up, 0.5 with it under his feet. It comes down in front of him. */
    private fun turn(t: Float, v: MoVariant) = (round(t, v) * 4f).mod(1f)

    private fun highHop(t: Float, v: MoVariant) = v.chance(75, salt = 4) && round(t, v) >= 0.75f

    /** How far off the floor he is: up exactly while the rope is in the lower half of its turn. */
    private fun lift(t: Float, v: MoVariant) = max(0f, -cos(turn(t, v) * TURN)) * if (highHop(t, v)) 27f else 16f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val r = turn(t, v)
        val a = r * TURN
        val high = highHop(t, v)
        val up = max(0f, -cos(a))
        val gather = bump(r, 0.13f, 0.25f)
        val landing = bump(r, 0.75f, 0.87f)
        // His elbows hang and his fists stand up, so that the handles lie across them.
        val wrist = MoArm(Offset(36f + 3f * sin(a), -8f - 4f * cos(a)), bend = 0.8f, thumb = 0f)
        val eye = if (high && up > 0.15f) MoEye(shape = MoEyeShape.Happy) else MoEye(gaze = Offset(0f, -0.8f * cos(a)))
        val tuck = MoLeg(lift = up * if (high) 14f else 8f, roll = -18f * up)
        val idle = moIdle(t, energy = 1.3f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            mouth = MoMouth.Grin(open = 0.7f),
            leftArm = wrist,
            rightArm = wrist,
            legs = tuck.both(),
            offset = Offset(0f, -lift(t, v)),
            squash = idle.squash + 0.04f * up - 0.02f * gather - 0.035f * landing,
            // His flame lags behind him: pressed down on the way up, streaming on the way down.
            flare = -12f * sin(a) * up + 6f * landing,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val r = turn(t, v)
        val a = r * TURN
        val colour = v.of(listOf(MoPropSky, MoPropPink, MoPropMint), salt = 1)
        val (handle, handleLedge) = v.of(listOf(MoPropRed to MoPropRedDark, MoPropYellow to MoPropYellowDark), salt = 2)

        val left = rig.leftHand + Offset(-20f, 0f)
        val right = rig.rightHand + Offset(20f, 0f)
        val hands = (left.y + right.y) / 2f
        // Its middle clears his tip at the top and brushes the floor at the bottom. Everything here
        // hops with him, so the floor is further down the higher he is.
        val above = hands - (rig.tip.y - 38f)
        val below = FEET - 1f + lift(t, v) - hands
        val middle = hands - cos(a) * (above + below) / 2f - cos(a) * cos(a) * (above - below) / 2f
        // A cubic hung from both hands passes through its middle when the controls sit a third further out.
        val control = (4f * middle - hands) / 3f
        val rope = Path().apply {
            moveTo(left.x, left.y)
            cubicTo(left.x, control, right.x, control, right.x, right.y)
        }
        val stroke = Stroke(width = 6.5f, cap = StrokeCap.Round)
        if (r < 0.5f) {
            drawPath(rope, colour, style = stroke)
        } else {
            // On its way up it is behind him: hidden by his body and legs, in sight again over his tip.
            val pose = pose(t, v, rig.body.kind)
            clipPath(rig.skin, clipOp = ClipOp.Difference) {
                clipPath(legs(rig.body, pose), clipOp = ClipOp.Difference) {
                    drawPath(rope, colour, style = stroke)
                }
            }
        }
        for ((hand, side) in listOf(rig.leftHand to -1f, rig.rightHand to 1f)) {
            val start = hand - Offset(side * 18f, 0f)
            val end = hand + Offset(side * 20f, 0f)
            limb(start + Offset(0f, 3f), end + Offset(0f, 3f), handleLedge, 10f)
            limb(start, end, handle, 10f)
            grip(rig, side)
        }
    }

    override val ownsTheFloor get() = true
}

/** A finished day: a beach ball bounces on the very top of his flame, now to one side and now to the other, and he shuffles after it. */
private object BeachBallOnTip : MoAct("happy_beach_ball_on_tip", MoOccasion.Happy, intensity = MoIntensity.Mild) {
    private const val RADIUS = 26f

    // How far his tip gives under the ball: the duck in the pose, as the rig's tip feels it.
    private const val DUCK = 8.6f

    // How far to either side of his place he goes, and how much further his tip leans that way.
    private const val REACH = 11f
    private const val LEAN = 5f
    private val wedges = listOf(MoPropRed, MoPropYellow, MoPropBlue, MoPropGreen, MoPropPink)

    // The tall body leaves little room under the top of the frame, so there the bounce is low and quick.
    private fun period(body: MoBodyKind) = if (body == MoBodyKind.Low) 1.3f else 1f

    /** 0 as the ball touches his tip and 0.5 at the top of its arc, which is where t = 0 is. */
    private fun bounce(t: Float, body: MoBodyKind) = cycle(t, period(body), offset = 0.5f)

    /** The side this bounce goes to. The next one comes back. */
    private fun heading(t: Float, body: MoBodyKind) = if (cycle(t, period(body) * 2f, offset = 0.25f) < 0.5f) 1f else -1f

    /** From -1 at the spot he starts this bounce from to 1 at the other, for a part of him that crosses over while [b] goes [from]..[to]. */
    private fun crossing(b: Float, from: Float, to: Float) = 2f * span(b, from, to) - 1f

    // He sees where the ball is going before he goes after it.
    private fun follow(b: Float) = crossing(b, 0.2f, 0.84f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val b = bounce(t, body)
        val heading = heading(t, body)
        val place = heading * follow(b)
        val touching = ease(1f - min(b, 1f - b) / 0.09f)
        val flick = bump(b, 0.05f, 0.25f)
        val balance = wave(t, period(body))
        val ball = heading * crossing(b, 0f, 0.4f)
        val eye = MoEye(gaze = Offset(0.3f * ball, -0.9f), iris = 0.7f)
        // Two steps to the side: the foot on that side first, then the other one after it.
        fun foot(side: Float): MoLeg {
            val from = if (side == heading) 0.2f else 0.54f
            val to = from + 0.3f
            return MoLeg(lift = 9f * bump(b, from, to), swing = side * heading * REACH * crossing(b, from, to))
        }
        val idle = moIdle(t, energy = 1.2f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Raised, lift = 3f),
            mouth = if (touching > 0.4f) MoMouth.TongueOut else MoMouth.Grin(open = 0.6f),
            leftArm = MoArm(Offset(36f, -14f + 5f * balance), bend = 0.2f, inFront = false),
            rightArm = MoArm(Offset(36f, -14f - 5f * balance), bend = 0.2f, inFront = false),
            legs = MoLegs(foot(-1f), foot(1f)),
            // All of his face goes with the ball.
            facing = 12f * ball,
            nod = -22f,
            hips = Offset(REACH * place, 0f),
            sway = idle.sway + LEAN * place,
            // The tip gives as the ball lands and flicks it back up. He stands a little low, for balance.
            flare = -10f * touching + 8f * flick,
            squash = idle.squash - 0.03f - 0.03f * touching,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val body = rig.body.kind
        val b = bounce(t, body)
        val arc = 4f * b * (1f - b)
        // As high as the variant likes, or as high as the frame allows over the tall body.
        val height = min(v.between(50f, 70f, salt = 2), rig.body.top - 2f * RADIUS - 4f)
        // The top of his flame sits beside the rig's tip: left of it when tall, right of it when low.
        val crownX = rig.tip.x + if (body == MoBodyKind.Low) 15f else -5f
        val landing = rig.body.top + DUCK
        // It flies straight across while he comes after it on his own time, and he is there when it lands.
        val ahead = heading(t, body) * (REACH + LEAN) * (2f * b - 1f - follow(b))
        val centre = Offset(crownX + ahead, landing - RADIUS - 1f - (height + DUCK) * arc)

        val direction = if (v.chance(50, salt = 3)) 1f else -1f
        val spin = cycle(t, 4.5f) * TURN * direction
        val first = v.pick(wedges.size, salt = 1)
        beachBall(centre, RADIUS, spin, List(3) { wedges[(first + it) % wedges.size] })
    }
}

/** A beach ball turned by [spin] radians: three [wedges] of colour on white that meet beside its middle. */
internal fun DrawScope.beachBall(centre: Offset, radius: Float, spin: Float, wedges: List<Color>) {
    val pole = centre + Offset(cos(spin), sin(spin)) * (radius * 0.4f)
    drawCircle(MoPropWhite, radius, centre)
    clipPath(Path().apply { addOval(Rect(centre, radius)) }) {
        for ((index, colour) in wedges.withIndex()) {
            val from = spin + index * TURN / 3f + TURN / 12f
            val to = from + TURN / 6f
            val wedge = Path().apply {
                moveTo(pole.x, pole.y)
                lineTo(pole.x + cos(from) * radius * 3f, pole.y + sin(from) * radius * 3f)
                lineTo(pole.x + cos(to) * radius * 3f, pole.y + sin(to) * radius * 3f)
                close()
            }
            drawPath(wedge, colour)
        }
        // Its ledge: a darker sliver along the bottom, wherever the ball has spun to.
        drawCircle(MoPropShadow, radius, centre + Offset(0f, radius * 1.75f))
    }
    drawCircle(MoPropWhite, radius * 0.2f, pole)
}

/** A finished day: a few balloons too many lift him just off the floor, and he looks down at the gap, delighted. */
private object BalloonLift : MoAct("happy_balloon_lift", MoOccasion.Happy, intensity = MoIntensity.Mild) {
    private val holding = MoArm(Offset(30f, -62f), bend = 0.25f, inFront = false)
    private val balloons = listOf(
        MoPropRed to MoPropRedDark,
        MoPropBlue to MoPropBlueDark,
        MoPropYellow to MoPropYellowDark,
        MoPropPurple to MoPropPurpleDark,
        MoPropGreen to MoPropGreenDark,
    )

    private fun side(v: MoVariant) = if (v.chance(50, salt = 5)) 1f else -1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val side = side(v)
        val glance = cycle(t, 6.8f)
        // He looks down at the gap for the first half, then up at the viewer, and back down.
        val down = 1f - span(glance, 0.50f, 0.58f) + span(glance, 0.95f, 1f)
        val eye = MoEye(gaze = Offset(0f, 0.8f * down))
        val balance = MoArm(Offset(43f, 6f + 6f * wave(t, 1.6f)), bend = 0.2f, inFront = false)
        val paddle = wave(t, 0.7f)
        val idle = moIdle(t)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (down > 0.5f) MoBrows(MoBrowKind.Raised, lift = 4f) else MoBrows(),
            mouth = if (down > 0.5f) MoMouth.Oh(size = 8f) else MoMouth.Grin(open = 0.8f),
            leftArm = if (side < 0f) holding else balance,
            rightArm = if (side > 0f) holding else balance,
            // His feet hang by their toes and tread the air.
            legs = MoLegs(MoLeg(lift = 5f + 5f * paddle, roll = -20f + 14f * paddle), MoLeg(lift = 5f - 5f * paddle, roll = -20f - 14f * paddle)),
            offset = Offset(0f, -v.between(16f, 28f, salt = 6) - 9f * pulse(t, 3.4f)),
            // He has a look on either side of him.
            facing = -14f * side * down * cos(glance * 2f * TURN),
            nod = (if (body == MoBodyKind.Low) 12f else 17f) * down,
            // He hangs from the hand that holds them, stretched a little by the pull.
            tilt = -3f * side + 1.5f * wave(t, 3.4f),
            squash = idle.squash + 0.02f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val side = side(v)
        val hand = if (side > 0f) rig.rightHand else rig.leftHand
        val count = 1 + v.pick(3, salt = 1)
        // A bunch over his hand, beside his tip and never over it, every second one a little higher.
        // A bigger bunch sits further in, so its outer balloon stays in the frame.
        val bunch = List(count) { index ->
            val spread = index - (count - 1) / 2f
            val nod = Offset(4f * wave(t + index, 2.1f), 3f * wave(t + index * 0.7f, 1.7f))
            hand + Offset(side * (spread * 24f - 6f * count), -134f - 18f * (index % 2)) + nod
        }
        bunch.forEach { at ->
            val knot = at + Offset(0f, 38f)
            curve(knot, Offset((knot.x + hand.x) / 2f + side * 6f, (knot.y + hand.y) / 2f + 8f), hand, MoPropGrey, 2.5f)
        }
        grip(rig, side)
        bunch.forEachIndexed { index, at ->
            val (colour, ledge) = v.of(balloons, salt = 2 + index)
            shape(ledge, at.x to at.y + 30f, at.x - 5.5f to at.y + 39f, at.x + 5.5f to at.y + 39f)
            oval(at + Offset(0f, 2.5f), 26f, 31f, ledge)
            oval(at - Offset(0f, 2.5f), 26f, 31f, colour)
            curve(at + Offset(-17f, -7f), at + Offset(-15f, -21f), at + Offset(-5f, -27f), MoPropWhite.copy(alpha = 0.7f), 4.5f)
        }
    }

    override val sparkles get() = false
}

internal val happyActs1: List<MoAct> = listOf(
    RoastedCorn,
    OwnFireworks,
    HulaHoop,
    SkippingRope,
    BeachBallOnTip,
    BalloonLift,
)
