package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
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
import de.nicolasmahn.momentum.core.ui.theme.MoPropMoon
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWater
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellowDark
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
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.MoTempers
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.drop
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.flameTongue
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.fromWorld
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.onHisToes
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.stayingPut
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * A task with the book motif is open and his head is empty, part two: things he nearly works out, and things he is
 * quite sure of and wrong about.
 */

/** A prop colour with the darker ledge that belongs to it. */
private class PropColours(val face: Color, val ledge: Color)

/** A closed book lying on the floor, seen from its page side. */
private fun DrawScope.lyingBook(centre: Offset, width: Float, height: Float, cover: PropColours) {
    floorShadow(centre.x, width / 2f + 2f, MoPropShadow)
    val top = centre + Offset(0f, -height / 2f)
    block(centre + Offset(0f, height / 2f - 3f), width, 6f, cover.ledge, corner = 2f)
    block(centre, width - 5f, height - 7f, MoPropCream, corner = 3f)
    block(centre + Offset(-width / 2f + 4f, 0f), 8f, height, cover.ledge, corner = 3f)
    block(top, width, 8f, cover.face, corner = 3f)
    limb(centre + Offset(-width * 0.30f, 3f), centre + Offset(width * 0.43f, 3f), MoPropSilver, 2f)
}

private val bookCovers = listOf(
    PropColours(MoPropTeal, MoPropTealDark),
    PropColours(MoPropPurple, MoPropPurpleDark),
    PropColours(MoPropRed, MoPropRedDark),
    PropColours(MoPropBlue, MoPropBlueDark),
)

/** A light bulb beside his tip stutters on, he looks up at it with all his hope, and when it dies his face comes back to us empty. */
private object NearlyAnIdea : MoAct("dumb_nearly_an_idea", MoOccasion.Dumb, intensity = MoIntensity.Mild) {
    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    // It starts a little way into the stutter, so the first frame has the bulb on.
    private fun progress(t: Float, v: MoVariant) = cycle(t, v.between(4.2f, 5.6f, salt = 4), offset = 0.04f)

    private fun lit(t: Float, v: MoVariant): Boolean {
        val p = progress(t, v)
        val flashes = 2 + v.pick(2, salt = 2)
        return p < 0.22f && (p / 0.22f * flashes).mod(1f) < 0.6f
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = progress(t, v)
        // Hope arrives with the first flash, quickly but not in a single frame, and is whole at t = 0.
        val hope = ease(p / 0.03f) * (1f - ease((p - 0.3f) / 0.4f))
        // His face goes up after his eyes and sinks back while he still tries to hold on to it.
        val lookingUp = ease(p / 0.04f) * (1f - ease((p - 0.33f) / 0.27f))
        val bulb = Offset(side(v) * 0.55f, -0.9f)
        return moIdle(t, energy = 0.7f).copy(
            leftEye = MoEye(gaze = mix(Offset(-0.8f, 0.2f), bulb, hope), iris = 0.62f + 0.08f * hope),
            rightEye = MoEye(gaze = mix(Offset(0.7f, -0.5f), bulb, hope), iris = 0.62f + 0.08f * hope),
            brows = MoBrows(MoBrowKind.Raised, lift = 7f * hope, skew = 6f * (1f - hope)),
            mouth = when {
                hope > 0.6f -> MoMouth.Oh(size = 7f)
                hope > 0.25f -> MoMouth.Flat(width = 10f)
                else -> MoMouth.TongueOut
            },
            // Hope has him up on his toes, and he comes down with it.
            legs = onHisToes(hope),
            hips = Offset(side(v) * 3f * hope, -8f * hope),
            facing = side(v) * 30f * lookingUp,
            nod = -25f * lookingUp,
            // Small flames that stay below the bulb.
            temper = MoTempers.Calm.copy(lick = 0.7f),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        // The bulb hangs still while he sways under it and rises to it.
        val c = pose(t, v, rig.body.kind).fromWorld(Offset(CENTRE + side(v) * 102f, rig.body.top - 24f), rig.body)
        val on = lit(t, v)
        val glass = if (on) v.of(listOf(MoPropYellow, MoPropMoon, MoPropMint), salt = 3) else MoPropGrey
        if (on) {
            for (degrees in listOf(-180f, -135f, -90f, -45f, 0f)) {
                val ray = Offset(cos(degrees * PI.toFloat() / 180f), sin(degrees * PI.toFloat() / 180f))
                limb(c + ray * 33f, c + ray * 46f, glass, 5f)
            }
        }
        drawCircle(glass, 23f, c)
        block(c + Offset(0f, 23f), 20f, 13f, glass, corner = 4f)
        chunk(c + Offset(0f, 35f), 18f, 11f, MoPropSteel, MoPropCharcoal, corner = 3f, drop = 3f)
        // The filament is one plain arch: a zigzag reads as a letter.
        curve(c + Offset(-8f, 12f), c + Offset(0f, -22f), c + Offset(8f, 12f), if (on) MoPropGoldDark else MoPropGreyDark, 3.5f)
    }

    override val sparkles get() = false
}

/** He inspects us through a magnifying glass: one enormous wandering eye, one small one on us. */
private object OneBigEye : MoAct("dumb_one_big_eye", MoOccasion.Dumb, intensity = MoIntensity.Mild) {
    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    // He pumps the glass nearer and further; at t = 0 it is nearest and the eye at its biggest.
    private fun swell(t: Float, v: MoVariant) = 1.5f - v.between(0.18f, 0.28f, salt = 3) * pulse(t, 3.8f)

    // The handle hangs down and outward, far enough that the mitten holding it clears his silhouette:
    // an arm over his body is drawn in his own colour, so a hand that ends inside him ends in nothing.
    private fun handle(side: Float) = Offset(side * 0.6f, 0.8f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val side = side(v)
        val b = MoBodies.of(body)
        val scale = swell(t, v)
        // Every so often the big eye stops wandering and darts straight at us.
        val dart = twitch(t, if (v.chance(40, salt = 4)) 3.4f else 5.2f, beat = 0.7f, offset = 0.5f)
        val big = MoEye(
            scale = scale,
            iris = 0.66f - 0.16f * dart,
            gaze = Offset(cos(t * 0.9f) * 0.8f, sin(t * 1.3f) * 0.6f) * (1f - dart),
        )
        val small = MoEye(gaze = Offset(0f, 0.1f))
        // The arm is worked out from the body, so the handle ends in his mitten on both of them.
        val eye = Offset(if (side > 0f) b.rightEyeX else b.leftEyeX, b.eyeY)
        val hand = eye + handle(side) * (b.eyeRadius * scale + 58f)
        val shoulder = Offset(CENTRE + side * b.shoulderHalf, b.shoulderY)
        val glassArm = MoArm(Offset(side * (hand.x - shoulder.x), hand.y - shoulder.y), bend = 0.5f, inFront = false)
        return moIdle(t, energy = 0.7f).copy(
            leftEye = if (side < 0f) big else small,
            rightEye = if (side > 0f) big else small,
            mouth = MoMouth.Oh(size = 6f),
            leftArm = if (side < 0f) glassArm else MoArm.Hip,
            rightArm = if (side > 0f) glassArm else MoArm.Hip,
            armsInFront = true,
            tilt = side * 2f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val side = side(v)
        val eye = if (side > 0f) rig.rightEye else rig.leftEye
        val hand = if (side > 0f) rig.rightHand else rig.leftHand
        val radius = rig.body.eyeRadius * swell(t, v) + 5f
        val rim = v.of(listOf(MoPropSilver, MoPropTeal, MoPropRed, MoPropPurple), salt = 2)
        val neck = eye + handle(side) * (radius + 3f)
        val end = hand + handle(side) * 17f
        limb(neck, end, MoPropWood, 9f)
        limb(mix(neck, end, 0.55f), end, MoPropWoodDark, 12f)
        grip(rig, side)
        drawCircle(rim, radius, eye, style = Stroke(width = 7f))
        curve(
            eye + Offset(-radius * 0.55f, -radius * 0.45f),
            eye + Offset(-radius * 0.25f, -radius * 0.75f),
            eye + Offset(radius * 0.1f, -radius * 0.78f),
            MoPropWhite.copy(alpha = 0.8f),
            4f,
        )
    }
}

/** A little flame hiccups off his tip. He jumps, watches it go, looks left, right and at us for whoever did that, and forgets. */
private object WhoDidThat : MoAct("dumb_who_did_that", MoOccasion.Dumb) {
    private const val AGAIN = 0.4f
    private const val STARTLED = 1.1f

    private fun double(v: MoVariant) = v.chance(30, salt = 2)

    private fun again(v: MoVariant) = if (double(v)) AGAIN else 0f

    /** Seconds since the hiccup. It starts 0.42 s in, with the little flame just off his tip. */
    private fun since(t: Float, v: MoVariant): Float {
        val gap = v.between(4.7f, 5.5f, salt = 3) + again(v)
        return cycle(t, gap, offset = 0.42f / gap) * gap
    }

    private fun dip(s: Float) = if (s > 0f && s < 0.1f) sin(s / 0.1f * PI.toFloat()) else 0f

    private fun pop(s: Float) = if (s > 0.1f && s < 0.3f) sin((s - 0.1f) / 0.2f * PI.toFloat()) else 0f

    private fun kick(s: Float, v: MoVariant) = pop(s) + if (double(v)) pop(s - AGAIN) else 0f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = since(t, v)
        val dip = dip(s) + if (double(v)) dip(s - AGAIN) else 0f
        val pop = kick(s, v)
        // The face runs on its own clock, which a second hiccup holds back.
        val f = s - again(v)
        val alarm = ease((s - 0.1f) / 0.08f) * (1f - ease((f - STARTLED) / 0.15f))
        val startled = alarm > 0.5f
        fun forgotten(lag: Float) = if (s < 0.1f) 1f else ease((f - lag - 3.6f) / 0.3f)
        val relaxed = forgotten(0f)
        val first = if (v.chance(50, salt = 1)) 1f else -1f
        // His eyes are there first and his whole face goes after them. The last one he suspects is us.
        val eyes = first * track(f, 1.2f to 0f, 1.35f to 1f, 2f to 1f, 2.2f to -1f, 2.85f to -1f, 3.05f to 0f)
        val face = first * track(f, 1.22f to 0f, 1.5f to 1f, 2.03f to 1f, 2.43f to -1f, 2.9f to -1f, 3.2f to 0f)
        val hunting = Offset((1.4f * eyes - 0.8f * face).coerceIn(-1f, 1f), 0.1f)
        fun gaze(lag: Float, drift: Offset) = mix(mix(hunting, Offset(0.25f, -0.9f), alarm), drift, forgotten(lag) * (1f - alarm))
        val suspicious = ease((f - STARTLED) / 0.2f) * (1f - relaxed)
        val iris = mix(mix(0.76f, 0.5f, alarm), 0.62f, relaxed * (1f - alarm))
        val idle = moIdle(t, energy = 0.8f)
        val thrown = MoArm(Offset(38f, -34f), bend = 0.5f)
        val arm = mix(mix(MoArm.Down, thrown, alarm), MoArm.Hip, suspicious)
        return idle.copy(
            leftEye = MoEye(gaze = gaze(0f, Offset(-0.7f, -0.2f)), iris = iris, lidDrop = 0.35f * suspicious),
            // The right eye arrives a moment after the left.
            rightEye = MoEye(gaze = gaze(0.12f, Offset(0.8f, 0.3f)), iris = iris, lidDrop = 0.35f * suspicious),
            brows = when {
                startled -> MoBrows(MoBrowKind.Raised, lift = 7f)
                relaxed > 0.5f -> MoBrows()
                else -> MoBrows(MoBrowKind.Flat)
            },
            mouth = when {
                startled -> MoMouth.Oh(size = 8f)
                relaxed > 0.5f -> MoMouth.TongueOut
                else -> MoMouth.Flat(width = 10f)
            },
            leftArm = arm,
            rightArm = arm,
            squash = idle.squash - 0.06f * dip + 0.05f * pop,
            // His feet stay where they are: only the rest of him goes round.
            legs = onHisToes(pop).copy(turned = 0f),
            offset = Offset(0f, -10f * pop),
            flare = 14f * pop,
            facing = 42f * face,
            nod = -22f * alarm,
            tilt = 2.5f * face * suspicious,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val size = v.between(17f, 20f, salt = 4)
        val s = since(t, v)
        // His pop lifts and stretches everything drawn here, so the little flame may come no nearer
        // the top of the frame than that lift still leaves room for.
        val pop = kick(s, v)
        val ceiling = FEET - (FEET - 3f - 10f * pop) / (1.014f + 0.05f * pop)
        for (start in if (double(v)) listOf(0f, AGAIN) else listOf(0f)) {
            val rise = (s - start) / 1.5f
            if (rise <= 0f || rise >= 1f) continue
            // The burst it leaves behind on his tip is what says that it came off him.
            val burst = MoPropYellow.copy(alpha = ease(rise / 0.1f) * (1f - ease((rise - 0.35f) / 0.2f)))
            for (degrees in floatArrayOf(-172f, -142f, -38f, -8f)) {
                val out = degrees * PI.toFloat() / 180f
                val ray = Offset(cos(out), sin(out))
                val from = rig.tip + ray * (20f + 16f * rise)
                limb(from, from + ray * 12f, burst, 5f)
            }
            // It stays whole for the first frame and only burns down over the last of its rise.
            val now = size * (1f - rise * 0.4f) * sqrt(1f - ease((rise - 0.6f) / 0.4f))
            val base = rig.tip + Offset(6f + 5f * sin(rise * 5f), -14f - rise * 40f)
            flameTongue(base.copy(y = maxOf(base.y, ceiling + now * 2.6f)), now, rig.palette.middle, rig.palette.belly)
        }
    }
}

/** He hides behind mittens far too small for his eyes, peeks, is thrilled we are still here, and hides again. */
private object YouCannotSeeMe : MoAct("dumb_you_cannot_see_me", MoOccasion.Dumb) {
    private const val HOP = 0.27f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val b = MoBodies.of(body)
        val hiddenFor = v.between(1f, 1.6f, salt = 3)
        val period = 3.2f + hiddenFor
        val s = cycle(t, period) * period
        // Peeking for 2.2 s, the mitten snaps up, a short stillness, and it slides slowly down again.
        val down = 1f - ease((s - 2.2f) / 0.2f) + ease((s - 2.4f - hiddenFor) / 0.8f)
        val recheck = if (v.chance(30, salt = 4) && s > 0.6f && s < 1f) sin((s - 0.6f) / 0.4f * PI.toFloat()) else 0f
        val slide = (down * (1f - recheck)).coerceIn(0f, 1f)
        val delight = ease((s - 1.4f) / 0.15f) * (1f - ease((s - 2.05f) / 0.15f))
        // His delight is three little hops or a wiggle.
        val hops = v.chance(50, salt = 2)
        val hop = if (hops && s > 1.4f && s < 1.4f + 3f * HOP) sin((s - 1.4f).mod(HOP) / HOP * PI.toFloat()) else 0f
        // He is startled to find us again the moment the mitten clears his eye, and the loop starts
        // on that same beat: without this the grin and the brows would jump at the seam.
        val seeing = s < 1.4f || s > 2.4f + hiddenFor

        val peekSide = if (v.chance(50, salt = 1)) 1f else -1f
        val leftCover = Offset(-(b.leftEyeX - (CENTRE - b.shoulderHalf)), b.eyeY - b.shoulderY)
        val rightCover = Offset(-((CENTRE + b.shoulderHalf) - b.rightEyeX), b.eyeY - b.shoulderY)
        // The peeking mitten comes to rest on his cheek, below the eye and clear of the mouth.
        val rest = Offset(8f, 38f) * slide
        // Folded in down there, or it would poke him in the eye he peeks with.
        val thumb = 1f - 0.8f * slide
        val covered = MoEye(shape = MoEyeShape.Happy)
        val peeking = if (slide > 0.4f) {
            MoEye(open = ease((slide - 0.4f) / 0.4f), iris = if (s < 2.4f) 0.5f + 0.26f * ease(s) else 0.5f)
        } else {
            covered
        }
        val idle = moIdle(t, energy = 0.5f)
        return idle.copy(
            leftEye = if (peekSide < 0f) peeking else covered,
            rightEye = if (peekSide > 0f) peeking else covered,
            brows = if (seeing && slide > 0.6f) MoBrows(MoBrowKind.Raised, lift = 5f) else MoBrows(),
            mouth = when {
                s < 0.5f -> MoMouth.Oh(size = 6f)
                s < 1.4f -> MoMouth.Smile()
                s < 2.3f -> MoMouth.Grin(open = 0.8f)
                seeing && slide > 0.4f -> MoMouth.Oh(size = 6f)
                else -> MoMouth.Grin(open = 0.5f)
            },
            leftArm = MoArm(leftCover + if (peekSide < 0f) rest else Offset.Zero, bend = 0.5f, thumb = if (peekSide < 0f) thumb else 1f),
            rightArm = MoArm(rightCover + if (peekSide > 0f) rest else Offset.Zero, bend = 0.5f, thumb = if (peekSide > 0f) thumb else 1f),
            armsInFront = true,
            // Hidden, he holds very still and stands a little taller.
            sway = idle.sway * (0.3f + 0.7f * down),
            squash = idle.squash + 0.02f * (1f - down),
            tilt = if (hops) 0f else 4f * wave(t, 0.28f) * delight,
            legs = onHisToes(hop),
            offset = Offset(0f, -10f * hop),
            blinks = false,
        )
    }
}

/** He bends over one book while a little worm in glasses pops out of the other, and swings round to it too late, every time. */
private object TheBookworm : MoAct("dumb_the_bookworm", MoOccasion.Dumb, intensity = MoIntensity.Mild) {
    private const val HOLE_Y = FEET - 32f

    /** Which side the worm is on, and how far through that half of the loop we are. */
    private fun half(t: Float, v: MoVariant): Pair<Float, Float> {
        val p = cycle(t, 5.6f, offset = 0.15f) * 2f
        val first = if (v.chance(50, salt = 1)) 1f else -1f
        return (if (p < 1f) first else -first) to p.mod(1f)
    }

    private fun bookX(side: Float) = CENTRE + side * 124f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val (worm, u) = half(t, v)
        // He starts on the wrong book and swings across: the eye nearer the worm first, then the other one, then his face.
        fun swing(start: Float) = mix(-worm, worm, ease((u - start) / 0.16f))
        val face = swing(0.49f)
        val facing = 38f * face
        fun gaze(start: Float) = Offset((swing(start) - 0.45f * face).coerceIn(-1f, 1f), 0.6f)
        val left = gaze(if (worm < 0f) 0.43f else 0.48f)
        val right = gaze(if (worm > 0f) 0.43f else 0.48f)
        val amazed = ease((u - 0.65f) / 0.05f) * (1f - ease((u - 0.92f) / 0.08f))
        // Up before it goes out, and nearly straight, or his arm wipes over the worm he greets.
        val figure = MoBodies.of(body)
        val waving = MoArm(Offset(40f, 296f - figure.shoulderY + 6f * wave(t, 0.5f)), bend = 0.1f).stayingPut(figure, worm, facing)
        val greeting = mix(MoArm.Down, waving, amazed).let { it.copy(reach = it.reach - Offset(30f * amazed * (1f - amazed), 0f)) }
        return moIdle(t, energy = 0.8f).copy(
            leftEye = MoEye(gaze = left, iris = 0.7f - 0.2f * amazed, lidDrop = 0.15f * (1f - amazed)),
            rightEye = MoEye(gaze = right, iris = 0.7f - 0.2f * amazed, lidDrop = 0.15f * (1f - amazed)),
            brows = if (amazed > 0.5f) MoBrows(MoBrowKind.Raised, lift = 6f) else MoBrows(MoBrowKind.Flat),
            mouth = if (amazed > 0.5f) MoMouth.Oh(size = 8f) else MoMouth.Flat(width = 9f),
            leftArm = if (worm < 0f) greeting else MoArm.Down,
            rightArm = if (worm > 0f) greeting else MoArm.Down,
            legs = MoLegs(turned = 0f),
            facing = facing,
            nod = if (body == MoBodyKind.Low) 6f else 15f,
            tilt = 2f * face,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val (worm, u) = half(t, v)
        for ((side, salt) in listOf(-1f to 3, 1f to 4)) {
            lyingBook(Offset(bookX(side), FEET - 15f), 66f, 30f, v.of(bookCovers, salt))
            oval(Offset(bookX(side), HOLE_Y), 15f, 5f, MoPropInk)
        }

        val out = ease(u / 0.15f) * (1f - ease((u - v.between(0.6f, 0.78f, salt = 5)) / 0.2f))
        val bare = v.chance(25, salt = 6)
        val colour = v.of(listOf(PropColours(MoPropGreen, MoPropGreenDark), PropColours(MoPropPink, MoPropPinkDark), PropColours(MoPropMint, MoPropGreen)), salt = 2)
        // Clipped at the hole, so it rises out of the book instead of sliding up in front of it.
        clipRect(left = -45f, top = 0f, right = 275f, bottom = HOLE_Y) {
            val sunk = 54f * (1f - out)
            val sideways = if (bare) 3f * wave(t, 0.7f) * out else 0f
            for (segment in 3 downTo 1) {
                val at = Offset(bookX(worm) + sideways * (3 - segment) / 3f, HOLE_Y + 2f - 13f * (3 - segment) + sunk)
                drawCircle(colour.face, 10.5f, at)
                drawCircle(colour.ledge, 3.5f, at + Offset(-worm * 3.5f, 1f))
            }
            val head = Offset(bookX(worm) + sideways, HOLE_Y - 38f + sunk)
            drawCircle(colour.face, 13f, head)
            for (eye in listOf(-1f, 1f)) {
                val at = head + Offset(eye * 6f - worm * 1.5f, -2f)
                drawCircle(MoPropWhite, 4.2f, at)
                drawCircle(MoPropInk, 2f, at + Offset(-worm * 1.5f, 0.3f))
                if (!bare) drawCircle(MoPropGold, 6f, at, style = Stroke(width = 2.2f))
            }
        }
    }

    override val ownsTheFloor get() = true
}

/** The book has lain there so long that something grows out of it. He waters it, leans in full of hope, and beams at us. */
private object WateringTheBook : MoAct("dumb_watering_the_book", MoOccasion.Dumb, intensity = MoIntensity.Strong) {
    private const val BOOK_TOP = FEET - 28f

    /** How far he stands from the middle, so that the can hangs beside him and his hand on it is clear of his face. */
    private const val ASIDE = 36f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun progress(t: Float) = cycle(t, 5.4f, offset = 0.08f)

    private fun pour(t: Float) = progress(t).let { ease(it / 0.07f) * (1f - ease((it - 0.42f) / 0.1f)) }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val side = side(v)
        val pour = pour(t)
        val p = progress(t)
        val leanIn = ease((p - 0.54f) / 0.08f) * (1f - ease((p - 0.72f) / 0.08f))
        val glance = ease((p - 0.74f) / 0.08f) * (1f - ease((p - 0.92f) / 0.08f))
        val facing = side * mix(40f, 12f, glance)
        val eye = MoEye(gaze = Offset(side * 0.5f, 0.65f) * (1f - glance), scale = 1f + 0.05f * leanIn, iris = 0.74f)
        // High enough on both of his bodies for the spout to clear what grows there.
        val figure = MoBodies.of(body)
        val canArm = MoArm(Offset(ASIDE - 6f, 300f - figure.shoulderY - 6f * pour), bend = 0.3f).stayingPut(figure, side, facing)
        return moIdle(t, energy = 0.9f).copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Raised, lift = 5f + 3f * leanIn),
            mouth = when {
                pour > 0.5f || glance > 0.4f -> MoMouth.Beam
                leanIn > 0.5f -> MoMouth.Oh(size = 8f)
                else -> MoMouth.Smile()
            },
            leftArm = if (side < 0f) canArm else MoArm.Hip,
            rightArm = if (side > 0f) canArm else MoArm.Hip,
            legs = MoLegs(turned = side * 0.3f),
            offset = Offset(-side * ASIDE, 0f),
            facing = facing,
            nod = mix(if (body == MoBodyKind.Low) 6f else 15f + 7f * leanIn, 0f, glance),
            tilt = side * (1.5f + 3f * leanIn),
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val x = CENTRE + side(v) * 123f
        val covers = listOf(bookCovers[1], bookCovers[2], bookCovers[3])
        lyingBook(Offset(x, FEET - 13f), 70f, 26f, v.of(covers, salt = 3))
        // The sprout stands right under the spout: it is what he is watering, and it perks up for it.
        val root = Offset(x + side(v) * 13f, BOOK_TOP)
        val perk = pour(t)
        val top = root + Offset(3f * wave(t, 2.1f), -24f - 3f * perk)
        curve(root, root + Offset(-side(v) * 4f, -12f), top, MoPropLeaf, 5f)
        oval(top + Offset(-10f, 1f - 3f * perk), 10.5f, 5.5f, MoPropGreen)
        oval(top + Offset(10f, -1f - 3f * perk), 10.5f, 5.5f, MoPropGreen)
        when (v.pick(3, salt = 4)) {
            0 -> oval(top + Offset(0f, -8f), 5f, 8f, MoPropLeaf)
            1 -> {
                for (petal in 0..4) {
                    val turn = (petal * 72f - 90f) * PI.toFloat() / 180f
                    drawCircle(MoPropPink, 4.5f, top + Offset(cos(turn) * 6f, -10f + sin(turn) * 6f))
                }
                drawCircle(MoPropYellow, 3.5f, top + Offset(0f, -10f))
            }
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val side = side(v)
        val pour = pour(t)
        val hand = if (side > 0f) rig.rightHand else rig.leftHand
        val can = v.of(
            listOf(PropColours(MoPropTeal, MoPropTealDark), PropColours(MoPropBlue, MoPropBlueDark), PropColours(MoPropYellow, MoPropYellowDark), PropColours(MoPropPink, MoPropPinkDark)),
            salt = 2,
        )
        val degrees = side * (8f + 22f * pour)
        val spout = Offset(side * 55f, -12f)

        // Drops leave the tipped spout and fall straight onto the cover.
        val turn = degrees * PI.toFloat() / 180f
        val tip = hand + Offset(spout.x * cos(turn) - spout.y * sin(turn), spout.x * sin(turn) + spout.y * cos(turn))
        val tempo = v.between(0.75f, 1.1f, salt = 6)
        for (index in 0..2) {
            val fall = cycle(t, tempo, offset = index / 3f)
            drop(Offset(tip.x + side * 2f, mix(tip.y, BOOK_TOP - 12f, fall * fall)), 5f, MoPropWater.copy(alpha = pour * (1f - fall * fall * fall)))
        }

        withTransform({ rotate(degrees, hand) }) {
            // Far enough out for his mitten to be round the handle and not over the can, with some of the bow above and below it.
            val centre = hand + Offset(side * 32f, 0f)
            for (end in listOf(-1f, 1f)) curve(centre + Offset(-side * 10f, end * 13f), centre + Offset(-side * 33f, end * 25f), hand, can.ledge, 6f)
            shape(
                can.face,
                centre.x + side * 10f to centre.y + 11f,
                centre.x + side * 10f to centre.y - 1f,
                hand.x + spout.x - side * 2f to hand.y + spout.y - 2f,
                hand.x + spout.x + side * 1f to hand.y + spout.y + 3f,
            )
            oval(hand + spout, 5f, 8f, can.ledge)
            chunk(centre, 29f, 32f, can.face, can.ledge, corner = 6f, drop = 4f)
        }
        grip(rig, side)
    }

    override val ownsTheFloor get() = true
}

internal val dumbActs2: List<MoAct> = listOf(
    NearlyAnIdea,
    OneBigEye,
    WhoDidThat,
    YouCannotSeeMe,
    TheBookworm,
    WateringTheBook,
)
