package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropNavy
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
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
import de.nicolasmahn.momentum.feature.mo.MITTEN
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
import de.nicolasmahn.momentum.feature.mo.angerMark
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.curve
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.elbow
import de.nicolasmahn.momentum.feature.mo.feetMoved
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.fromWorld
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.hand
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.polyline
import de.nicolasmahn.momentum.feature.mo.puff
import de.nicolasmahn.momentum.feature.mo.puffAway
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.steam
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * Anger that is not the tantrum yet: sulking, drumming, ringing for service. Each act is a little
 * story told in stretches of a loop, so most of them read their moment from span() and blend
 * between a few named arms and faces. Only the one that really boils over wears Rage.
 */

/** How far [at] has got from [from] to [to], as 0 to 1. A stretch of no length is over at once. */
private fun span(at: Float, from: Float, to: Float): Float =
    if (to > from) ((at - from) / (to - from)).coerceIn(0f, 1f) else if (at >= to) 1f else 0f

/** A hit that lands fast and lifts slowly: 0 raised, 1 landed, with the landing [lands] of the way through the [beat]. */
private fun strike(beat: Float, lands: Float): Float =
    if (beat < lands) ease(span(beat, 0f, lands)) else 1f - ease(span(beat, lands, 1f))

/** Where a point of his outline is once the flame has swayed and flared; the rig knows that only for the tip. */
private fun MoBody.onFlame(point: Offset, pose: MoPose): Offset {
    val height = ((pivot - point.y) / (pivot - top).coerceAtLeast(1f)).coerceIn(0f, 1.2f)
    return Offset(point.x + pose.sway * height * height, point.y - pose.flare * height * height)
}

/** The upper half of an oval standing on [base]: a bell. */
private fun DrawScope.dome(base: Offset, rx: Float, ry: Float, colour: Color) {
    val half = Path().apply {
        arcTo(Rect(base.x - rx, base.y - ry, base.x + rx, base.y + ry), 180f, 180f, forceMoveTo = true)
        close()
    }
    drawPath(half, colour)
}

/** Long overdue: he holds it in like a pressure cooker, swelling and trembling, until steam hisses out of his shoulders. */
private object HoldingItIn : MoAct("angry_holding_it_in", MoOccasion.Angry, intensity = MoIntensity.Strong) {
    // He holds until BLOWS of the way through a turn, the steam is out by SAGS, and the rest is the sag.
    private const val BLOWS = 0.74f
    private const val SAGS = 0.88f

    // Starting over half way in, so the still frame already shows him swollen and leaking.
    private fun turn(t: Float, v: MoVariant): Float = cycle(t, v.between(3.6f, 4.8f, salt = 1), offset = 0.55f)

    /** How swollen he is: it builds all through the hold and is gone the moment the steam is out. */
    private fun pressure(c: Float): Float = if (c < BLOWS) ease(c / BLOWS) else 1f - ease(span(c, BLOWS, BLOWS + 0.05f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val c = turn(t, v)
        val holding = c < BLOWS
        val pressure = pressure(c)
        val blown = span(c, BLOWS, SAGS)
        val sagged = ease(span(c, SAGS, 1f))
        val burst = ease(span(blown, 0f, 0.2f)) * (1f - ease(span(c, BLOWS + 0.03f, 1f)))

        val clenched = MoArm(Offset(12f + wave(t, 0.09f) * 1.5f * pressure, 28f), bend = 0.05f)
        val flung = MoArm(Offset(30f, 8f), bend = 0.3f)
        val arm = if (holding) {
            mix(MoArm.Down, clenched, pressure)
        } else {
            mix(mix(clenched, flung, ease(span(blown, 0f, 0.25f))), MoArm.Down, sagged)
        }
        val eye = MoEye(
            lid = if (holding) mix(0.3f, 0.7f, ease(span(c, 0f, 0.1f))) else 0.3f * sagged,
            iris = if (holding) 0.6f - 0.2f * pressure else mix(0.4f, 0.6f, span(c, BLOWS, 1f)),
            scale = 1f + 0.12f * pressure,
        )
        val idle = moIdle(t, energy = 1.2f)
        return idle.copy(
            palette = MoPalettes.Rage,
            leftEye = eye,
            rightEye = eye,
            brows = when {
                holding -> MoBrows(MoBrowKind.Angry)
                c < SAGS -> MoBrows(MoBrowKind.Raised, lift = 4f)
                else -> MoBrows(MoBrowKind.Flat)
            },
            mouth = if (holding) MoMouth.Pout else MoMouth.Oh(size = mix(8f, 5f, sagged)),
            leftArm = arm,
            rightArm = arm,
            flare = 6f + 4f * pressure + 26f * burst,
            // It lifts him onto his toes on its way out.
            legs = MoLeg(roll = -28f * burst).both(),
            hips = Offset(0f, -8f * burst),
            // Wider and lower while he holds, then up past himself as it all leaves, and down into the sag.
            squash = idle.squash + if (holding) -0.02f - 0.1f * pressure else mix(mix(-0.12f, 0.05f, ease(blown)), -0.02f, sagged),
            shake = wave(t, 0.07f) * 3.5f * pressure,
            blinks = false,
        )
    }

    // Beside him, where he is widest: over his flames the steam would be a scratch on them.
    private fun vent(body: MoBody, side: Float): Offset = when (body.kind) {
        MoBodyKind.Tall -> Offset(CENTRE + side * 100f, 215f)
        else -> Offset(CENTRE + side * 82f, 234f)
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val c = turn(t, v)
        val pressure = pressure(c)
        val now = pose(t, v, rig.body.kind)
        val puffs = 2 + v.pick(2, salt = 2)
        val first = if (v.chance(50, salt = 3)) 1f else -1f

        angerMark(rig.temple(), 0.7f + 0.3f * pressure)
        for (side in listOf(-1f, 1f)) {
            val vent = rig.body.onFlame(vent(rig.body, side), now)
            // A thin leak while he holds, more of it the fuller he is.
            steam(vent + Offset(side * 6f, -2f), t + side * 0.4f, strength = pressure, height = 34f, strands = 1)
            for (index in 0 until puffs) {
                val from = BLOWS + (if (side == first) 0f else 0.05f) + index * 0.04f
                puffAway(vent + Offset(0f, -6f), vent + Offset(side * 38f, -34f), span(c, from, from + 0.12f), size = 11f)
            }
        }
    }

    override val sparkles get() = false
}

/** He means to stand there with his arms crossed, but they are too short: the mittens spring apart and will not meet, until he hunches and forces them. */
private object ArmsTooShort : MoAct("angry_arms_too_short", MoOccasion.Angry, intensity = MoIntensity.Mild) {
    private const val SPRING = 0.3f
    private const val STRETCH = 1.5f
    private const val REFOLD = 0.5f

    private fun hold(v: MoVariant): Float = v.between(1f, 2f, salt = 2)

    /** Which arm lies on top while they are crossed: -1 his left one, 1 his right one. */
    private fun upper(v: MoVariant): Float = if (v.chance(50, salt = 1)) 1f else -1f

    /** Seconds into the loop: holding, then the arms spring apart, he stretches them at each other, and folds them again. */
    private fun at(t: Float, v: MoVariant): Float {
        val period = hold(v) + SPRING + STRETCH + REFOLD
        return cycle(t, period) * period
    }

    /** The huff that says they are staying there now, from 0 to 1. It sets off as he hunches and is gone in the hold. */
    private fun huff(t: Float, v: MoVariant): Float {
        val period = hold(v) + SPRING + STRETCH + REFOLD
        return span((at(t, v) + REFOLD - 0.2f).mod(period), 0f, 0.7f)
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val at = at(t, v)
        val shape = MoBodies.of(body)
        val stretchAt = hold(v) + SPRING
        val refoldAt = stretchAt + STRETCH

        val chin = foldedUnderHisMouth(shape)
        val flung = MoArm(Offset(26f, -4f), bend = 0.5f)
        val strain = ease(span(at, 0f, stretchAt - SPRING)) * (1f - ease(span(at, stretchAt - SPRING, stretchAt - SPRING + 0.05f)))
        // Two pulls at each other, each one further, and neither far enough.
        val pull = 12f * sin(PI.toFloat() * span(at, stretchAt + 0.3f, stretchAt + 0.8f)) + 18f * sin(PI.toFloat() * span(at, stretchAt + 0.85f, refoldAt))
        // Lower than they are folded, for his face comes down to them.
        val stubs = MoArm(Offset(-46f - pull, chin + 15f), bend = 0.45f)

        val apart = ease(span(at, stretchAt - SPRING, stretchAt - 0.12f))
        val front = ease(span(at, stretchAt, stretchAt + 0.3f))
        val back = ease(span(at, refoldAt, refoldAt + 0.3f))
        val tremble = Offset(wave(t, 0.08f) * (2f * strain + 0.08f * pull), 0f)
        fun arm(side: Float): MoArm {
            // With his thumb tucked in: stuck up it is in his pout. The hand of the lower arm is behind the upper one.
            val folded = MoArm(if (side == upper(v)) Offset(-105f, chin) else Offset(-92f, chin + 5f), bend = 0.3f, thumb = 0.2f)
            return mix(mix(mix(folded, flung, apart), stubs, front), folded, back).let { it.copy(reach = it.reach + tremble) }
        }

        // Down from one stub to the other: there is the gap.
        val look = front * (1f - back)
        val searching = sin(2f * PI.toFloat() * span(at, stretchAt + 0.2f, refoldAt))
        val gaze = mix(Offset(0f, 0.2f), Offset(0.6f * searching, 0.9f), look)
        val startled = at >= stretchAt - SPRING && at < stretchAt + 0.1f
        val eye = MoEye(lid = if (startled) 0f else 0.8f, iris = if (startled) 0.5f else 0.6f, gaze = gaze)
        val hunch = v.of(listOf(0.05f, 0.09f), salt = 3) * back * (1f - ease(span(at, refoldAt + 0.3f, refoldAt + REFOLD)))
        val idle = moIdle(t, energy = 1.1f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (startled) MoBrows(MoBrowKind.Raised) else MoBrows(MoBrowKind.Angry),
            mouth = when {
                startled -> MoMouth.Oh(size = 7f)
                at >= stretchAt && at < refoldAt + 0.2f -> MoMouth.Gritted
                huff(t, v) in 0f..0.8f -> MoMouth.Pout
                else -> MoMouth.Flat(width = 12f)
            },
            leftArm = arm(-1f),
            rightArm = arm(1f),
            armsInFront = true,
            facing = 10f * searching * look,
            nod = (if (body == MoBodyKind.Low) 4f else 8f) * look,
            flare = 4f + 8f * apart * (1f - front),
            squash = idle.squash - hunch,
            shake = tremble.x * 0.5f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        // The kit draws his right arm last, which would always put that mitten on top.
        if (upper(v) < 0f) grip(rig, -1f)
        puffAway(rig.mouth + Offset(upper(v) * 30f, 2f), rig.mouth + Offset(upper(v) * 108f, -20f), huff(t, v), size = 11f)
        angerMark(rig.temple(), 0.7f)
    }
}

/** He is not speaking to that task: turned away, chin up, eyes shut, with one eye stealing a look at whether anyone noticed. */
private object ColdShoulder : MoAct("angry_cold_shoulder", MoOccasion.Angry, intensity = MoIntensity.Mild) {
    private const val HUFFS = 0.66f

    private fun away(v: MoVariant): Float = if (v.chance(50, salt = 1)) 1f else -1f

    private fun period(v: MoVariant): Float = v.between(4.5f, 6f, salt = 2)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val away = away(v)
        val period = period(v)
        val c = cycle(t, period)
        val huffed = span(c * period, HUFFS * period, HUFFS * period + 0.35f)
        val lean = ease(span(c, HUFFS, 0.78f)) * (1f - ease(span(c, 0.8f, 1f)))
        // For the peek his face comes half way back, and the huff throws it round again.
        val noticing = ease(span(c, 0.44f, 0.52f)) * (1f - ease(span(c, 0.63f, 0.7f)))
        val tilt = away * (9f + 4f * lean)

        val peek = if (v.chance(35, salt = 3)) {
            sin(PI.toFloat() * span(c, 0.5f, 0.56f)) + sin(PI.toFloat() * span(c, 0.58f, 0.64f))
        } else {
            sin(PI.toFloat() * span(c, 0.5f, 0.64f))
        }
        val shut = MoEye(shape = MoEyeShape.Shut)
        val peeking = if (peek > 0.02f) {
            MoEye(open = 0.65f * peek, lid = 0.4f, gaze = mix(Offset(-away * 0.9f, 0f), Offset(-away * 0.35f, 0.1f), ease(span(c, 0.52f, 0.62f))))
        } else {
            shut
        }
        val idle = moIdle(t)
        return idle.copy(
            // Only the eye on the side he turned from can see anything.
            leftEye = if (away > 0f) peeking else shut,
            rightEye = if (away > 0f) shut else peeking,
            brows = MoBrows(MoBrowKind.Angry, lift = 4f),
            mouth = MoMouth.Pout,
            leftArm = MoArm(Offset(0f, 40f), bend = 0f),
            rightArm = MoArm(Offset(0f, 40f), bend = 0f),
            // His tip flicks back the way he will not look, like the tail of a cross cat.
            sway = idle.sway - away * (14f * twitch(t, 1.7f, beat = 0.45f) + 4f * wave(t, 0.6f)),
            flare = 4f,
            // Chin up, and a short sharp dip with the huff.
            squash = idle.squash + 0.025f - 0.05f * sin(PI.toFloat() * huffed),
            tilt = tilt,
            facing = away * mix(40f, 20f, noticing),
            nod = mix(-10f, -2f, noticing) - 6f * lean,
            legs = MoLegs(MoLeg(swing = 11f), MoLeg(swing = 11f), turned = away),
            blinks = false,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val period = period(v)
        val huff = span(cycle(t, period) * period, HUFFS * period, HUFFS * period + 0.8f)
        puffAway(rig.mouth + Offset(away(v) * 18f, 0f), rig.mouth + Offset(away(v) * 40f, -26f), huff, size = 12f)
    }
}

/** The oldest mime for being late: one arm across his belly, the other mitten tapping the watch on it, then a look at you, and faster. */
private object TappingTheWrist : MoAct("angry_tapping_the_wrist", MoOccasion.Angry, intensity = MoIntensity.Mild) {
    private const val SLOW = 0.26f
    private const val FAST = 0.19f
    private const val WAIT = 0.9f
    private const val LANDS = 0.35f

    // They meet low in the middle, so each arm only has half his belly to cross. On a low body that is just over his slate legs, for his hands are slate too.
    private fun resting(body: MoBody) = MoArm(Offset(-86f, if (body.kind == MoBodyKind.Low) 41f else 50f), bend = 0.3f)
    private val lift = Offset(40f, -14f)

    /** Where the watch sits on the resting arm, the one on [side]: on the forearm, short of its [hand]. */
    private fun wrist(body: MoBody, hand: Offset, side: Float): Offset = mix(elbow(body, resting(body), side), hand, 0.74f)

    /** The reach that lands the tapping mitten on the edge of the watch, where its face still shows. Both arms mirror alike. */
    private fun landed(shape: MoBody): Offset {
        val hand = hand(shape, resting(shape), side = -1f)
        val wrist = wrist(shape, hand, side = -1f)
        return wrist + Offset(26f, -5f) - Offset(CENTRE + shape.shoulderHalf, shape.shoulderY)
    }

    /** 1 when his right mitten does the tapping, -1 when his left one does. */
    private fun tapper(v: MoVariant): Float = if (v.chance(50, salt = 1)) 1f else -1f

    private class Beat(val down: Float, val lookingUp: Float)

    private fun beat(t: Float, v: MoVariant): Beat {
        val taps = 2 + v.pick(3, salt = 4)
        val second = taps * SLOW + WAIT
        val period = second + taps * FAST + WAIT
        // Starting on a landed tap, so the still frame shows what he is doing.
        val at = cycle(t + LANDS * SLOW, period) * period
        val down = when {
            at < taps * SLOW -> strike((at / SLOW).mod(1f), LANDS)
            at >= second && at < second + taps * FAST -> strike(((at - second) / FAST).mod(1f), LANDS)
            // While he looks at you the mitten hangs over the watch, ready to go on.
            else -> 0f
        }
        return Beat(down, glance(at - taps * SLOW) + glance(at - second - taps * FAST))
    }

    /** Up to the viewer and back down, over one wait that began [since] seconds ago. */
    private fun glance(since: Float): Float = ease(span(since, 0f, 0.15f)) * (1f - ease(span(since, WAIT - 0.15f, WAIT)))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val beat = beat(t, v)
        val tapper = tapper(v)
        val shape = MoBodies.of(body)
        val landed = landed(shape)
        val resting = resting(shape)
        val tapping = MoArm(mix(landed + lift, landed, beat.down), bend = 0.4f, thumb = 0.2f)
        val eye = MoEye(
            lid = 0.6f,
            iris = 0.6f,
            lidDrop = 0.2f * beat.lookingUp,
            gaze = mix(Offset(-tapper * 0.3f, 0.9f), Offset.Zero, beat.lookingUp),
        )
        return moIdle(t, energy = 1.1f).copy(
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Angry, skew = 7f * beat.lookingUp),
            mouth = MoMouth.Flat(width = 12f),
            leftArm = if (tapper > 0f) resting else tapping,
            rightArm = if (tapper > 0f) tapping else resting,
            armsInFront = true,
            nod = (if (body == MoBodyKind.Low) 5f else 9f) * (1f - beat.lookingUp),
            flare = 4f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val tapper = tapper(v)
        val tapHand = if (tapper > 0f) rig.rightHand else rig.leftHand
        val wristHand = if (tapper > 0f) rig.leftHand else rig.rightHand

        val watch = wrist(rig.body, wristHand, side = -tapper)
        val forearm = wristHand - watch
        // The strap goes round his wrist and no further.
        rotate(atan2(forearm.y, forearm.x) * 180f / PI.toFloat(), watch) {
            block(watch, 34f, 25f, v.of(listOf(MoPropTeal, MoPropPurple, MoPropBlue), salt = 3), corner = 5f)
        }
        drawCircle(MoPropGoldDark, 14.5f, watch + Offset(0f, 2f))
        drawCircle(v.of(listOf(MoPropGold, MoPropSilver), salt = 2), 14.5f, watch)
        drawCircle(MoPropCream, 11.5f, watch)
        polyline(MoPropCharcoal, 3.5f, listOf(watch - Offset(0f, 7f), watch, watch + Offset(5f, 3f)))
        // The watch lies on both arms as the kit drew them, and the mitten that taps it belongs on top.
        grip(rig, tapHand, tapper)
        val down = beat(t, v).down
        for (degrees in listOf(92f, 126f, 160f)) {
            val angle = degrees * PI.toFloat() / 180f
            val out = Offset(tapper * cos(angle), -sin(angle))
            limb(watch + out * 23f, watch + out * (25f + 9f * down), MoPropWhite.copy(alpha = down), 5f)
        }
        angerMark(rig.temple(), 0.7f)
    }
}

/** He rings for service, glaring at you between slaps, until the plunger sticks and he has to poke it free. */
private object ServiceBell : MoAct("angry_service_bell", MoOccasion.Angry) {
    private const val SLAP = 0.32f
    private const val LANDS = 0.25f
    private const val STUCK = 0.7f
    private const val POKE = 0.4f
    private const val BACK = 0.3f

    // The bell stands on a pedestal that brings its plunger up to where his mitten can slap it.
    private const val PLUNGER_TOP = FEET - 106f
    private const val PRESSED = 6f
    private const val REACH = 125f
    private const val BELL_BASE = FEET - 76f
    private const val SWING = 40f

    /** How far he stands from the middle, which is the room his face needs before the bell. */
    private const val ASIDE = 14f

    private fun side(v: MoVariant): Float = if (v.chance(50, salt = 1)) 1f else -1f

    /** [hand] and [plunger] run from 0, up, to 1, pressed down; [ring] fades after every ding. */
    private class Ringing(val hand: Float, val plunger: Float, val ring: Float, val puzzled: Float)

    private fun ringing(t: Float, v: MoVariant): Ringing {
        val slapsEnd = (3 + v.pick(3, salt = 4)) * SLAP
        val pokeAt = slapsEnd + STUCK
        val popAt = pokeAt + 0.3f
        val period = pokeAt + POKE + BACK
        // Starting just after a slap, so the still frame shows the bell ringing and not a mitten hiding it.
        val at = cycle(t + 0.6f * SLAP, period) * period
        val beat = (at / SLAP).mod(1f)
        val slapping = at < slapsEnd

        val hand = if (slapping) {
            strike(beat, LANDS)
        } else {
            // A careful poke, a jerk back as it pops, and then up to where the slaps start from.
            (ease(span(at, pokeAt, pokeAt + 0.28f)) - 0.4f * ease(span(at, popAt, popAt + 0.06f))) * (1f - ease(span(at, pokeAt + POKE, period)))
        }
        val popped = span(at, popAt, popAt + 0.25f)
        val plunger = when {
            at < slapsEnd - SLAP || (slapping && beat < LANDS) -> hand
            at < popAt -> 1f
            // It jumps up past where it rests and drops back.
            else -> 1f - ease(span(popped, 0f, 0.35f)) - 0.5f * sin(PI.toFloat() * span(popped, 0.35f, 1f))
        }
        val ring = when {
            slapping -> if (beat >= LANDS) 1f - span(beat, LANDS, 1f) else 0f
            at >= popAt -> 1f - popped
            else -> 0f
        }
        val puzzled = ease(span(at, slapsEnd + 0.05f, slapsEnd + 0.3f)) * (1f - ease(span(at, popAt + 0.1f, popAt + 0.35f)))
        return Ringing(hand, plunger, ring, puzzled)
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val now = ringing(t, v)
        val shape = MoBodies.of(body)
        val lifted = 1f - now.hand
        val wondering = now.puzzled > 0.5f
        val eye = MoEye(
            lid = if (wondering) 0.3f else 0.9f,
            iris = 0.56f,
            gaze = mix(Offset(-s * 0.2f, 0.1f), Offset(s * 0.6f, 0.6f), now.puzzled),
        )
        // At us, for we are the service, until the bell itself is the matter.
        val turned = moIdle(t, energy = 1.2f).copy(
            facing = s * mix(14f, 37f, now.puzzled),
            nod = 12f * now.puzzled,
            legs = MoLegs(turned = s * 0.3f),
            offset = Offset(-s * ASIDE, 0f),
        )
        val onTheBell = Offset(CENTRE + s * (REACH + 4f * lifted), PLUNGER_TOP + PRESSED - MITTEN - SWING * lifted)
        // Straight as it lands: an elbow hanging under the mitten would hit the bell before it does.
        val slapping = MoArm(turned.reachTo(onTheBell, s, shape), bend = 0.2f * lifted)
        return turned.copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (wondering) MoBrows(MoBrowKind.Raised, skew = 6f) else MoBrows(MoBrowKind.Angry),
            mouth = if (wondering) MoMouth.Flat(width = 10f) else MoMouth.Gritted,
            leftArm = if (s < 0f) slapping else MoArm.Hip,
            rightArm = if (s < 0f) MoArm.Hip else slapping,
            flare = 8f,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val now = ringing(t, v)
        val x = CENTRE + side(v) * REACH
        val (bell, bellLedge) = v.of(listOf(MoPropSilver to MoPropSteel, MoPropGold to MoPropGoldDark), salt = 2)
        val (stand, standLedge) = v.of(listOf(MoPropWood to MoPropWoodDark, MoPropTeal to MoPropTealDark), salt = 3)
        val dip = 3f * now.ring

        // A thin column between a foot and a wide top: a column as wide as the bell reads as a bottle with a cap.
        floorShadow(x, 30f, MoPropShadow)
        block(Offset(x, FEET - 32f), 20f, 58f, standLedge, corner = 4f)
        chunk(Offset(x, FEET - 7f), 44f, 10f, stand, standLedge, corner = 4f, drop = 4f)
        chunk(Offset(x, BELL_BASE + 15f), 64f, 8f, stand, standLedge, corner = 4f, drop = 4f)
        chunk(Offset(x, PLUNGER_TOP + 6f + PRESSED * now.plunger), 9f, 12f, MoPropGreyDark, MoPropCharcoal, corner = 3f, drop = 2f)
        dome(Offset(x, BELL_BASE + 4f + dip), 26f, 26f, bellLedge)
        dome(Offset(x, BELL_BASE + dip), 26f, 22f, bell)
        curve(Offset(x - 18f, BELL_BASE - 6f + dip), Offset(x - 17f, BELL_BASE - 15f + dip), Offset(x - 8f, BELL_BASE - 18f + dip), MoPropWhite, 3.5f)
        chunk(Offset(x, BELL_BASE + 6f), 58f, 8f, MoPropGreyDark, MoPropCharcoal, corner = 4f, drop = 4f)
    }

    // On the temple away from the bell: the other one goes round his edge when he turns to it.
    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) = angerMark(rig.temple(-side(v)), 0.8f)

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        // The ding: ticks flying off both sides of the dome, in front of the arm that would hide them.
        val ring = ringing(t, v).ring
        val centre = Offset(CENTRE + side(v) * REACH, BELL_BASE - 8f)
        for (dir in listOf(-1f, 1f)) {
            for (angle in listOf(0.5f, 0.95f)) {
                val out = Offset(dir * sin(angle), -cos(angle))
                val from = 28f + 5f * (1f - ring)
                limb(centre + out * from, centre + out * (from + 7f), MoPropYellow.copy(alpha = ring), 3.5f)
            }
        }
    }

    override val ownsTheFloor get() = true
}

/** His own little storm cloud grumbles along with him, until its thunder makes him jump, and he scowls at it all the harder. */
private object OwnStormCloud : MoAct("angry_own_storm_cloud", MoOccasion.Angry) {
    private const val PERIOD = 4.2f
    private const val STARTLED = 0.5f
    private const val JUMP = 0.32f
    private const val STEPS_BACK = 0.95f
    private const val STEP = 0.26f

    private fun side(v: MoVariant): Float = if (v.chance(50, salt = 1)) 1f else -1f

    /** Seconds since the last bolt. Starting nearly half way round, he is scowling at a half-grown cloud. */
    private fun sinceBolt(t: Float): Float = cycle(t, PERIOD, offset = 0.47f) * PERIOD

    /** The fright: there at once when the bolt strikes, and shaken off within a second. */
    private fun fright(at: Float): Float = ease(span(at, 0f, 0.07f)) * (1f - ease(span(at, 0.35f, 0.8f)))

    /** What builds between two bolts, in him and in the cloud alike: spent in the strike, then slowly back. */
    private fun charge(at: Float): Float = max(1f - span(at, 0f, 0.12f), ease(span(at, 0.6f, PERIOD)))

    /** Where a foot is that jumped aside with him at the bolt and steps back [from] so many seconds after it. */
    private fun foot(at: Float, from: Float, aside: Float): Offset {
        val back = span(at, from, from + STEP)
        return Offset(aside * ease(span(at, 0f, JUMP)) * (1f - ease(back)), -11f * sin(PI.toFloat() * back))
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val at = sinceBolt(t)
        val fright = fright(at)
        val charge = charge(at)
        val startled = at < STARTLED
        val eye = if (startled) {
            MoEye(iris = 0.4f, scale = 1.08f)
        } else {
            MoEye(lid = 0.8f, iris = 0.56f, gaze = mix(Offset.Zero, Offset(s * 0.8f, -0.8f), ease(span(at, STARTLED, 0.7f))))
        }
        val arm = mix(MoArm.Hip, MoArm(Offset(20f, 6f), bend = 0.6f), fright)
        // He lands well clear of it, and stamps back under it: nobody chases him off his own spot.
        val near = foot(at, STEPS_BACK, aside = -s * 14f)
        val far = foot(at, STEPS_BACK + STEP, aside = -s * 14f)
        val jump = sin(PI.toFloat() * span(at, 0f, JUMP))
        // Nothing under them in the air, so his toes hang.
        val roll = -24f * jump
        // The bolt jerks him round to us, and as soon as he has got over it he faces his cloud again.
        val scowling = 1f - ease(span(at, 0f, 0.1f)) * (1f - ease(span(at, STARTLED, STEPS_BACK)))
        return moIdle(t, energy = 1.4f).copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (startled) MoBrows(MoBrowKind.Raised, lift = 5f) else MoBrows(MoBrowKind.Angry),
            mouth = if (startled) MoMouth.Oh(size = 8f) else MoMouth.Gritted,
            leftArm = arm,
            rightArm = arm,
            flare = 5f + 11f * charge,
            // His feet are half turned to the cloud all along, so only the rest of him comes round.
            legs = (if (s > 0f) feetMoved(left = far, right = near, roll) else feetMoved(left = near, right = far, roll)).copy(turned = s * 0.3f),
            hips = Offset((near.x + far.x) / 2f, 0f),
            offset = Offset(0f, -18f * jump),
            facing = s * 40f * scowling,
            nod = -25f * scowling,
            shake = wave(t, 0.085f) * (0.4f + 0.8f * charge) * (1f - fright),
            blinks = false,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val at = sinceBolt(t)
        val charge = charge(at)
        val now = pose(t, v, rig.body.kind)
        // The cloud hangs in the room, not on him, so it stays where it is while he jumps and trembles.
        fun room(point: Offset) = now.fromWorld(point, rig.body)
        val cloud = room(Offset(CENTRE + s * 118f + wave(t, 0.1f) * 1.5f, rig.body.top + 38f))
        val size = 29f * (0.85f + 0.25f * charge)
        val (top, underside) = v.of(listOf(MoPropGreyDark to MoPropCharcoal, MoPropSteel to MoPropNavy), salt = 3)

        val flashes = if (v.chance(40, salt = 2)) listOf(0f, 0.25f) else listOf(0f)
        flashes.forEachIndexed { index, from ->
            val lit = 1f - span(at, from + 0.1f, from + 0.2f)
            if (at < from || lit <= 0f) return@forEachIndexed
            // The second flash takes the other zigzag, so it reads as a new bolt and not the old one again.
            val zig = if (index == 0) 10f else -10f
            val x = cloud.x + s * 8f
            val floor = room(Offset(x, FEET)).y
            val points = (0..4).map { step ->
                val jag = if (step == 4) 0f else if (step % 2 == 0) -zig else zig
                Offset(x + jag, mix(cloud.y + size * 0.5f, floor, step / 4f))
            }
            polyline(MoPropYellow.copy(alpha = lit), 7f, points)
            sparkle(Offset(x, floor - 4f), 13f, 1f, MoPropYellow.copy(alpha = lit))
        }
        puff(cloud + Offset(0f, 7f), size, underside)
        puff(cloud, size, top)
        // It crackles to itself while it fills up again.
        val crackle = twitch(t, period = 0.7f, beat = 0.2f, offset = 0.1f) * charge
        sparkle(cloud + Offset(-s * size * 0.35f, size * 0.75f), 6f, 1f, MoPropYellow.copy(alpha = crackle))
    }

    override val sparkles get() = false
}

internal val angryActs1: List<MoAct> = listOf(
    HoldingItIn,
    ArmsTooShort,
    ColdShoulder,
    TappingTheWrist,
    ServiceBell,
    OwnStormCloud,
)
