package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoFoam
import de.nicolasmahn.momentum.core.ui.theme.MoGloss
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropBrown
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropLeaf
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropSnow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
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
import de.nicolasmahn.momentum.feature.mo.MoHold
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.breath
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.fading
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.polyline
import de.nicolasmahn.momentum.feature.mo.puff
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.seen
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.stayingPut
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Weekend, part one: the two days nothing is due, so he is free to potter about with sunglasses, a
 * bell, a flower, a cold drink, a beach ball and a grill. Each act is one loop, and the timing is
 * written as parts of that loop: `span` eases between two of them and `bell` is one soft bump.
 */

/** Eases from 0 to 1 while [p] runs from [from] to [to], and holds either end outside of that. */
private fun span(p: Float, from: Float, to: Float): Float = ease((p - from) / max(to - from, 0.001f))

/** One smooth bump: 1 at [x] = 0, down to 0 at -1 and 1, and 0 beyond. */
private fun bell(x: Float): Float = if (abs(x) < 1f) cos(x * PI.toFloat() / 2f).let { it * it } else 0f

/** A point [k] of the way along the quadratic that [curve] draws, for hanging things off a stem. */
private fun quadPoint(from: Offset, control: Offset, to: Offset, k: Float): Offset {
    val a = (1f - k) * (1f - k)
    return from * a + control * (2f * k * (1f - k)) + to * (k * k)
}

/** A unit vector from [from] to [to]; a zero distance would be a NaN pose, so it never divides by it. */
private fun aim(from: Offset, to: Offset): Offset = (to - from) / max((to - from).getDistance(), 0.001f)

/**
 * Sunglasses on a face with no nose or ears: they creep down until the top of both eyes peeks over
 * the rims, he pushes them back with one mitten, stands cool for a beat, and they start to slip again.
 */
private object WeekendSunglasses : MoAct(
    "weekend_sunglasses_with_no_nose",
    MoOccasion.Weekend,
    bodies = setOf(MoBodyKind.Tall),
    intensity = MoIntensity.Mild,
) {
    private const val PERIOD = 5.6f

    /** The loop read from the peek: cross-eyed at the rims, up at us, push, cool, slow slip. */
    private fun phase(t: Float) = cycle(t, PERIOD, offset = 0.18f)

    /** How far down his face they sit: 1 fully slipped, 0 just pushed back up. */
    private fun slide(p: Float) = 1f - span(p, 0.20f, 0.30f) + span(p, 0.55f, 1f)

    private fun pusherSide(v: MoVariant) = if (v.chance(50, salt = 3)) 1f else -1f

    /** The mitten is on the frame before it starts to rise at p 0.20, so it plainly does the pushing. */
    private fun push(p: Float) = span(p, 0.10f, 0.18f) * (1f - span(p, 0.32f, 0.40f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = phase(t)
        val s = pusherSide(v)
        val down = slide(p)
        // He squints down at the rims from the end of the slip, then looks up at us over them.
        val cross = if (p > 0.5f) span(p, 0.90f, 1f) else 1f - span(p, 0.08f, 0.14f)
        val up = span(p, 0.10f, 0.16f) * (1f - span(p, 0.20f, 0.26f))
        val cool = span(p, 0.30f, 0.38f) * (1f - span(p, 0.50f, 0.60f))
        // The mitten takes the frame by its outer edge. On the dark lens it is a red dot with no arm.
        val pusher = mix(MoArm.Down, MoArm(Offset(-20f, -32f + 28f * down), bend = 0.5f, hold = MoHold.Pinched), push(p))
        val gaze = Offset(0.6f * cross, 0.9f * cross - 0.6f * up)
        return moIdle(t).copy(
            leftEye = MoEye(gaze = gaze),
            rightEye = MoEye(gaze = Offset(-gaze.x, gaze.y)),
            brows = if (up > 0.5f) MoBrows(MoBrowKind.Raised, lift = 3f) else MoBrows(),
            mouth = if (cross > 0.5f) MoMouth.Flat(10f) else MoMouth.Smile(12f - up, 10f - 2f * up),
            leftArm = if (s < 0f) pusher else MoArm.Hip,
            rightArm = if (s > 0f) pusher else MoArm.Hip,
            armsInFront = true,
            flare = 6f * bell((p - 0.29f) / 0.05f),
            tilt = -s * 3f * cool,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = phase(t)
        // At the bottom of the slip the rims sit below the middle of his eyes and beside his mouth.
        val drop = Offset(0f, slide(p) * 28f)
        // No yellow: a yellow frame would vanish into his belly.
        val frame = v.of(listOf(MoPropRed, MoPropTeal, MoPropPink, MoPropSky), salt = 2)
        val round = v.chance(50, salt = 1)
        val leftToRight = v.chance(50, salt = 4)
        limb(rig.leftEye + drop + Offset(26f, -8f), rig.rightEye + drop + Offset(-26f, -8f), frame, 6f)
        listOf(rig.leftEye, rig.rightEye).forEachIndexed { index, eye ->
            val centre = eye + drop
            if (round) {
                drawCircle(frame, 28f, centre)
                drawCircle(MoPropInk, 24f, centre)
            } else {
                block(centre, 60f, 56f, frame, corner = 14f)
                block(centre, 52f, 48f, MoPropInk, corner = 11f)
            }
            // One glint crosses the lenses while he stands there being cool, the far one a beat late.
            val g = (p - 0.34f - index * 0.03f) / 0.20f
            if (g > 0f && g < 1f) {
                val gx = if (leftToRight) -14f + 28f * g else 14f - 28f * g
                val ink = MoGloss.copy(alpha = sin(PI.toFloat() * g))
                limb(centre + Offset(gx - 5f, 10f), centre + Offset(gx + 5f, -10f), ink, 5f)
            }
        }
        if (push(p) > 0.02f) grip(rig, pusherSide(v))
    }
}

/** Astride his bicycle he dings its bell, and the sound startles him every single time. */
private object WeekendOwnBell : MoAct("weekend_startled_by_his_own_bell", MoOccasion.Weekend, bodies = setOf(MoBodyKind.Tall)) {
    private const val PERIOD = 3.6f

    private fun bellSide(v: MoVariant) = if (v.chance(50, salt = 2)) 1f else -1f

    /** How far down the thumb has the striker, in the short flick that rings the bell. */
    private fun ding(p: Float) = bell((p - 0.425f) / 0.025f)

    /** A hand on its grip. */
    private val gripping = MoArm(Offset(4f, 26f), bend = 0.4f)

    /** The fright: 0 at both ends of its window, so nothing of it is left over. */
    private fun startle(p: Float) = if (p > 0.45f && p < 0.62f) sin(PI.toFloat() * (p - 0.45f) / 0.17f) else 0f

    private fun giggle(p: Float) = span(p, 0.62f, 0.70f) * (1f - span(p, 0.88f, 0.98f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = cycle(t, PERIOD, offset = 0.50f)
        val s = bellSide(v)
        val k = startle(p)
        val glee = giggle(p)
        val lean = span(p, 0f, 0.40f) * (1f - span(p, 0.45f, 0.55f))
        // The ring runs on through his tip and dies away long after the rest of him has settled.
        val ring = if (p > 0.45f && p < 0.80f) 1f - (p - 0.45f) / 0.35f else 0f
        // His head is down over the bell until it rings. The fright takes his face up, and then he laughs at himself with us.
        val atTheBell = 1f - span(p, 0.44f, 0.475f) + span(p, 0.90f, 1f)
        val eye = if (glee > 0.5f && p < 0.88f) {
            MoEye(shape = MoEyeShape.Happy)
        } else {
            MoEye(gaze = mix(Offset(0f, -0.1f), Offset(s * 0.6f, 0.9f), atTheBell), iris = 0.76f - 0.34f * k, scale = 1f + 0.12f * k, lidDrop = 0.2f * lean * (1f - k))
        }
        val facing = s * 17f * atTheBell
        // Behind him, or his shoulder would lie on the eye he turns to it.
        val holding = gripping.stayingPut(MoBodies.of(body), s, facing).copy(inFront = false)
        val free = mix(gripping, MoArm(Offset(40f, -40f), bend = 0.3f), k).stayingPut(MoBodies.of(body), -s, facing)
        val idle = moIdle(t, energy = 1.1f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (k > 0.25f) MoBrows(MoBrowKind.Raised, lift = 7f) else MoBrows(),
            mouth = if (glee > 0.05f) MoMouth.Grin(open = 0.75f * glee) else MoMouth.Oh(size = 5f + 7f * k),
            leftArm = if (s < 0f) holding else free,
            rightArm = if (s > 0f) holding else free,
            armsInFront = true,
            facing = facing,
            // No deeper, or the bell lies on his eye: from there on only his pupils go down to it.
            nod = 5f * atTheBell - 5f * k,
            legs = MoLeg(lift = 8f * k).both(),
            sway = idle.sway + wave(t, 0.09f) * 5f * ring,
            flare = 26f * k,
            squash = idle.squash + 0.04f * k + 0.02f * glee * pulse(t, 0.24f),
            offset = Offset(-s * 4f * k, -v.between(12f, 20f, salt = 4) * k),
            tilt = s * 1.5f * lean + glee * wave(t, 0.35f) * 2.5f,
            blinks = k < 0.05f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = cycle(t, PERIOD, offset = 0.50f)
        val s = bellSide(v)
        val (frame, frameDark) = v.of(
            listOf(MoPropTeal to MoPropTealDark, MoPropRed to MoPropRedDark, MoPropBlue to MoPropBlueDark, MoPropGreen to MoPropGreenDark),
            salt = 1,
        )
        // Seen from the front: a tyre between his feet, a fork, a lamp and a bar from hand to hand. The
        // bell alone could be anything with a dome; on a whole bicycle it can only be a bell.
        val bar = MoBodies.of(rig.body.kind).shoulderY + 26f
        val hub = Offset(CENTRE, FEET - 20f)
        block(Offset(CENTRE, FEET - 23f), 17f, 50f, MoPropGreyDark, corner = 8f)
        for (tread in 0..2) block(Offset(CENTRE, FEET - 36f + tread * 13f), 17f, 3f, MoPropCharcoal, corner = 1f)
        limb(hub - Offset(19f, 0f), hub + Offset(19f, 0f), MoPropSteel, 6f)
        for (x in listOf(-1f, 1f)) curve(hub + Offset(x * 14f, 0f), Offset(CENTRE + x * 15f, bar + 28f), Offset(CENTRE, bar + 20f), frame, 8f)
        limb(Offset(CENTRE, bar + 22f), Offset(CENTRE, bar), frameDark, 13f)
        for (x in listOf(-1f, 1f)) {
            curve(Offset(CENTRE, bar + 8f), Offset(CENTRE + x * 40f, bar + 10f), Offset(CENTRE + x * 74f, bar), MoPropSilver, 8f)
            limb(Offset(CENTRE + x * 74f, bar), Offset(CENTRE + x * 110f, bar), MoPropCharcoal, 13f)
        }
        val lamp = Offset(CENTRE, bar + 13f)
        drawCircle(frame, 14f, lamp)
        drawCircle(MoPropCream, 9.5f, lamp)

        // Pink on every bicycle: in the silver of the bar, what all this is about is one more fitting.
        val bell = Offset(CENTRE + s * 64f, bar - 7f)
        val lever = bell + Offset(s * 23f, -8f + 7f * ding(p))
        limb(bell + Offset(s * 8f, 0f), lever, MoPropSteel, 5f)
        drawCircle(MoPropGreyDark, 4.5f, lever)
        drawArc(MoPropPink, 180f, 180f, useCenter = true, topLeft = bell - Offset(20f, 20f), size = Size(40f, 40f))
        block(bell + Offset(0f, 1.5f), 43f, 7f, MoPropPinkDark, corner = 3f)
        drawCircle(MoPropPinkDark, 4f, bell + Offset(0f, -20f))
        curve(bell + Offset(-12f, -5f), bell + Offset(-11f, -12f), bell + Offset(-4f, -15f), MoPropWhite, 3.5f)
        grip(rig, -1f)
        grip(rig, 1f)

        // The ring stands right on the dome, tilted outward, and comes once his face is up from it: else it is in his eye.
        val out = (p - 0.45f) / 0.30f
        if (out <= 0f || out >= 1f) return
        val mid = -PI.toFloat() / 2f + s * 0.72f
        val half = 0.42f
        for (index in 0 until 2 + v.pick(2, salt = 3)) {
            val r = 29f + 5f * out + index * 8f
            curve(
                bell + Offset(cos(mid - half), sin(mid - half)) * r,
                bell + Offset(cos(mid), sin(mid)) * (r / cos(half)),
                bell + Offset(cos(mid + half), sin(mid + half)) * r,
                MoPropWhite.copy(alpha = span(out, 0f, 0.15f) * (1f - out)),
                5f,
            )
        }
    }
}

/**
 * The potted sunflower beside him has turned its face to him instead of the sky. He tests it by
 * leaning away with an eye on it, it bends after him a beat late, he looks at us whether we have seen that,
 * and he gives in, flattered, with a mitten at his cheek.
 */
private object WeekendSunflower : MoAct("weekend_sunflower_thinks_he_is_the_sun", MoOccasion.Weekend, intensity = MoIntensity.Mild) {
    private const val PERIOD = 6.4f

    /** How far he goes from it, and in how many sidesteps. */
    private const val DISTANCE = 33f
    private const val STEPS = 2

    /** 0 while they rest together, 1 while he holds himself away, and it rests at both ends. */
    private fun away(t: Float) = ease((pulse(t, PERIOD) - 0.25f) / 0.5f)

    /** How much of the way he has walked, over the same moments in which [away] turns from 0 to 1 and back. */
    private fun walked(t: Float): Float {
        val c = cycle(t, PERIOD)
        return ((if (c < 0.5f) c - 1f / 6f else 5f / 6f - c) * 6f).coerceIn(0f, 1f)
    }

    /** One of his feet: how much of the way it has [come], and how far [up] it is in the middle of a step. */
    private class Foot(val come: Float, val up: Float)

    /** The far foot takes the first half of every sidestep and the near one follows in the second. */
    private fun foot(walked: Float, near: Boolean): Foot {
        val step = (walked * STEPS).toInt().coerceAtMost(STEPS - 1)
        val q = ((walked * STEPS - step) * 2f - if (near) 1f else 0f).coerceIn(0f, 1f)
        return Foot(come = (step + ease(q)) / STEPS, up = sin(q * PI.toFloat()))
    }

    private fun potSide(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = potSide(v)
        val a = away(t)
        val far = foot(walked(t), near = false)
        val near = foot(walked(t), near = true)
        val between = (far.come + near.come) / 2f
        val farLeg = MoLeg(lift = 8f * far.up, swing = DISTANCE * (far.come - between))
        val nearLeg = MoLeg(lift = 8f * near.up, swing = DISTANCE * (between - near.come))
        val idle = moIdle(t, energy = 0.8f)
        // Once it has bent after him.
        val glance = track(cycle(t, PERIOD), 0.46f to 0f, 0.51f to 1f, 0.62f to 1f, 0.67f to 0f)
        val eye = if (a > 0.12f) MoEye(gaze = Offset(s * 0.5f, -0.3f) * (1f - glance)) else MoEye(shape = MoEyeShape.Happy)
        val lowered = span(a, 0.05f, 0.20f)
        // The hand on his cheek is warm: there the cold tip of his mitten would be a dark spot on his face.
        // It goes behind him, on the side he turns to, only once it hangs beside him.
        val cheek = mix(MoArm.Cheek, MoArm.Down, lowered).copy(inFront = lowered < 0.85f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (a > 0.12f) MoBrows(MoBrowKind.Raised, lift = 2f, skew = 6f) else MoBrows(),
            mouth = if (a > 0.12f) MoMouth.Flat(9f) else MoMouth.Smile(18f, 16f),
            leftArm = if (s < 0f) cheek else MoArm.Down,
            rightArm = if (s > 0f) cheek else MoArm.Down,
            facing = s * mix(27f * a, 10f, glance),
            nod = -5f * a * (1f - glance),
            legs = if (s > 0f) MoLegs(farLeg, nearLeg) else MoLegs(nearLeg, farLeg),
            squash = idle.squash + 0.015f * (1f - a),
            offset = Offset(s * (3f - DISTANCE * between), 0f),
            // At rest he leans a little into it, which is what makes pulling away read as a test.
            tilt = s * (2f - 8f * a),
        )
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val s = potSide(v)
        // Half a second behind him, which is what makes it look like it is following and not posing. It
        // makes room as soon as he turns back, or he would walk his eye into it.
        val lag = min(away(t - 0.5f), away(t - 0.12f))
        val px = CENTRE + s * 124f
        val petal = v.of(listOf(MoPropYellow, MoPropGold, MoPropOrange), salt = 2)
        val (pot, potLedge) = v.of(
            listOf(
                MoPropTeal to MoPropTealDark,
                MoPropRed to MoPropRedDark,
                MoPropBlue to MoPropBlueDark,
                MoPropPurple to MoPropPurpleDark,
            ),
            salt = 3,
        )
        floorShadow(px, 34f, MoPropShadow)
        val root = Offset(px, FEET - 52f)
        val bend = Offset(px + s * 6f, 330f)
        // It comes after him as far as his eye lets it: he looks right at it.
        val head = Offset(px - s * (8f + 22f * lag), 251f + 16f * lag)
        if (v.chance(25, salt = 5)) {
            val bud = Offset(px + s * (10f + 10f * lag), 316f)
            curve(root, Offset(px + s * 14f, 356f), bud, MoPropGreen, 6f)
            drawCircle(MoPropGreenDark, 11f, bud)
            drawCircle(petal, 7f, bud)
        }
        curve(root, bend, head, MoPropGreen, 9f)
        for (index in 0 until 1 + v.pick(2, salt = 4)) {
            val at = quadPoint(root, bend, head, (index + 1) / 3f)
            val leafSide = if (index % 2 == 0) s else -s
            oval(at + Offset(leafSide * 13f, 2f * twitch(t, 3.1f, 0.3f, offset = index * 0.4f)), 18f, 8f, MoPropLeaf)
        }
        for (index in 0 until 12) {
            val angle = index / 12f * 2f * PI.toFloat()
            drawCircle(petal, 10f, head + Offset(cos(angle), sin(angle)) * 24f)
        }
        drawCircle(petal, 22f, head)
        // The dark face is off-centre toward him, so it is plain who it is looking at.
        drawCircle(MoPropBrown, 17f, head + Offset(-s * (5f + 3f * lag), 0f))
        chunk(Offset(px, FEET - 24f), 56f, 44f, pot, potLedge, corner = 10f)
        block(Offset(px, FEET - 48f), 66f, 12f, pot, corner = 6f)
    }

    override val ownsTheFloor get() = true
}

/** One long greedy pull on the straw, and then the cold hits him right between the eyes. */
private object WeekendBrainFreeze : MoAct("weekend_brain_freeze", MoOccasion.Weekend, bodies = setOf(MoBodyKind.Tall)) {
    private const val PERIOD = 6.0f

    /** How far his mittens are from the middle of the cup. */
    private const val CUP_HALF = 32f

    private fun phase(t: Float) = cycle(t, PERIOD, offset = 0.15f)

    /** The freeze itself, eased to 0 at both ends of its window so nothing of it accumulates. */
    private fun freeze(p: Float) = span(p, 0.38f, 0.46f) * (1f - span(p, 0.56f, 0.62f))

    // He breaks contact with the straw just before his jaw clenches, and has it back at his lips before he sips again.
    private fun pullAway(p: Float) = span(p, 0.34f, 0.40f) * (1f - span(p, 0.90f, 0.96f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = phase(t)
        val k = freeze(p)
        val suspicion = span(p, 0.78f, 0.86f)
        // His eyes fall shut again before the shut arc replaces them, so nothing snaps.
        val closing = span(p, 0.88f, 0.94f)
        val shut = p < 0.36f || p > 0.94f
        // He breathes the cold out to the side, and then he eyes the cup.
        val exhaling = track(p, 0.59f to 0f, 0.65f to 1f, 0.73f to 1f, 0.80f to 0f)
        val distrust = span(p, 0.75f, 0.83f) * (1f - span(p, 0.89f, 0.96f))
        val figure = MoBodies.of(body)
        val facing = 29f * exhaling + 9f * distrust
        val cup = Offset(CENTRE + 10f * distrust, figure.shoulderY + 54f + 12f * pullAway(p))
        fun hold(side: Float) = MoArm(figure.reachTo(cup + Offset(side * CUP_HALF, 0f), side, facing), bend = 0.3f)
        val eye = if (shut) {
            MoEye(shape = MoEyeShape.Shut)
        } else {
            MoEye(open = 1f - 0.78f * k, lid = 0.5f * k, gaze = Offset(0.3f * distrust, 0.9f * suspicion), lidDrop = 0.35f * suspicion + 0.55f * closing)
        }
        val idle = moIdle(t, energy = 0.8f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = when {
                k > 0.3f -> MoBrows(MoBrowKind.Worried, lift = 2f)
                p > 0.62f && p < 0.80f -> MoBrows(MoBrowKind.Raised, lift = 4f)
                else -> MoBrows()
            },
            mouth = when {
                k > 0.3f -> MoMouth.Gritted
                p > 0.62f && p < 0.78f -> MoMouth.Oh(size = 6f)
                p > 0.78f && p < 0.94f -> MoMouth.Flat(9f)
                else -> MoMouth.Whistle
            },
            leftArm = hold(-1f),
            rightArm = hold(1f),
            armsInFront = true,
            facing = facing,
            nod = 12f * distrust,
            // The sucking rhythm divides the period exactly, so it carries over the seam.
            squash = idle.squash + 0.015f * pulse(t, 0.5f) - 0.03f * k,
            flare = -10f * k,
            shake = wave(t, 0.07f) * 1.6f * k,
            tilt = -4f * (suspicion - span(p, 0.92f, 1f)),
            blinks = false,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = phase(t)
        val k = freeze(p)
        val (cup, cupLedge) = v.of(
            listOf(
                MoPropRed to MoPropRedDark,
                MoPropTeal to MoPropTealDark,
                MoPropPink to MoPropPinkDark,
                MoPropBlue to MoPropBlueDark,
            ),
            salt = 1,
        )
        val c = (rig.leftHand + rig.rightHand) / 2f + Offset(0f, -4f)
        // Orange or lime: a lemon would be the colour of his own belly and vanish into it.
        val slice = if (v.chance(50, salt = 3)) MoPropOrange else MoPropGreen
        drawCircle(slice, 13f, c + Offset(-26f, -32f))
        drawCircle(MoPropCream, 8f, c + Offset(-26f, -32f))
        chunk(c, 52f, 58f, cup, cupLedge, corner = 10f)
        block(c + Offset(0f, -33f), 58f, 11f, MoPropWhite, corner = 5f)

        // The straw leaves the lid and ends on the ring of his pursed mouth, until the cold sends him off it.
        val strawFoot = c + Offset(14f, -36f)
        val away = pullAway(p)
        val strawBend = mix(rig.mouth + Offset(13f, 14f), strawFoot + Offset(4f, -10f), away)
        val strawTip = mix(rig.mouth + Offset(10f, 6f), strawFoot + Offset(14f, -16f), away)
        val strawInk = v.of(listOf(MoPropWhite, MoPropMint, MoPropSky), salt = 2)
        polyline(strawInk, 5f, listOf(strawFoot, strawBend, strawTip))
        grip(rig, -1f)
        grip(rig, 1f)
        val sipping = (1f - span(p, 0.32f, 0.40f) + span(p, 0.94f, 1f)).coerceIn(0f, 1f)
        for (index in 0..1) {
            val u = cycle(t, 0.6f, offset = index * 0.5f)
            drawCircle(MoPropWhite.copy(alpha = 0.7f * sipping), 4.5f, quadPoint(strawFoot, strawBend, strawTip, u))
        }

        // Frost stars popping off his tip, in place of Blazing's gold ones.
        if (k > 0.01f) {
            for (index in 0 until 1 + v.pick(2, salt = 4)) {
                val out = ((p - 0.38f) / 0.24f + index * 0.4f).mod(1f)
                sparkle(rig.tip + Offset((index * 2 - 1) * 36f, -4f - out * 24f), 14f * (1f - out), 1f, MoPropSky.copy(alpha = k))
            }
        }
        val mist = span(p, 0.62f, 0.78f)
        breath(rig.mouth + Offset(0f, 4f), rig.mouth + Offset(100f, -8f), t, sin(PI.toFloat() * mist), MoPropSnow)
    }

    override val sparkles get() = false
}

/** His breath is his fire, so blowing up a beach ball costs him a size every puff, and then he is dizzy. */
private object WeekendBeachBall : MoAct("weekend_blowing_up_the_beach_ball", MoOccasion.Weekend, bodies = setOf(MoBodyKind.Tall)) {
    private const val PERIOD = 6.4f

    /** How much of the period is spent blowing, before the dizzy spell and the shake-off. */
    private const val BLOWING = 0.60f

    /** He stands to the left of the middle: turned to it, he has all of the ball before his face. */
    private const val STANDS_ASIDE = 10f

    /** The offset lands t = 0 in the middle of the second blow whether there are three puffs or four. */
    private fun phase(t: Float) = cycle(t, PERIOD, offset = 0.24f)

    private fun puffs(v: MoVariant) = 3 + v.pick(2, salt = 2)

    /** How full the ball is, a quarter at both ends of the loop: each blow adds a step, the sag takes it all back. */
    private fun fill(p: Float, n: Int): Float {
        if (p >= BLOWING) return 1f - 0.75f * span(p, 0.66f, 0.98f)
        val step = BLOWING / n
        val index = (p / step).toInt().coerceIn(0, n - 1)
        return 0.25f + 0.75f * (index + ease((p - index * step) / step / 0.65f)) / n
    }

    /** 1 while he is blowing out, 0 while he draws the next breath; 0 at the start and end of every puff. */
    private fun blow(p: Float, n: Int): Float {
        if (p >= BLOWING) return 0f
        val step = BLOWING / n
        val q = (p / step).let { it - it.toInt() }
        return span(q, 0.02f, 0.18f) * (1f - span(q, 0.60f, 0.72f))
    }

    private fun dizzy(p: Float) = span(p, 0.60f, 0.66f) * (1f - span(p, 0.86f, 0.92f))

    private fun radius(f: Float) = 16f + 24f * f

    /** How limp it still is: a flat bag at a quarter full, a proper ball when it is round. */
    private fun squeeze(f: Float) = 0.7f + 0.3f * f

    /** Where the ball goes from his lips while he is dizzy: out beside him, so that all of him is seen reeling. */
    private val letGo = Offset(34f, 18f)

    private fun centre(mouth: Offset, f: Float, dizzy: Float): Offset {
        val r = radius(f)
        // Kept low and out from the mouth ring, so it never creeps under his eye at full size.
        return mouth + Offset(20f + r, 8f + r * 0.5f) + letGo * dizzy
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = phase(t)
        val n = puffs(v)
        val f = fill(p, n)
        val out = blow(p, n)
        val spin = dizzy(p)
        // Between the puffs he is filling himself back up, which is also how the loop closes.
        val breath = (1f - out) * (1f - span(p, 0.58f, 0.64f) + span(p, 0.96f, 1f)).coerceIn(0f, 1f)
        val wobble = if (v.chance(50, salt = 4)) 1f else -1f
        val shiver = span(p, 0.86f, 0.90f) * (1f - span(p, 0.94f, 1f))
        val figure = MoBodies.of(body)
        // The dizzy spell is for us.
        val away = 1f - span(p, 0.60f, 0.66f) + span(p, 0.86f, 0.97f)
        val facing = 36f * away
        val nod = 5f * out
        val lips = figure.seen(figure.mouth, half = 6f, facing, nod).at
        // From below: a mitten is as big as the ball is at first, and would hide it from the front.
        // Turned to it he carries it on his forearm, or the ball would hide all of the arm but the mitten.
        val under = centre(lips, f, spin) + Offset(radius(f) * mix(0.45f, 0f, away), radius(f) * squeeze(f) * mix(0.6f, 1f, away) + 8f)
        val grip = under.copy(y = under.y.coerceAtMost(FEET - 8f))
        // Dizzy, he staggers from one foot to the other, less and less, until his head clears.
        val reeling = ((p - 0.60f) / 0.30f).coerceIn(0f, 1f)
        val stagger = wobble * sin(reeling * 4f * PI.toFloat()) * (1f - reeling * reeling * reeling) * spin
        val idle = moIdle(t)
        val eye = if (spin > 0.5f) MoEyeShape.Spiral else MoEyeShape.Round
        return idle.copy(
            leftEye = MoEye(shape = eye, gaze = Offset(0.5f, 0.6f), iris = 0.76f - 0.1f * breath),
            rightEye = MoEye(shape = eye, gaze = Offset(0.5f, 0.6f), iris = 0.76f - 0.1f * breath),
            brows = if (out > 0.4f) MoBrows(MoBrowKind.Flat) else MoBrows(),
            mouth = when {
                out > 0.5f -> MoMouth.Whistle
                spin > 0.5f -> MoMouth.Wavy
                else -> MoMouth.Oh(size = 6f + breath)
            },
            leftArm = mix(MoArm.Hip, MoArm(Offset(26f, -10f + wave(t, 0.5f) * 6f), bend = 0.1f), spin),
            rightArm = MoArm(figure.reachTo(grip, side = 1f, facing), bend = mix(0.6f, -0.5f, away)),
            facing = facing,
            nod = nod,
            offset = Offset(-STANDS_ASIDE, 0f),
            squash = idle.squash - 0.05f * out + 0.04f * breath,
            flare = -8f * out + 12f * breath,
            legs = MoLegs(MoLeg(lift = 10f * max(stagger, 0f)), MoLeg(lift = 10f * max(-stagger, 0f)), turned = 0f),
            hips = Offset(9f * stagger, 0f),
            tilt = 5f * stagger,
            shake = wave(t, 0.08f) * 2f * shiver,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = phase(t)
        val n = puffs(v)
        val f = fill(p, n)
        val sag = dizzy(p)
        val r = radius(f)
        val b = centre(rig.mouth, f, sag)
        val colours = v.of(
            listOf(
                // No red and no orange: a wedge in his own colour is a piece missing from the ball.
                listOf(MoPropPink, MoPropGreen, MoPropBlue),
                listOf(MoPropPurple, MoPropTeal, MoPropPink),
                listOf(MoPropBlue, MoPropGreen, MoPropPurple),
            ),
            salt = 1,
        )
        withTransform({ scale(1f, squeeze(f), b) }) {
            drawCircle(MoPropWhite, r, b)
            colours.forEachIndexed { index, colour ->
                val from = index * 120f - 30f
                val rim = (0..5).map { step ->
                    val angle = (from + step * 12f) * PI.toFloat() / 180f
                    (b.x + cos(angle) * r) to (b.y + sin(angle) * r)
                }
                shape(colour, *(listOf(b.x to b.y) + rim).toTypedArray())
            }
            drawCircle(MoPropWhite, r * 0.2f, b)
        }
        grip(rig, 1f)

        // The valve comes away with the ball when he lets the air out.
        val tip = rig.mouth + Offset(14f, 5f) + letGo * sag
        val dir = aim(b, tip)
        limb(b + Offset(dir.x * r, dir.y * r * squeeze(f)), tip, MoPropWhite, 6f)
        val escaping = span(p, 0.64f, 0.70f) * (1f - span(p, 0.94f, 1f))
        if (escaping <= 0f) return
        val drift = if (v.chance(50, salt = 3)) Offset(0.7f, -0.7f) else Offset(1f, 0f)
        for (index in 0..2) {
            val away = cycle(t, 0.7f, offset = index / 3f)
            puff(tip + drift * (away * 34f), 4f + 3f * away, MoFoam.copy(alpha = 0.8f * escaping * (1f - away)))
        }
    }

    override val sparkles get() = false
}

/**
 * One patty off the grate, a hang at the top of its arc, a catch on the spatula, and then he beams
 * at us with the spatula up.
 */
private object WeekendTheFlip : MoAct("weekend_the_flip", MoOccasion.Weekend, bodies = setOf(MoBodyKind.Tall)) {
    private const val PERIOD = 4.4f

    // He stands aside, which is what lets the grill stand clear of him: the food and the spatula
    // then read against the dark ground and not against his body.
    private const val STANDS_ASIDE = 40f

    /** How far the middle of the grill is from the middle of the picture. */
    private const val GRILL = 121f

    /** The top of the grate. */
    private const val GRATE = 348f

    /** How far from the middle of the grill each thing on it lies. */
    private const val PLACE = 17f

    private const val FLIGHT = 96f

    /** From his fist to the blade. */
    private const val HANDLE = 34f

    /** How far the blade lifts what lies on it. */
    private const val BLADE = 4f

    private fun phase(t: Float) = cycle(t, PERIOD, offset = 0.52f)

    private fun grillSide(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun grillX(v: MoVariant) = CENTRE + grillSide(v) * GRILL

    /** How far through its flight the food is: 0 as it leaves the spatula, 1 as it lands on it. */
    private fun flight(p: Float) = ((p - 0.36f) / 0.34f).coerceIn(0f, 1f)

    /** How high the food is, on a quartic arc, so it hangs at the top a beat too long. */
    private fun height(p: Float): Float {
        val u = flight(p)
        if (u <= 0f || u >= 1f) return 0f
        val e = 2f * u - 1f
        return 1f - e * e * e * e
    }

    /** While the spatula is down at the grate, level, and not up where its blade faces us. */
    private fun working(p: Float) = span(p, 0.18f, 0.26f) * (1f - span(p, 0.78f, 0.86f))

    /** While the blade is under the food and not short of it. */
    private fun slid(p: Float) = span(p, 0.26f, 0.30f) * (1f - span(p, 0.75f, 0.78f))

    /**
     * How far above the grate he holds the blade: up with the flick that throws the food, then
     * half as high to catch it, and down again to set it on the grate.
     */
    private fun raise(p: Float) = 16f * span(p, 0.30f, 0.36f) - 8f * span(p, 0.36f, 0.46f) - 8f * span(p, 0.70f, 0.75f)

    /**
     * How far above the grate the food is carried: on the blade, which lifts it by its own
     * thickness as it slides under, or along the line its flight starts and ends on.
     */
    private fun carried(p: Float) =
        if (p > 0.36f && p < 0.70f) BLADE + mix(16f, 8f, flight(p)) else raise(p) + BLADE * slid(p)

    private fun pride(p: Float) = span(p, 0.78f, 0.86f) * (1f - span(p, 0.94f, 1f))

    /** He turns to us while it hangs, which is the whole point of holding it up there, and back in time to catch it. */
    private fun glance(p: Float): Float {
        val u = flight(p)
        return span(u, 0.24f, 0.42f) * (1f - span(u, 0.60f, 0.78f))
    }

    /** At the ready beside the grill, with the blade up where we can see it. */
    private val ready = MoArm(Offset(28f, -24f), bend = 0.3f)

    /** His hand above the near edge of the grate, over the handle, the blade level and short of the food. */
    private val poised = MoArm(Offset(25f, -19f), bend = -0.5f)

    /** The same, with the blade slid under the food. */
    private val under = MoArm(Offset(34f, -19f), bend = -0.5f)

    private fun spatulaArm(p: Float): MoArm {
        val atTheGrate = mix(poised, under, slid(p)).let { it.copy(reach = it.reach - Offset(0f, raise(p))) }
        return mix(mix(ready, atTheGrate, working(p)), MoArm.Up, pride(p))
    }

    /** Which way the spatula points from his fist, in degrees: 0 straight down, 180 straight up, outward in between. */
    private fun pointing(p: Float) = mix(mix(150f, 0f, working(p)), 145f, pride(p))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = phase(t)
        val s = grillSide(v)
        val h = height(p)
        val proud = pride(p)
        val atUs = glance(p)
        val toUs = max(atUs, proud)
        val gaze = mix(Offset(s * 0.4f, 0.7f - 1.4f * h), Offset.Zero, toUs)
        val facing = s * mix(32f, 12f, toUs)
        val figure = MoBodies.of(body)
        val turning = spatulaArm(p).stayingPut(figure, s, facing)
        val resting = MoArm.Hip.stayingPut(figure, -s, facing)
        val idle = moIdle(t, energy = 1.1f)
        // Rocking on his toes while he holds it up for us.
        val toes = proud * pulse(t, 0.7f)
        val foot = MoLeg(roll = -24f * toes)
        return idle.copy(
            leftEye = MoEye(gaze = gaze),
            rightEye = MoEye(gaze = gaze),
            brows = when {
                proud > 0.4f -> MoBrows(MoBrowKind.Raised, lift = 5f)
                atUs > 0.4f -> MoBrows(MoBrowKind.Raised, lift = 4f)
                else -> MoBrows()
            },
            mouth = when {
                proud > 0.4f -> MoMouth.Beam
                p > 0.30f && p < 0.78f -> MoMouth.Oh(size = 6f)
                else -> MoMouth.Smile(14f, 10f)
            },
            leftArm = if (s < 0f) turning else resting,
            rightArm = if (s > 0f) turning else resting,
            sway = idle.sway + s * 6f * h,
            flare = 10f * h,
            squash = idle.squash + 0.03f * bell((p - 0.33f) / 0.03f) - 0.02f * bell((p - 0.73f) / 0.03f),
            // Half turned to the grill the whole time: only the rest of him comes round to us.
            legs = foot.both().copy(turned = s * 0.3f),
            facing = facing,
            nod = mix(mix(9f, -12f, h), 0f, toUs),
            offset = Offset(-s * STANDS_ASIDE, 0f),
            hips = Offset(0f, -6f * toes),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val gx = grillX(v)
        val (kettle, kettleLedge) = v.of(
            listOf(
                MoPropCharcoal to MoPropInk,
                MoPropRed to MoPropRedDark,
                MoPropTeal to MoPropTealDark,
            ),
            salt = 2,
        )
        floorShadow(gx, 40f, MoPropShadow)
        for (leg in listOf(0f, -22f, 22f)) {
            limb(Offset(gx + leg, GRATE + 34f), Offset(gx + leg * 1.4f, FEET), MoPropGreyDark, 6f)
        }
        val rim = GRATE + 8f
        drawPath(bowl(gx, rim + 5f), kettleLedge)
        drawPath(bowl(gx, rim), kettle)
        block(Offset(gx, rim), 78f, 8f, kettle, corner = 4f)
        // Three bars, so the grate reads as a grate and not as one stray line.
        for (bar in 0..2) {
            limb(Offset(gx - 35f, GRATE + 2f + bar * 4f), Offset(gx + 35f, GRATE + 2f + bar * 4f), MoPropGrey, 3f)
        }
        // Steam only: nothing near him burns, so the grill never has a flame of its own.
        for (index in 0..1) {
            val rise = cycle(t, 2.6f, offset = index * 0.5f)
            val at = Offset(gx + (index - 0.5f) * 30f + 4f * sin(rise * 5f + index), GRATE - 10f - rise * 48f)
            // It goes by getting smaller: fading out, it would pass through a grey that reads as
            // soot on his dark ground.
            val size = (4f + 5f * rise) * (1f - ease((rise - 0.65f) / 0.35f))
            // As one shape: three circles each at their own alpha show where they overlap.
            fading(0.85f * ease(rise / 0.12f), Rect(at, size * 2f + 1f)) { puff(at, size, MoPropSnow) }
        }
    }

    /** The kettle's bowl: flat at the [rim], round underneath. */
    private fun bowl(gx: Float, rim: Float) = Path().apply {
        moveTo(gx - 36f, rim)
        lineTo(gx + 36f, rim)
        cubicTo(gx + 36f, rim + 24f, gx + 20f, rim + 34f, gx, rim + 34f)
        cubicTo(gx - 20f, rim + 34f, gx - 36f, rim + 24f, gx - 36f, rim)
        close()
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = phase(t)
        val s = grillSide(v)
        val fist = if (s > 0f) rig.rightHand else rig.leftHand
        val degrees = pointing(p)
        val along = (degrees * PI.toFloat() / 180f).let { Offset(s * sin(it), cos(it)) }
        // Up, the blade faces us. Down at the grate it lies level, as a turner does, and we see it
        // as we see the food, from a little above: a blade that faced us there would be hidden by
        // the food lying on it.
        val level = ease((125f - degrees) / 60f)
        val neck = fist + along * HANDLE
        // Up, its end stays inside his fist, or it is a spot on his wrist.
        limb(fist - along * mix(9f, 15f, level), fist + along * 20f, MoPropWood, 7f)
        limb(fist + along * 20f, neck, MoPropSteel, 4f)
        val blade = neck + mix(along * 9f, Offset(s * 19f, 0f), level)
        // The throw tips its far end up.
        val throwing = bell((p - 0.35f) / 0.03f)
        withTransform({ rotate(s * ((180f - degrees) * (1f - level) - 14f * throwing), blade) }) {
            val width = mix(25f, 38f, level)
            val height = mix(19f, 7f, level)
            chunk(blade, width, height, MoPropSteel, MoPropGreyDark, corner = mix(5f, 3f, level), drop = 3f)
            for (slot in -1..1) {
                val at = blade + Offset(slot * width * 0.2f, -1.5f)
                limb(at - Offset(0f, height * 0.2f), at + Offset(0f, height * 0.2f), MoPropGreyDark, 2.5f)
            }
        }
        grip(rig, s)
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val p = phase(t)
        val s = grillSide(v)
        val gx = grillX(v)
        val kind = v.pick(3, salt = 3)
        // Nothing too dark: on his night-blue ground a brown patty would be a hole in the air.
        val food = listOf(MoPropWood, MoPropRed, MoPropYellow)[kind]
        val rest = Offset(gx - s * PLACE, GRATE - 6f)
        if (v.chance(50, salt = 5)) item(Offset(gx + s * PLACE, GRATE - 6f), kind, 0f, food, 0f)
        val turns = 2 + v.pick(2, salt = 4)
        item(rest + Offset(0f, -FLIGHT * height(p) - carried(p)), kind, abs(sin(PI.toFloat() * turns * flight(p))), food, bell((p - 0.72f) / 0.03f))
        // It sizzles as it meets the grate again.
        val set = (p - 0.74f) / 0.12f
        if (set > 0f && set < 1f) {
            // From between the two places, so the spatula he pulls away does not pass through it.
            val at = Offset(gx + s * (16f * set - 4f), GRATE - 14f - 26f * set)
            val size = (5f + 6f * set) * (1f - ease((set - 0.55f) / 0.45f))
            fading(0.85f * ease(set / 0.15f), Rect(at, size * 2f + 1f)) { puff(at, size, MoPropSnow) }
        }
    }

    /** The patty, sausage or corn cob, thin edge-on at the top of each turn and flat again on landing. */
    private fun DrawScope.item(centre: Offset, kind: Int, spin: Float, colour: Color, squash: Float) {
        // Even flat on the grate it keeps some thickness, or the turn would read as a stray bar.
        val half = when (kind) {
            0 -> 7f + 8f * spin
            1 -> 5.5f + 3f * spin
            else -> 6.5f + 5f * spin
        }
        val width = 16f + 3f * squash
        oval(centre + Offset(0f, 2f), width, half, MoPropBrown)
        oval(centre, width, half, colour)
        if (kind == 2) {
            for (column in -2..2) for (row in -1..1) {
                oval(centre + Offset(column * 5f, row * half * 0.43f), 1.9f, half * 0.14f, MoPropGoldDark)
            }
        } else {
            for (dx in listOf(-6.5f, 0f, 6.5f)) {
                limb(centre + Offset(dx - 2f, half * 0.45f), centre + Offset(dx + 2f, -half * 0.45f), MoPropBrown, 2.5f)
            }
        }
    }

    override val ownsTheFloor get() = true
}

internal val weekendActs1: List<MoAct> = listOf(
    WeekendSunglasses,
    WeekendOwnBell,
    WeekendSunflower,
    WeekendBrainFreeze,
    WeekendBeachBall,
    WeekendTheFlip,
)
