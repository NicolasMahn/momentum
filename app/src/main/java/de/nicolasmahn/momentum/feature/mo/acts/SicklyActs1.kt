package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropMoon
import de.nicolasmahn.momentum.core.ui.theme.MoPropOrange
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPinkDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWater
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoSpark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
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
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.drop
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.puffAway
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.seen
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.swung
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Sickly, part one: two sneezes, a thermometer, a shelf that is too high and a brave face. Each loop is
 * cut into spans of its period, and every channel is zero at both ends of its span, which is what
 * hides the seam.
 */

private const val PI_F = PI.toFloat()

/** How far [p] is through the span [from]..[to], from 0 to 1. The spans are constants with from < to. */
private fun span(p: Float, from: Float, to: Float): Float = ((p - from) / (to - from)).coerceIn(0f, 1f)

/** 0 to 1 and back to 0 across the span: one hop, one squeeze, one flinch. */
private fun bump(p: Float, from: Float, to: Float): Float = sin(span(p, from, to) * PI_F)

/**
 * His medicine: a bottle standing on [foot], as tall as 50 at [size] 1. The cross on its label is
 * what tells it from any other jar.
 */
internal fun DrawScope.medicineBottle(foot: Offset, colours: Pair<Color, Color>, size: Float = 1f) {
    val (face, ledge) = colours
    fun part(x: Float, y: Float) = foot + Offset(x, y) * size
    chunk(part(0f, -21f), 34f * size, 38f * size, face, ledge, corner = 9f * size, drop = 4f * size)
    block(part(0f, -45f), 25f * size, 10f * size, MoPropWhite, corner = 3f * size)
    block(part(0f, -21f), 34f * size, 23f * size, MoPropCream, corner = 0f)
    block(part(0f, -21f), 17f * size, 6f * size, MoPropGreenDark, corner = 1f)
    block(part(0f, -21f), 6f * size, 17f * size, MoPropGreenDark, corner = 1f)
}

/**
 * A paper tissue pinched in the middle at [grip]: a crumpled peak above his mitten, and soft folds
 * that hang below it. [blown] pushes the hem sideways.
 */
private fun DrawScope.tissue(grip: Offset, colour: Color, blown: Float = 0f) {
    fun Path.to(x: Float, y: Float) = lineTo(grip.x + x, grip.y + y)
    fun Path.hem(controlX: Float, controlY: Float, x: Float, y: Float) =
        quadraticTo(grip.x + controlX + blown, grip.y + controlY, grip.x + x + blown, grip.y + y)
    val cloth = Path().apply {
        moveTo(grip.x - 5f, grip.y)
        hem(-12f, 14f, -23f, 33f)
        hem(-15f, 41f, -8f, 34f)
        hem(0f, 43f, 8f, 35f)
        hem(16f, 41f, 23f, 31f)
        quadraticTo(grip.x + 12f, grip.y + 14f, grip.x + 5f, grip.y)
        to(15f, -19f)
        to(4f, -14f)
        to(-4f, -23f)
        to(-14f, -16f)
        close()
    }
    drawPath(cloth, colour)
    for (fold in listOf(-1f, 1f)) limb(grip + Offset(fold * 2f, 8f), grip + Offset(fold * 8f + blown * 0.8f, 28f), MoPropShadow, 2.5f)
}

/** A tissue ready in one mitten, a tickle that builds, and a sneeze that blows his tip flat sideways. */
private object SidewaysSneeze : MoAct("sickly_sideways_sneeze", MoOccasion.Sickly) {
    private const val PERIOD = 4.4f
    private const val BLAST = 0.45f

    // The second, smaller sneeze of a double.
    private const val AGAIN = 0.62f

    // One foot goes home and then the other, and his body comes over with them.
    private const val HOME = 0.72f
    private const val STEP = 0.08f

    private const val ASIDE = 44f

    /** How far from his middle his lips are while he is turned [ASIDE], and how much lower than at rest. */
    private val LipsAside = Offset(63f, 20f)

    private fun p(t: Float) = cycle(t, PERIOD, offset = 0.2f)

    /** The way the flame is blown; the tissue waits in the mitten on the other side. */
    private fun dir(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    private fun again(v: MoVariant) = if (v.chance(30, salt = 3)) 0.5f else 0f

    /** The tip whipped over and boinging back, as a damped wobble that starts at [from]. */
    private fun boing(p: Float, from: Float): Float {
        val u = span(p, from, from + 0.35f)
        return span(p, from, from + 0.015f) * (1f - ease(u)) * cos(u * 5f * 2f * PI_F)
    }

    private fun blast(p: Float, v: MoVariant): Float = bump(p, BLAST, BLAST + 0.07f) + again(v) * bump(p, AGAIN, AGAIN + 0.06f)

    /** How far back the sneezes have thrown him by now: each one takes both feet off the floor. */
    private fun thrown(p: Float, v: MoVariant) = 14f * (ease(span(p, BLAST, BLAST + 0.05f)) + again(v) * ease(span(p, AGAIN, AGAIN + 0.04f)))

    private fun hop(p: Float, v: MoVariant) = 12f * (bump(p, BLAST, BLAST + 0.05f) + again(v) * bump(p, AGAIN, AGAIN + 0.04f))

    /** He whips away right before each of them, for it leaves him sideways, and comes back to the viewer more slowly: 1 is all the way. */
    private fun turnedAside(p: Float, v: MoVariant): Float {
        fun turn(from: Float, back: Float) = ease(span(p, from - 0.017f, from + 0.003f)) * (1f - ease(span(p, back, back + 0.08f)))
        return if (again(v) > 0f) max(turn(BLAST, back = 0.54f), turn(AGAIN, back = 0.71f)) else turn(BLAST, back = 0.6f)
    }

    /** The tissue comes up beside the mouth only once it is all over. */
    private fun tooLate(p: Float) = ease(span(p, 0.60f, 0.76f)) * (1f - ease(span(p, 0.86f, 1f)))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = p(t)
        val dir = dir(v)
        val tickle = ease(span(p, 0f, BLAST)) * (1f - span(p, BLAST, BLAST + 0.015f))
        val blast = blast(p, v)
        val whip = boing(p, BLAST) + again(v) * boing(p, AGAIN)
        val shut = blast > 0.05f
        // Only once his eyes are shut: a moment earlier they would fly open before the sneeze.
        val dazed = p >= BLAST + 0.01f && p < 0.80f

        val eye = when {
            shut -> MoEye(shape = MoEyeShape.Shut)
            dazed -> MoEye(iris = mix(0.55f, 0.76f, ease(span(p, 0.75f, 0.80f))), tear = mix(0.12f, 1f, span(p, BLAST, 0.80f)))
            // The spent tear fades back in as the next one wells up.
            p >= 0.80f -> MoEye(lidDrop = 0.2f * ease(span(p, 0.80f, 0.9f)), tear = mix(1f, 0.12f, ease(span(p, 0.80f, 1f))))
            else -> MoEye(lidDrop = 0.2f + 0.55f * tickle, gaze = Offset(0f, -0.3f * tickle), tear = 0.12f)
        }
        val figure = MoBodies.of(body)
        // Beside the mouth corner and under the eye, wherever this body keeps them.
        val atTheMouth = MoArm(Offset(-54f, figure.mouth.y + 14f - figure.shoulderY), bend = 0.5f)
        val waiting = MoArm(Offset(-32f, figure.mouth.y + 24f - figure.shoulderY), bend = 0.5f)
        val tissueArm = mix(waiting, atTheMouth, tooLate(p))
        val flung = span(p, BLAST, BLAST + 0.015f) * (1f - ease(span(p, 0.52f, 0.74f)))
        val turned = turnedAside(p, v)
        // The last of the breath takes him a little the other way first.
        val drawnBack = tickle * ease(span(p, BLAST - 0.1f, BLAST - 0.02f)) * (1f - turned)
        val facing = dir * (ASIDE * turned - 10f * drawnBack)
        // Under what leaves his mouth.
        val underIt = figure.reachTo(Offset(CENTRE + dir * 126f, figure.shoulderY + 42f), dir, facing)
        val freeArm = mix(MoArm.Down, MoArm(underIt, bend = 0.1f), flung).copy(inFront = false)
        val away = -dir * thrown(p, v)
        val hop = hop(p, v)
        fun leg(side: Float): MoLeg {
            // The foot on the side of home leads.
            val from = if (side == dir) HOME else HOME + STEP
            return MoLeg(
                lift = 8f * bump(p, from, from + STEP),
                swing = side * away * (1f - ease(span(p, from, from + STEP))),
                roll = -2f * hop,
            )
        }

        return moIdle(t, energy = 0.8f).copy(
            palette = MoPalettes.Queasy,
            leftEye = eye,
            rightEye = eye,
            brows = if (dazed && !shut) MoBrows(MoBrowKind.Raised, lift = 4f) else MoBrows(MoBrowKind.Worried, lift = 2f + 6f * tickle),
            mouth = when {
                shut -> MoMouth.Oh(size = 14f)
                dazed -> MoMouth.Wavy
                else -> MoMouth.Oh(size = 4f + 8f * tickle)
            },
            leftArm = if (dir > 0f) tissueArm else freeArm,
            rightArm = if (dir > 0f) freeArm else tissueArm,
            armsInFront = true,
            // His feet stay where the hop lands them, however he turns over them.
            legs = MoLegs(leg(-1f), leg(1f), turned = dir * 0.1f),
            facing = facing,
            nod = mix(-15f * tickle, 10f, turned),
            sway = moIdle(t, 0.8f).sway * (1f - tickle) - dir * 10f * tickle + dir * 85f * whip,
            flare = 14f * tickle - 12f * blast,
            squash = moIdle(t, 0.8f).squash + 0.05f * tickle - 0.10f * blast,
            tilt = -dir * 3f * tickle + dir * 5f * blast,
            // Aside, for what he lets fly to have its room in the picture.
            offset = Offset(-dir * 14f, -hop),
            hips = Offset(away * (1f - ease(span(p, HOME, HOME + 2f * STEP))), 0f),
            blinks = !shut,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val p = p(t)
        val dir = dir(v)
        val hand = if (dir > 0f) rig.leftHand else rig.rightHand
        tissue(
            hand,
            v.of(listOf(MoPropWhite, MoPropSky, MoPropPink), salt = 2),
            blown = wave(t, 1.7f) * 2f + dir * 12f * blast(p, v),
        )
        grip(rig, -dir)
        // It is on its own once it has left him, and does not come round with him.
        val lips = Offset(CENTRE + dir * LipsAside.x, rig.body.mouth.y + LipsAside.y)
        gust(lips, dir, span(p, BLAST, BLAST + 0.24f), 1f)
        if (again(v) > 0f) gust(lips, dir, span(p, AGAIN, AGAIN + 0.20f), 0.6f)
    }

    /**
     * The sneeze: air and drops that burst from his mouth in a fan, over the arm that flies out with
     * them, and end in sparks. All of it is gone by the time [u] reaches 1.
     */
    private fun DrawScope.gust(mouth: Offset, dir: Float, u: Float, size: Float) {
        if (u <= 0f || u >= 1f) return
        for (fan in -2..2) {
            // A little upward, which leaves the arm to be seen, and no steeper, or it goes through his eye.
            val angle = fan * 0.13f - 0.17f
            val way = Offset(dir * cos(angle), sin(angle))
            val reach = (if (fan % 2 == 0) 76f else 60f) * size
            val lips = mouth + way * 12f
            val front = lips + way * (reach * ease(u * 2.4f))
            limb(lips + way * (reach * ease(u * 2.6f - 0.5f)), front, MoPropWhite.copy(alpha = 1f - u), 6f * size)
            drawCircle(MoPropSky, 5f * size * (1f - u), front + way * 10f)
            if (fan % 2 == 0) {
                val spark = span(u, 0.25f, 1f)
                sparkle(lips + way * (reach + (4f + 16f * spark) * size), 11f * size * ease(spark * 4f), 1f, MoSpark.copy(alpha = 1f - spark * spark))
            }
        }
    }

    override val sparkles get() = false
}

/** He winds up for a sneeze in gasps, a tissue ready in one mitten and the other rising, hangs trembling at the top, and it fizzles into a squeak. */
private object SneezeThatNeverComes : MoAct("sickly_sneeze_that_never_comes", MoOccasion.Sickly) {
    private const val PERIOD = 6.8f
    private const val WOUND = 0.6f
    private const val SQUEAK = 0.70f

    /** Where he looks round for the rest of it. */
    private const val SEEKS = 0.76f
    private const val GIVES_UP = 0.97f

    private fun notches(v: MoVariant) = 2 + v.pick(3, salt = 1)

    private fun tissueSide(v: MoVariant) = if (v.chance(50, salt = 4)) 1f else -1f

    // Shifted so that t = 0 is the hold of the second gasp.
    private fun p(t: Float, v: MoVariant) = cycle(t, PERIOD, offset = 0.9f / notches(v))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = p(t, v)
        val notches = notches(v)
        val x = span(p, 0f, WOUND) * notches
        // A quick gasp and then a hold for every notch, and the lot let out again with the squeak.
        val wound = if (p < WOUND) (floor(x) + ease((x - floor(x)) * 2.5f)) / notches else 1f - ease(span(p, SQUEAK, 0.80f))
        val gasp = if (p < WOUND) bump(x - floor(x), 0f, 0.4f) else 0f
        // The mitten stays up after the squeak, still waiting for the rest of it.
        val mitten = if (p < WOUND) wound else 1f - ease(span(p, 0.80f, 0.9f))
        val squeak = bump(p, SQUEAK, SEEKS)
        val looking = p >= SEEKS && p < GIVES_UP
        val rear = if (v.chance(50, salt = 3)) 1f else -1f
        val hang = ease(span(p, 0.58f, 0.62f)) * (1f - span(p, 0.69f, 0.71f))
        val tissueSide = tissueSide(v)
        // Not on this side, not on that one, and he looks at us: we have not got it either.
        val facing = tissueSide * track(p, SEEKS to 0f, 0.805f to 22f, 0.825f to 22f, 0.88f to -30f, 0.9f to -30f, 0.935f to 0f)
        // His head goes further back with every gasp, and drops with the squeak.
        val nod = -25f * wound + 8f * bump(p, SQUEAK, 0.80f)
        val figure = MoBodies.of(body)
        // The tissue comes up beside his mouth with every gasp. It never covers it: the mouth is what
        // says a sneeze is on its way.
        val mouthY = figure.seen(figure.mouth, half = 6f, facing = 0f, nod).at.y
        // Down and out of the way while he looks round.
        val aside = ease(span(p, SQUEAK, SEEKS)) * (1f - ease(span(p, 0.9f, 1f)))
        val byTheMouth = Offset(CENTRE + tissueSide * (figure.shoulderHalf - 32f - 14f * wound + 10f * aside), mouthY + 26f - 10f * wound + 14f * aside)
        val holding = MoArm(figure.reachTo(byTheMouth, tissueSide, facing), bend = 0.5f)
        // Out past his silhouette and up to eye height, where a mitten reads against the background.
        val risen = swung(MoArm.Down, MoArm(Offset(34f, figure.eyeY - 10f - figure.shoulderY), bend = 0.35f), mitten)
        // Every gasp takes him a little further up on his toes, and the squeak drops him flat again.
        val tiptoe = MoLeg(roll = -26f * wound)

        val eye = when {
            squeak > 0.05f -> MoEye(shape = MoEyeShape.Shut)
            looking -> MoEye(iris = 0.7f, gaze = Offset(facing / 40f, 0f))
            p >= GIVES_UP -> MoEye(lidDrop = 0.15f * span(p, GIVES_UP, 1f))
            else -> MoEye(lidDrop = 0.15f + 0.6f * wound, gaze = Offset(0f, -0.4f * wound))
        }
        return moIdle(t, energy = 0.7f).copy(
            palette = MoPalettes.Queasy,
            leftEye = eye,
            rightEye = eye,
            brows = if (looking) MoBrows(MoBrowKind.Raised, skew = 5f) else MoBrows(MoBrowKind.Worried, lift = 8f * wound),
            mouth = when {
                p < SQUEAK -> MoMouth.Oh(size = 4f + 9f * wound + 2f * gasp)
                p < SEEKS -> MoMouth.Oh(size = 4f)
                // The flat mouth belongs to the looking around; the sag gives it back, so the
                // period ends on the same small Oh it started with and the loop has no seam.
                p < GIVES_UP -> MoMouth.Flat(width = 12f)
                else -> MoMouth.Oh(size = 4f)
            },
            leftArm = if (tissueSide < 0f) holding else risen,
            rightArm = if (tissueSide > 0f) holding else risen,
            armsInFront = true,
            facing = facing,
            nod = nod,
            legs = tiptoe.both(),
            hips = Offset(0f, -8f * wound),
            sway = moIdle(t, 0.7f).sway * (1f - wound) + rear * (36f * wound - 8f * squeak),
            flare = 20f * wound,
            squash = 0.02f + 0.07f * wound - 0.03f * squeak - 0.04f * bump(p, 0.92f, 1f),
            shake = wave(t, 0.05f) * 1.5f * hang,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        // All that comes of it is one tiny puff, and a flutter along the hem.
        val p = p(t, v)
        val side = tissueSide(v)
        tissue(
            if (side < 0f) rig.leftHand else rig.rightHand,
            v.of(listOf(MoPropWhite, MoPropSky, MoPropPink), salt = 2),
            blown = 5f * bump(p, SQUEAK, 0.80f) * wave(t, 0.16f),
        )
        grip(rig, side)
        puffAway(rig.mouth + Offset(-side * 12f, 8f), rig.mouth + Offset(-side * 38f, 12f), span(p, SQUEAK, 0.79f), size = 7f)
    }
}

/** A thermometer in the corner of his pout, and he is a flame, so of course it tops out: the column hits the end and rattles it. */
private object ThermometerTopsOut : MoAct("sickly_thermometer_tops_out", MoOccasion.Sickly, intensity = MoIntensity.Mild) {
    private const val BREATH = 2.8f

    // Seven seconds in is the middle of the third breath, the big one, so that is what t = 0 shows.
    private fun clock(t: Float) = t + 7f

    private fun breath(t: Float) = pulse(clock(t), BREATH)

    /** Every third breath runs the column to the end. Breath is 0 where this switches, so it never shows. */
    private fun big(t: Float) = if (cycle(clock(t), BREATH * 3f) > 2f / 3f) 1f else 0f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    /** Some days he steadies it, by the broad end, where he leaves the scale to be read. */
    private fun steadies(v: MoVariant) = v.chance(40, salt = 4)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val breath = breath(t)
        val up = big(t) * ease((breath - 0.7f) / 0.2f)
        // Both eyes cross down onto the tube, the far one further, until the glance up at the viewer.
        val far = MoEye(gaze = Offset(mix(s * 0.9f, 0f, up), mix(0.9f, -0.3f, up)), lidDrop = 0.25f * (1f - up))
        val near = MoEye(gaze = Offset(mix(s * 0.4f, 0f, up), mix(0.9f, -0.3f, up)), lidDrop = 0.25f * (1f - up))
        val figure = MoBodies.of(body)
        val steady = MoArm(figure.reachTo(figure.mouth + Offset(s * 78f, 48f), s, facing = 0f), bend = 0.4f, hold = MoHold.Pinched)
        val steadies = steadies(v)

        return moIdle(t, energy = 0.7f).copy(
            leftEye = if (s > 0f) far else near,
            rightEye = if (s > 0f) near else far,
            brows = if (up > 0.5f) MoBrows(MoBrowKind.Raised, lift = 5f) else MoBrows(MoBrowKind.Worried),
            mouth = MoMouth.Pout,
            leftArm = if (steadies && s < 0f) steady else MoArm.Down,
            rightArm = if (steadies && s > 0f) steady else MoArm.Down,
            armsInFront = steadies,
            flare = 8f * breath,
            squash = 0.02f * breath,
            tilt = s * 2f,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        val colour = v.of(listOf(MoPropPink, MoPropOrange, MoPropRed), salt = 2)
        val (glass, edge) = v.of(listOf(MoPropSilver to MoPropSteel, MoPropMoon to MoPropSand), salt = 3)
        val level = 0.30f + breath(t) * (0.30f + 0.40f * big(t))
        val full = ease((level - 0.9f) / 0.1f)
        withTransform({
            translate(rig.mouth.x + s * 7f, rig.mouth.y + 7f)
            scale(s, 1f, Offset.Zero)
            rotate(29f + wave(t, 0.09f) * 2f * full, Offset.Zero)
        }) {
            // The metal end is in his mouth and the broad end with the scale sticks out. With a
            // ball out there instead it is a lollipop, and a thin one is a cigarette.
            limb(Offset(0f, 0f), Offset(16f, 0f), MoPropSteel, 8f)
            chunk(Offset(46f, 0f), width = 62f, height = 21f, colour = glass, ledge = edge, corner = 9f, drop = 3f)
            limb(Offset(24f, -4f), Offset(68f, -4f), MoPropCharcoal, 8f)
            limb(Offset(24f, -4f), Offset(24f + 44f * level, -4f), colour, 5.5f)
            for (mark in 0..4) limb(Offset(27f + 9.5f * mark, 3.5f), Offset(27f + 9.5f * mark, 6.5f), MoPropGreyDark, 2.2f)
            // Nothing is let off at the end, or he smokes: it only knocks.
            // Round his mitten where he has that end in it, and lower, clear of the arm above.
            val held = steadies(v)
            for (knock in -1..1) {
                val angle = knock * 0.75f + if (held) 0.4f else 0f
                val way = Offset(cos(angle), sin(angle))
                val end = Offset(75f, 0f) + way * if (held) 26f else 7f
                limb(end, end + way * 8f, colour.copy(alpha = full), 4f)
            }
        }
        if (steadies(v)) grip(rig, s)
    }
}

/** His pill bottle stands on a shelf he cannot reach: hops, each weaker, or one last stretch on his toes, and a pleading look. */
private object TopShelf : MoAct("sickly_top_shelf", MoOccasion.Sickly) {
    private const val PERIOD = 5.6f

    /** As high as the tip of his flame, so it is out of reach at a glance and not only by a hop. */
    private const val SHELF_Y = 86f

    private fun p(t: Float) = cycle(t, PERIOD, offset = 0.07f)

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    /** How much of the reach is left in him: all of it for the hops, a third while he gets his breath back. */
    private fun reach(p: Float) = mix(1f, 0.35f, ease(span(p, 0.40f, 0.50f)) * (1f - ease(span(p, 0.85f, 1f))))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = p(t)
        val s = side(v)
        val r = reach(p)
        val third = if (v.pick(2, salt = 3) == 1) 1f else 0f
        val first = bump(p, 0f, 0.14f)
        val second = bump(p, 0.16f, 0.28f)
        val last = bump(p, 0.30f, 0.40f) * third
        val hop = first * 30f + second * 18f + last * 7f
        // On the days without a third hop he tries it from the tips of his toes.
        val tiptoe = ease(span(p, 0.28f, 0.33f)) * (1f - ease(span(p, 0.40f, 0.45f))) * (1f - third)
        val crouch = bump(p, 0.14f, 0.16f) + bump(p, 0.28f, 0.30f) * third + bump(p, 0.88f, 1f) * 1.25f
        val spent = ease(span(p, 0.40f, 0.50f)) * (1f - ease(span(p, 0.80f, 0.88f)))
        // He looks away from the bottle, at you, and back up again.
        val pleading = ease(span(p, 0.52f, 0.59f)) * (1f - ease(span(p, 0.77f, 0.84f)))
        val facing = s * mix(38f, 10f, pleading)
        val eye = MoEye(
            gaze = Offset(s * 0.5f * (1f - pleading), mix(-0.8f, -0.2f, pleading)),
            lid = mix(-0.2f * spent, -0.3f, pleading),
            scale = 1f + 0.05f * pleading,
        )
        val figure = MoBodies.of(body)
        fun hand(side: Float, out: Float, down: Float) = figure.reachTo(Offset(CENTRE + side * out, figure.shoulderY + down), side, facing)
        // Out of breath he still holds it out to the bottle, only not up any more. It is his far arm, so it reaches out from behind him.
        val reaching = mix(MoArm(hand(s, 132f, 2f), bend = 0.2f), MoArm(hand(s, 126f, -76f), bend = 0.15f), (r - 0.35f) / 0.65f)
        // The free arm throws itself up with each hop, the way anyone reaching for a top shelf does.
        val free = MoArm(hand(-s, 136f, -2f - 18f * hop / 30f), bend = 0.1f + 0.2f * hop / 30f)
        val balancing = mix(MoArm.Down, free, (r - 0.35f) / 0.65f)

        return moIdle(t, energy = 0.8f).copy(
            palette = MoPalettes.Queasy,
            leftEye = eye,
            rightEye = eye,
            brows = MoBrows(MoBrowKind.Worried, lift = 3f + 2f * pleading),
            mouth = if (spent > 0.5f) MoMouth.Oh(size = 6f + 3f * pulse(t, 0.5f)) else MoMouth.Flat(width = 10f),
            leftArm = if (s < 0f) reaching else balancing,
            rightArm = if (s < 0f) balancing else reaching,
            // His toes hang down in the air and are the last to leave the floor when he stretches.
            legs = MoLeg(roll = -34f * max(ease(hop / 10f), tiptoe)).both().copy(turned = s * 0.3f),
            facing = facing,
            // Up to the bottle, and hanging while he gets his breath back.
            nod = mix(mix(-25f, 6f, spent), 0f, pleading),
            // The tip bends toward the bottle like a third hand, and further at the top of a hop.
            sway = moIdle(t, 0.8f).sway * (1f - r) + s * (18f * r + 8f * (first + second * 0.6f)),
            flare = mix(-8f, 10f, (r - 0.35f) / 0.65f),
            squash = 0.06f * (first + second * 0.7f + last * 0.4f) - 0.04f * crouch - 0.03f * spent,
            tilt = s * 1.5f * r,
            offset = Offset(0f, -hop),
            hips = Offset(0f, 7f * crouch - 9f * tiptoe),
            shake = wave(t, 1.1f) * 1.5f * spent + wave(t, 0.09f) * 1.2f * tiptoe,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant, picture: Rect) {
        val s = side(v)
        val x = CENTRE + s * 127f
        val colours = v.of(
            listOf(MoPropTeal to MoPropTealDark, MoPropSky to MoPropBlueDark, MoPropPink to MoPropPinkDark),
            salt = 2,
        )
        // The board comes in from the edge of the picture, where its wall is. One that ends in the
        // open floats.
        val wall = if (s < 0f) picture.left else picture.right
        val end = x - s * 27f
        val left = min(wall, end)
        val length = abs(wall - end)
        shape(MoPropWoodDark, wall - s * 3f to SHELF_Y + 10f, wall - s * 3f to SHELF_Y + 34f, x - s * 6f to SHELF_Y + 10f)
        drawRect(MoPropWoodDark, Offset(left, SHELF_Y), Size(length, 13f))
        drawRect(MoPropWood, Offset(left, SHELF_Y), Size(length, 8f))
        // It rocks in the warm draught that rises from him, most while he is right under it.
        val foot = Offset(x, SHELF_Y)
        rotate(wave(t, 0.4f) * 2f * reach(p(t)), foot) { medicineBottle(foot, colours, size = 1.1f) }
    }

    // Blazing's sparkles would sit on the shelf and the bottle.
    override val sparkles get() = false
}

/** Wilted and green, he notices you and puts on a brave face for one proud beat before it slides off again. */
private object SicklyBraveFace : MoAct("sickly_brave_face", MoOccasion.Sickly) {
    private const val PERIOD = 7f

    /** How much of the brave face is up: 0 wilted, 1 for the proud beat, then a slow slide back. */
    private fun bravery(t: Float, v: MoVariant): Float {
        val p = cycle(t, PERIOD, offset = 0.4f)
        val hold = v.between(0.18f, 0.30f, salt = 1)
        return ease(span(p, 0.15f, 0.30f)) * (1f - ease(span(p, 0.30f + hold, 0.90f)))
    }

    private fun gritted(v: MoVariant) = v.chance(60, salt = 2)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = cycle(t, PERIOD, offset = 0.4f)
        val b = bravery(t, v)
        val drift = if (v.chance(50, salt = 3)) 1f else -1f
        // He notices the viewer a beat before he straightens, and the glance melts into the brave face.
        val noticing = ease(span(p, 0.10f, 0.13f)) * (1f - ease(span(p, 0.20f, 0.30f)))
        val wilt = (1f - b) * (1f - noticing)
        val tremble = ease((b - 0.9f) / 0.1f)
        val eye = MoEye(
            lidDrop = 0.45f * wilt + 0.2f * noticing,
            gaze = Offset(drift * 0.6f, 0.6f) * wilt + Offset(0f, -0.2f) * noticing,
        )
        val hip = mix(MoArm.Down, MoArm.Hip, b)
        // As high as his eyes and swinging: any lower it is a fist held out.
        val greeting = swung(MoArm.Down, MoArm(Offset(33f + wave(t + 0.1f, 0.6f) * 10f, -50f), bend = 0.4f), b)

        return moIdle(t, energy = 0.6f).copy(
            palette = MoPalettes.Queasy,
            leftEye = eye,
            rightEye = eye,
            // The brows never join in, which is half of what gives him away.
            brows = MoBrows(MoBrowKind.Worried, lift = 6f * b + 4f * noticing),
            mouth = when {
                b < 0.3f -> MoMouth.Wavy
                gritted(v) && b >= 0.7f -> MoMouth.Gritted
                else -> {
                    val smile = if (gritted(v)) 0f else ease(span(b, 0.3f, 0.7f))
                    MoMouth.Smile(width = 10f + 14f * smile + wave(t, 0.13f) * 1.5f * tremble, depth = 6f + 11f * smile)
                }
            },
            leftArm = hip,
            rightArm = if (v.chance(50, salt = 4)) greeting else hip,
            // Wilted, the tip curls over; brave, it stands straight and only the idle sway is left.
            // Wilted keeps a share of it, and his breath: a flame that holds perfectly still for
            // two seconds looks like a frozen frame, not like Mo.
            sway = moIdle(t, 0.6f).sway * (0.4f + 0.6f * b) + 22f * (1f - b),
            flare = -10f + 20f * b,
            squash = moIdle(t, 0.6f).squash - 0.03f + 0.06f * b,
            shake = wave(t, 0.07f) * 1.2f * tremble,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        // A closed smile alone looks cheerful, so that one always sweats.
        if (gritted(v) && !v.chance(65, salt = 5)) return
        // The one drop of sweat that gives him away, only while the face is up.
        val fall = cycle(t, 1.6f, offset = 0.25f)
        drop(rig.rightEye + Offset(33f, -40f + 30f * fall), 8f * ease(fall / 0.15f), MoPropWater.copy(alpha = bravery(t, v) * (1f - fall * fall)))
    }
}

internal val sicklyActs1: List<MoAct> = listOf(
    SidewaysSneeze,
    SneezeThatNeverComes,
    ThermometerTopsOut,
    TopShelf,
    SicklyBraveFace,
)
