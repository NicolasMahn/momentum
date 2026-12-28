package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.util.lerp
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropCharcoal
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrass
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrey
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropLeaf
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropPink
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropSand
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWood
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoSpark
import de.nicolasmahn.momentum.domain.mo.MoIntensity
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.feature.mo.CENTRE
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
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.fromWorld
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.polyline
import de.nicolasmahn.momentum.feature.mo.puffAway
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.threadFromAbove
import de.nicolasmahn.momentum.feature.mo.toWorld
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.twitch
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * More of a good day: things he plays with when everything is done. The toys are his own size and
 * sit in his mittens, so each act is one picture: Mo and the one thing he is happy about.
 */

private const val TURN = 2f * PI.toFloat()

/** The reach of a hand that stays where [reach] has it on a Mo who looks at the viewer, while the shoulder goes round with him. */
private fun MoBody.still(reach: Offset, side: Float, facing: Float): Offset =
    reachTo(Offset(CENTRE + side * (shoulderHalf + reach.x), shoulderY + reach.y), side, facing)

/** A finished day: he holds a pinwheel up beside his tip and looks up at it, his own warm air keeps it turning, and when it whirls he grins at us. */
private object PinwheelWarmth : MoAct("happy_pinwheel_warmth", MoOccasion.Happy, intensity = MoIntensity.Mild) {
    private const val BREATH = 4.2f
    private const val LAZY = 1.6f
    private const val WHIRL = 5.5f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 4)) 1f else -1f

    // Squared, so the pride comes late and briefly and most of the breath is the lazy spin.
    private fun boost(t: Float) = pulse(t, BREATH).let { it * it }

    /** The wheel's angle: the exact integral of its speed, so it whirls and eases but never jumps. */
    private fun turned(t: Float, v: MoVariant): Float {
        val breath = cycle(t, BREATH) * TURN
        val whirled = BREATH / (2f * TURN) * (sin(2f * breath) / 8f - sin(breath))
        val steady = cycle(t, TURN / (LAZY + 0.375f * WHIRL)) * TURN
        return (if (v.chance(50, salt = 5)) 1f else -1f) * (steady + WHIRL * whirled)
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val b = boost(t)
        val side = side(v)
        val idle = moIdle(t)
        // He admires it, and turns to us when it goes fastest: that was him.
        val proud = ease((b - 0.2f) / 0.5f)
        val facing = side * mix(38f, 10f, proud)
        val holding = MoArm(MoBodies.of(body).still(Offset(34f, -30f), side, facing), bend = 0.15f)
        val look = MoEye(gaze = Offset(side * 0.5f, -0.6f) * (1f - proud), scale = 1f + 0.06f * b)
        return idle.copy(
            leftEye = look,
            rightEye = look,
            brows = MoBrows(MoBrowKind.Raised, lift = 2f + 4f * b),
            mouth = if (b > 0.5f) MoMouth.Grin(open = 0.6f) else MoMouth.Smile(),
            leftArm = if (side < 0f) holding else MoArm.Hip,
            rightArm = if (side > 0f) holding else MoArm.Hip,
            legs = MoLegs(turned = side * 0.3f),
            facing = facing,
            nod = mix(-18f, 0f, proud),
            flare = 14f * b,
            squash = idle.squash + 0.025f * b,
            // He leans back from the wheel as he swells, which also keeps it inside the picture.
            tilt = -side * (1.5f + 1.5f * b),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val side = side(v)
        val b = boost(t)
        val hand = if (side < 0f) rig.leftHand else rig.rightHand
        val hub = Offset(hand.x - side * 6f, rig.body.top + 30f)

        // The warm air off his tip, on its way to the wheel: long level waves, because a short
        // bent stroke in the air is a bird. It starts further out where he slopes away further, on his
        // left, and where his tip curls over to the right when he is low.
        val clear = if (side < 0f || rig.body.kind == MoBodyKind.Low) 36f else 22f
        for (index in 0..1) {
            val drift = cycle(t, 1.7f, offset = 0.2f + index * 0.5f)
            val from = rig.tip + Offset(side * (clear + 16f * drift), 1f + index * 13f)
            val air = MoPropWhite.copy(alpha = (0.45f + 0.4f * b) * sin(drift * PI.toFloat()))
            polyline(air, 4f, List(9) { step -> from + Offset(side * 4f * step, 4f * sin(step * 0.8f + drift * TURN)) })
        }

        // The stick comes out under his mitten too, as one he has hold of does.
        limb(hand + Offset(side * 1f, 28f), hub, MoPropWood, 5f)
        grip(rig, side)

        val colours = listOf(MoPropRed, MoPropSky, MoPropYellow, MoPropMint, MoPropPink)
        val first = v.pick(colours.size, salt = 1)
        val second = (first + 1 + v.pick(colours.size - 1, salt = 2)) % colours.size
        val blades = if (v.chance(50, salt = 3)) 4 else 6
        val angle = turned(t, v)
        // Each blade leans the way the wheel turns, as a folded paper blade would.
        val lean = (if (v.chance(50, salt = 5)) 1f else -1f) * 0.61f * TURN / blades
        for (blade in 0 until blades) {
            val at = angle + blade * TURN / blades
            val point = hub + Offset(cos(at), sin(at)) * 38f
            val fold = hub + Offset(cos(at + lean), sin(at + lean)) * 27f
            shape(colours[if (blade % 2 == 0) first else second], hub.x to hub.y, point.x to point.y, fold.x to fold.y)
        }
        drawCircle(MoPropGold, 6f, hub)
    }

    override val sparkles get() = false
}

/** A finished day: he plays a little squeezebox with his eyes shut, and rises on his toes with every breath of its bellows. */
private object Squeezebox : MoAct("happy_squeezebox", MoOccasion.Happy, intensity = MoIntensity.Mild) {
    /** One breath of the bellows: a waltz or a polka. */
    private fun tempo(v: MoVariant) = if (v.chance(50, salt = 3)) 1.8f else 1.1f

    // Half a breath in, so the first frame shows the bellows pulled wide.
    private fun wide(t: Float, v: MoVariant) = pulse(t + tempo(v) / 2f, tempo(v))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val p = wide(t, v)
        val shape = MoBodies.of(body)
        // Low enough that the boxes stay under his mouth on either body.
        val hold = MoArm(Offset(-36f + 38f * p, shape.mouth.y + 42f - shape.shoulderY), bend = 0.35f)
        val lean = if (v.chance(50, salt = 4)) 1f else -1f
        return moIdle(t).copy(
            leftEye = MoEye(shape = MoEyeShape.Shut),
            rightEye = MoEye(shape = MoEyeShape.Shut),
            brows = MoBrows(MoBrowKind.Raised, lift = 3f + 2f * p),
            mouth = if (p > 0.5f) MoMouth.Oh(size = 6f + 3f * p) else MoMouth.Smile(),
            leftArm = hold,
            rightArm = hold,
            armsInFront = true,
            squash = 0.045f * p - 0.025f,
            flare = 12f * p,
            legs = MoLeg(roll = -18f * p).both(),
            hips = Offset(0f, -5f * p),
            // He rocks over three breaths, so the lean and the bellows never line up the same way twice in a row.
            tilt = lean * 4f * wave(t, tempo(v) * 3f),
            blinks = false,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val (colour, ledge) = v.of(
            listOf(MoPropRed to MoPropRedDark, MoPropTeal to MoPropTealDark, MoPropPurple to MoPropPurpleDark),
            salt = 1,
        )
        // Far enough in that his mittens, round their outer ends, leave the buttons in view.
        val left = rig.leftHand + Offset(19f, 0f)
        val right = rig.rightHand + Offset(-19f, 0f)
        val from = left.x + 11f
        val to = right.x - 11f
        block(Offset((from + to) / 2f, left.y), to - from, 34f, MoPropCharcoal, corner = 3f)
        for (fold in 0..6) {
            val x = lerp(from + 5f, to - 5f, fold / 6f)
            limb(Offset(x, left.y - 19f), Offset(x, left.y + 19f), MoPropCream, 5f)
        }
        chunk(left, 26f, 42f, colour, ledge, corner = 7f)
        chunk(right, 26f, 42f, colour, ledge, corner = 7f)
        block(left + Offset(0f, -2.5f), 8f, 28f, MoPropCream, corner = 3f)
        for (button in -1..1) drawCircle(MoPropCream, 3f, right + Offset(0f, -2.5f + button * 11f))
        for (side in listOf(-1f, 1f)) grip(rig, side)

        // He is the bellows himself: every squeeze lets a little puff out of his tip.
        puffAway(rig.tip + Offset(8f, -14f), rig.tip + Offset(16f, -44f), cycle(t, tempo(v), offset = -0.3f) / 0.6f, size = 10f)
    }

    override fun DrawScope.foreground(t: Float, v: MoVariant) {
        val colour = v.of(listOf(MoPropYellow, MoPropPink, MoPropSky, MoPropMint), salt = 2)
        // The notes leave on the side away from his tip, and do not rock with him.
        for (index in 0..1) {
            val rise = cycle(t, tempo(v) * 1.5f, offset = 0.3f + index * 0.5f)
            val head = Offset(-8f - rise * 20f + sin(rise * 6f + index * 2f) * 6f, 304f - rise * 170f)
            val fade = colour.copy(alpha = ease(rise * 6f) * (1f - rise * rise))
            oval(head, 7f, 5.5f, fade)
            limb(head + Offset(6f, 0f), head + Offset(6f, -22f), fade, 3.5f)
            limb(head + Offset(6f, -22f), head + Offset(15f, -17f), fade, 3.5f)
        }
    }

    override val sparkles get() = false
}

/** A day worth a sparkler: he draws one big figure in the air, and it stays behind as light. */
private object SparklerDrawing : MoAct("happy_sparkler_drawing", MoOccasion.Happy) {
    /** How much of the figure stays lit behind the sparkler, in radians of its turn. */
    private const val TRAIL = 5.2f
    private const val BANDS = 16
    private const val STEPS = 6

    private fun side(v: MoVariant) = if (v.chance(50, salt = 3)) 1f else -1f

    private fun round(v: MoVariant) = v.between(2.8f, 3.8f, salt = 4)

    private fun turn(t: Float, v: MoVariant) = cycle(t, round(v)) * TURN

    /** From 0, his eyes on the light, to 1, his face to us: as every second figure closes, to see that we have seen it. */
    private fun glance(t: Float, v: MoVariant) = track(cycle(t, 2f * round(v)) * 2f, 0.78f to 0f, 0.88f to 1f, 1.02f to 1f, 1.13f to 0f)

    /** The figure as one smooth closed stroke, from -1 to 1 on both axes: a heart, a star or a flower. */
    private fun figure(u: Float, v: MoVariant): Offset = when (v.pick(3, salt = 1)) {
        0 -> Offset(sin(u).pow(3), -(13f * cos(u) - 5f * cos(2f * u) - 2f * cos(3f * u) - cos(4f * u)) / 16f - 0.15f)
        1 -> star(u)
        // Five round petals that meet in a notch: with a wavy edge it is a star again.
        else -> (0.4f + 0.6f * abs(cos(2.5f * u))).let { Offset(it * sin(u), -it * cos(u)) }
    }

    /** Straight from point to notch to point: a star whose sides bend is a flower. */
    private fun star(u: Float): Offset {
        val along = (u / TURN).mod(1f) * 10f
        val corner = along.toInt()
        fun at(index: Int) = (index * TURN / 10f).let { Offset(sin(it), -cos(it)) * if (index % 2 == 0) 1f else 0.42f }
        return lerp(at(corner), at(corner + 1), along - corner)
    }

    /** Where the light is in the still air beside his tip, clear of his face on either body. */
    private fun light(u: Float, v: MoVariant): Offset {
        val at = figure(u, v)
        return Offset(CENTRE + side(v) * (100f + 38f * at.x), 128f + 58f * at.y)
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val at = figure(turn(t, v), v)
        val side = side(v)
        val glance = glance(t, v)
        val facing = side * mix(38f, 10f, glance)
        val figure = MoBodies.of(body)
        val wand = MoArm(figure.still(Offset(30f + 14f * at.x, -58f + 16f * at.y), side, facing), bend = 0.3f)
        val free = MoArm(figure.still(Offset(36f, 8f - 6f * at.x), -side, facing), bend = 0.2f)
        val look = MoEye(gaze = Offset(side * (0.4f + 0.3f * at.x), -0.6f + 0.3f * at.y) * (1f - glance))
        return moIdle(t, energy = 1.2f).copy(
            leftEye = look,
            rightEye = look,
            mouth = MoMouth.Grin(open = 0.75f),
            leftArm = if (side < 0f) wand else free,
            rightArm = if (side > 0f) wand else free,
            legs = MoLegs(turned = side * 0.3f),
            facing = facing,
            nod = mix(-18f + 5f * at.y, 0f, glance),
            tilt = side * 3f * at.x,
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val pose = pose(t, v, rig.body.kind)
        val u = turn(t, v)
        val side = side(v)
        val colour = v.of(listOf(MoPropGold, MoPropPink, MoPropSky, MoPropMint), salt = 2)
        // The figure hangs still in the air while he leans into it.
        fun lit(back: Float) = pose.fromWorld(light(u - back, v), rig.body)

        // Bands with flat ends, so the fading stroke never overlaps itself into beads.
        val step = TRAIL / (BANDS * STEPS)
        for (band in BANDS - 1 downTo 0) {
            val fresh = 1f - band / BANDS.toFloat()
            val stroke = Path().apply {
                val start = lit(band * STEPS * step)
                moveTo(start.x, start.y)
                for (index in 1..STEPS) lit((band * STEPS + index) * step).let { lineTo(it.x, it.y) }
            }
            drawPath(
                stroke,
                colour.copy(alpha = 0.2f + 0.8f * fresh),
                style = Stroke(width = 3.5f + 5f * fresh, cap = StrokeCap.Butt, join = StrokeJoin.Round),
            )
        }

        val end = lit(0f)
        limb(if (side < 0f) rig.leftHand else rig.rightHand, end, MoPropGrey, 3.5f)
        grip(rig, side)
        sparkle(end, 15f + 3f * wave(t, 0.09f), 1f, MoSpark)
        for (index in 0..2) {
            val angle = t * 9f + index * TURN / 3f
            val out = 9f + 7f * cycle(t, 0.31f, offset = index / 3f)
            sparkle(end + Offset(cos(angle), sin(angle)) * out, 4f, 1f, MoPropWhite)
        }
    }

    override val sparkles get() = false
}

/** A finished day: he swings on a garden swing, legs out as he flies forward and tucked on the way back, and laughs over at us. */
private object GardenSwing : MoAct("happy_garden_swing", MoOccasion.Happy, intensity = MoIntensity.Mild) {
    private const val PERIOD = 2.6f
    private const val BEAM = 23f
    private const val SEAT_LIFT = 28f

    /** The middle of the seat, right under the end of him, and how much of its length is seen from the side. */
    private const val SEAT_Y = 400f
    private const val SEAT_WIDE = 132f

    /**
     * The ropes, out from his middle, for he sits half turned to us: the near one passes before him and the far one behind.
     * Holding on, he pulls both a little out of their way.
     */
    private const val NEAR_ROPE = -58f
    private const val FAR_ROPE = 62f
    private const val NEAR_HAND = -56f
    private const val FAR_HAND = 107f
    private const val HANDS_Y = 256f

    /** The leaves on the branch, clear of his tip: where along it, and how far off straight down each hangs. */
    private val Leaves = listOf(-146f to 30f, -122f to -28f, -78f to 24f, -52f to -36f, 64f to 34f, 86f to -20f, 126f to 26f, 148f to -34f)

    /** How far the ropes swing out, in degrees. */
    private fun reach(v: MoVariant) = v.between(6.4f, 7.6f, salt = 3)

    /** The way he faces. */
    private fun ahead(v: MoVariant) = if (v.chance(50, salt = 4)) 1f else -1f

    // A quarter in, so the first frame is the high point at the front end.
    private fun swing(t: Float, v: MoVariant) = ahead(v) * wave(t + PERIOD / 4f, PERIOD)

    /** How far his legs are out in front of him, from 0 to 1: they lead, and take him up. */
    private fun kick(t: Float) = pulse(t + PERIOD / 2f + 0.15f, PERIOD)

    /** From 0, his eyes on the way, to 1, his face to us: on every second way back. */
    private fun glance(t: Float) = track(cycle(t, 2f * PERIOD) * 2f * PERIOD, 0.1f to 0f, 0.4f to 1f, 1f to 1f, 1.35f to 0f)

    private fun hand(near: Boolean, v: MoVariant) = Offset(CENTRE + ahead(v) * (if (near) NEAR_HAND else FAR_HAND), HANDS_Y)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val d = ahead(v)
        val s = swing(t, v)
        val kick = kick(t)
        val glance = glance(t)
        val speed = swing(t + PERIOD / 4f, v)
        val facing = d * mix(50f, 15f, glance)
        val angle = reach(v) * s * PI.toFloat() / 180f
        // A real pendulum about the beam, so the ropes stay tied to it; only the rise is a little generous.
        val rope = SEAT_Y - SEAT_LIFT - BEAM
        val idle = moIdle(t, energy = 0.6f)
        val eye = if (abs(s) < 0.45f) MoEye(shape = MoEyeShape.Happy) else MoEye(gaze = Offset(d * 0.4f * (1f - glance), -0.2f))
        fun holding(side: Float) = MoArm(MoBodies.of(body).reachTo(hand(near = side != d, v), side, facing), bend = 0.2f)
        return idle.copy(
            leftEye = eye,
            rightEye = eye,
            mouth = MoMouth.Grin(open = 0.4f + 0.4f * abs(s)),
            leftArm = holding(-1f),
            rightArm = holding(1f),
            legs = MoLegs(dangling(t, v, -1f), dangling(t, v, 1f), turned = d),
            facing = facing,
            // Up into the sky at the front end, and down to where he is about to fly at the other.
            nod = -8f * d * s,
            // The tip streams behind the motion.
            sway = idle.sway - 16f * speed,
            squash = 0.02f * s * s,
            // He leans back into the ropes on the way up and over his knees on the way back.
            tilt = -reach(v) * s - d * mix(-5f, 6f, kick),
            offset = Offset(rope * sin(angle), -SEAT_LIFT - rope * (1f - cos(angle)) - 8f * s * s),
            blinks = false,
        )
    }

    /** The leg on his [side], out in front of the seat or tucked in under it. The near one comes a moment later. */
    private fun dangling(t: Float, v: MoVariant, side: Float): MoLeg {
        val d = ahead(v)
        val near = side != d
        val kick = kick(if (near) t - 0.1f else t)
        val foot = if (near) mix(-28f, 48f, kick) else mix(-6f, 66f, kick)
        // A swing counts outward from under his hip, and turned like this the hips are 9 to either side of his middle.
        return MoLeg(lift = mix(4f, 26f, kick), swing = side * d * (foot - 6f) - 9f, roll = mix(-20f, 30f, kick))
    }

    /**
     * The branch the ropes are tied to, right across the [picture]. It has no posts: his world
     * breathes a little with him, and a frame between the floor and the top of the picture would be
     * seen to stretch.
     */
    override fun DrawScope.world(t: Float, v: MoVariant, picture: Rect) =
        clipRect(picture.left, picture.top, picture.right, picture.bottom) {
            for ((x, turn) in Leaves) leaf(Offset(CENTRE + x, BEAM), turn + 5f * wave(t + x * 0.02f, 3.4f), MoPropGrass)
            chunk(Offset(picture.center.x, BEAM), picture.width, 15f, MoPropWood, MoPropWoodDark, corner = 0f)
            for ((x, turn) in Leaves) leaf(Offset(CENTRE + x + 9f, BEAM + 2f), turn * 0.6f + 5f * wave(t + x * 0.03f, 2.9f), MoPropLeaf)

            // What is behind him: the seat, which his legs hang over, and the far rope.
            val pose = pose(t, v, MoBodyKind.Tall)
            val d = ahead(v)
            fun drawn(point: Offset) = pose.toWorld(point, MoBodies.Tall)
            val (seat, ledge) = v.of(
                listOf(MoPropWood to MoPropWoodDark, MoPropRed to MoPropRedDark, MoPropTeal to MoPropTealDark),
                salt = 1,
            )
            rope(Offset(CENTRE + d * FAR_ROPE, BEAM), drawn(hand(near = false, v)), drawn(Offset(CENTRE + d * FAR_ROPE, SEAT_Y)), v)
            val middle = drawn(Offset(CENTRE + d * (NEAR_ROPE + FAR_ROPE) / 2f, SEAT_Y))
            withTransform({ rotate(pose.tilt, middle) }) { chunk(middle, SEAT_WIDE, 13f, seat, ledge, corner = 6f) }
        }

    /** One rope, from its [knot] on the branch through his [hand] to its [end] of the seat. */
    private fun DrawScope.rope(knot: Offset, hand: Offset, end: Offset, v: MoVariant) {
        val colour = v.of(listOf(MoPropSand, MoPropCream), salt = 2)
        limb(knot, hand, colour, 5f)
        limb(hand, end, colour, 5f)
        drawCircle(colour, 5f, knot)
    }

    /** One leaf hanging from [stem], turned by [degrees] off straight down. */
    private fun DrawScope.leaf(stem: Offset, degrees: Float, colour: Color) = withTransform({ rotate(degrees, stem) }) {
        oval(stem + Offset(0f, 15f), 7f, 13f, colour)
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val d = ahead(v)
        val knot = pose(t, v, rig.body.kind).fromWorld(Offset(CENTRE + d * NEAR_ROPE, BEAM), rig.body)
        rope(knot, rig.hand(-d), Offset(CENTRE + d * NEAR_ROPE, SEAT_Y), v)
        grip(rig, -d)
    }

    override val ownsTheFloor get() = true
    override val sparkles get() = false
}

/** A day to dance: under a turning mirror ball he strikes the pose, hip out and one foot on its toes, and swaps sides on every beat. */
private object MirrorBall : MoAct("happy_mirror_ball", MoOccasion.Happy) {
    private const val BALL_TURN = 3.6f
    private const val RADIUS = 30f

    private fun beat(v: MoVariant) = v.between(0.8f, 1.05f, salt = 3)

    private fun ballSide(v: MoVariant) = if (v.chance(50, salt = 1)) 1f else -1f

    /** Which way he points, from -1 to 1: it snaps over at the start of a beat and then holds. */
    private fun pointing(t: Float, v: MoVariant): Float {
        val beat = beat(v)
        // Half a beat in, so the first frame is a held pose and not the swap.
        val at = cycle(t, 2f * beat, offset = 0.25f) * 2f
        val first = ballSide(v) * if (v.chance(50, salt = 4)) 1f else -1f
        val now = if (at < 1f) first else -first
        return now * (2f * ease(at.mod(1f) * beat / 0.18f) - 1f)
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val beat = beat(v)
        val right = (pointing(t, v) + 1f) / 2f
        // His face snaps after his arm.
        val facing = 30f * pointing(t - 0.06f, v)
        fun arm(side: Float, up: Float) = mix(MoArm.Hip, MoArm(MoBodies.of(body).still(Offset(44f, -58f), side, facing), bend = 0.15f), up)
        val idle = moIdle(t, energy = 1.4f)
        val joy = MoEye(shape = MoEyeShape.Happy)
        return idle.copy(
            leftEye = joy,
            rightEye = joy,
            mouth = MoMouth.Grin(open = 0.8f),
            leftArm = arm(-1f, 1f - right),
            rightArm = arm(1f, right),
            // His weight is under the pointing arm. The other foot is out to the side on its toes.
            legs = MoLegs(MoLeg(swing = 10f * right, roll = -26f * right), MoLeg(swing = 10f * (1f - right), roll = -26f * (1f - right))),
            hips = Offset(7f * pointing(t, v), 0f),
            facing = facing,
            nod = -12f,
            // The tip snaps over a moment after the body.
            sway = idle.sway + 12f * pointing(t - 0.1f, v),
            tilt = -5f * pointing(t, v),
            offset = Offset(0f, -9f * twitch(t + beat / 2f, beat, beat = 0.3f)),
            // He lands as the hop ends.
            squash = idle.squash - 0.03f * twitch(t + beat / 2f - 0.3f, beat, beat = 0.14f),
            blinks = false,
        )
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val colours = listOf(MoPropPink, MoPropSky, MoPropMint, MoPropYellow, MoPropPurple)
        val firstColour = v.pick(colours.size, salt = 2)
        val throb = 1f + 0.12f * twitch(t + beat(v) / 2f, beat(v), beat = 0.25f)
        // Flat spots of light that drift the way the ball turns, fading in and out so none pops.
        for ((index, spot) in Spots.withIndex()) {
            val drift = cycle(t, BALL_TURN * 2f, offset = index / Spots.size.toFloat())
            val at = spot.from + Offset(46f * drift, -10f * sin(drift * PI.toFloat()))
            val colour = colours[(firstColour + index % 3) % colours.size].copy(alpha = 0.7f * sin(drift * PI.toFloat()))
            if (spot.onFloor) oval(at, 22f * throb, 7f * throb, colour) else drawCircle(colour, 14f * throb, at)
        }

        val ball = Offset(CENTRE + ballSide(v) * 118f, 56f)
        threadFromAbove(ball, MoPropGrey, 3f)
        block(ball + Offset(0f, -RADIUS), 12f, 8f, MoPropGrey, corner = 3f)
        drawCircle(MoPropGreyDark, RADIUS, ball)
        // Mirrors on a turning ball: they cross its face, narrow toward the edge, and come round again.
        val shift = cycle(t, BALL_TURN) * COLUMNS
        for (row in 0..3) {
            val y = (row - 1.5f) * RADIUS * 0.42f
            val half = sqrt((RADIUS * RADIUS - y * y).coerceAtLeast(0f))
            for (column in 0 until COLUMNS) {
                val angle = (-0.5f + (column + shift.mod(1f)) / COLUMNS) * PI.toFloat()
                val mirror = (column - shift.toInt()).mod(COLUMNS)
                val glint = (mirror == 1 && row == 0) || (mirror == 4 && row == 2)
                block(ball + Offset(half * 0.94f * sin(angle), y), RADIUS * 0.31f * cos(angle), RADIUS * 0.29f, if (glint) MoPropWhite else MoPropSilver, corner = 1.5f)
            }
        }
    }

    private class Spot(val from: Offset, val onFloor: Boolean)

    private const val COLUMNS = 6

    private val Spots = listOf(
        Spot(Offset(-22f, 421f), onFloor = true),
        Spot(Offset(-30f, 300f), onFloor = false),
        Spot(Offset(196f, 232f), onFloor = false),
        Spot(Offset(84f, 422f), onFloor = true),
        Spot(Offset(-14f, 170f), onFloor = false),
        Spot(Offset(208f, 336f), onFloor = false),
        Spot(Offset(198f, 421f), onFloor = true),
    )

    override val sparkles get() = false
}

/** Your win: a pom-pom on each mitten, one up and one down, swap, both up, and a shake with a jump and a kick. */
private object PomPoms : MoAct("happy_pom_poms", MoOccasion.Happy) {
    private const val BEAT = 0.8f
    private const val LAG = 0.018f
    private val High = MoArm(Offset(26f, -70f), bend = 0.3f)
    private val Low = MoArm(Offset(30f, 28f), bend = 0.3f)

    // A little into beat three, so the first frame is the cheer itself: both up, looking at you.
    private fun routine(t: Float) = cycle(t, 4f * BEAT, offset = 0.59f) * 4f

    /** How far up an arm is, from where the routine wants it on each of the four beats. */
    private fun raised(t: Float, marks: List<Float>): Float {
        val at = routine(t)
        val beat = at.toInt().coerceIn(0, 3)
        return lerp(marks[(beat + 3) % 4], marks[beat], ease((at - beat) * BEAT / 0.28f))
    }

    /** How far into beat four he is, where the shake and the jump are. */
    private fun last(t: Float) = (routine(t) - 3f).coerceIn(0f, 1f)

    private fun arm(t: Float, v: MoVariant, side: Float): MoArm {
        val leads = (side < 0f) == v.chance(50, salt = 2)
        val up = raised(t, if (leads) listOf(1f, 0f, 1f, 1f) else listOf(0f, 1f, 1f, 1f))
        val shake = 5f * pulse(last(t), 1f) * wave(t + if (side < 0f) 0f else 0.05f, 0.12f)
        return mix(Low, High, up).let { it.copy(reach = it.reach + Offset(shake, 0f)) }
    }

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val last = last(t)
        val jump = ((last - 0.26f) / 0.52f).coerceIn(0f, 1f).let { 4f * it * (1f - it) }
        // He gathers himself for the jump and gives as he lands.
        val dip = pulse((last / 0.26f).coerceIn(0f, 1f), 1f) + pulse(((last - 0.78f) / 0.22f).coerceIn(0f, 1f), 1f)
        val idle = moIdle(t, energy = 1.5f)
        val kick = MoLeg(lift = 10f * jump, swing = 12f * jump, roll = 22f * jump)
        val push = MoLeg(roll = -22f * jump)
        val kicksLeft = v.chance(50, salt = 3)
        val you = MoEye(iris = 0.8f, scale = 1.04f)
        val lean = (raised(t, listOf(0f, 1f, 1f, 1f)) - raised(t, listOf(1f, 0f, 1f, 1f))) * if (v.chance(50, salt = 2)) 1f else -1f
        return idle.copy(
            palette = MoPalettes.Golden.takeIf { v.chance(30, salt = 4) },
            leftEye = you,
            rightEye = you,
            brows = MoBrows(MoBrowKind.Raised, lift = 3f),
            mouth = MoMouth.Beam,
            leftArm = arm(t, v, -1f),
            rightArm = arm(t, v, 1f),
            legs = MoLegs(if (kicksLeft) kick else push, if (kicksLeft) push else kick),
            squash = idle.squash + 0.04f * jump - 0.03f * dip,
            // Toward the high arm, which also carries the low pom-pom away from the edge of the picture.
            tilt = 2.5f * lean,
            hips = Offset(0f, 5f * dip),
            offset = Offset(0f, -22f * jump),
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val (one, other) = v.of(listOf(MoPropRed to MoPropWhite, MoPropBlue to MoPropYellow, MoPropPink to MoPropMint), salt = 1)
        for (side in listOf(-1f, 1f)) {
            // Each pom-pom trails its mitten by a moment, which is what makes it look soft.
            val reach = arm(t - LAG, v, side).reach
            val hand = Offset(CENTRE + side * (rig.body.shoulderHalf + reach.x), rig.body.shoulderY + reach.y)
            // It is always at the far end of his arm: over a raised mitten, hanging under a lowered
            // one. On top of a lowered mitten it hides the arm and floats beside him.
            val up = (Low.reach.y - reach.y) / (Low.reach.y - High.reach.y)
            pomPom(hand + lerp(Offset(side * 2f, 21f), Offset(0f, -10f), up), one, other, t + side)
        }
    }

    /** A shaggy ball that never quite holds still, even while his arms rest. */
    private fun DrawScope.pomPom(centre: Offset, one: Color, other: Color, t: Float) {
        // Strands so close that they close into a ball with a ragged edge. The second colour comes
        // unevenly, because a regular alternation reads as a peppermint and not as a pom-pom.
        fun ring(strands: Int, reach: Float, ragged: Float, width: Float, turned: Float, accent: Int) {
            for (strand in 0 until strands) {
                val angle = turned + strand * TURN / strands + 0.16f * wave(t + strand * 0.37f, 0.23f)
                val length = reach + ragged * ((strand * 5) % 3) / 2f
                val colour = if ((strand * 7 + strand / 3) % 3 == accent) other else one
                limb(centre, centre + Offset(cos(angle), sin(angle)) * length, colour, width)
            }
        }
        ring(strands = 20, reach = 24f, ragged = 6.5f, width = 7f, turned = 0f, accent = 0)
        ring(strands = 11, reach = 16f, ragged = 3f, width = 8f, turned = 0.3f, accent = 1)
        drawCircle(one, 8f, centre)
    }
}

internal val happyActs2: List<MoAct> = listOf(
    PinwheelWarmth,
    Squeezebox,
    SparklerDrawing,
    GardenSwing,
    MirrorBall,
    PomPoms,
)
