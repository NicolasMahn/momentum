package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.util.lerp
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGrass
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreen
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreenDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropGreyDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropLeaf
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropSilver
import de.nicolasmahn.momentum.core.ui.theme.MoPropSteel
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropWoodDark
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.domain.mo.MoSaveAct
import de.nicolasmahn.momentum.feature.mo.CENTRE
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodies
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoEyeShape
import de.nicolasmahn.momentum.feature.mo.MoHold
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.both
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.limb
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.stayingPut
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/** He spoons peas out of a bowl, and shuts his eyes over every mouthful. */
private object SpoonfulOfPeas : MoAct("doing_eating_spoonful_of_peas", MoOccasion.Doing, saveAct = MoSaveAct.Eating) {
    private fun lap(t: Float) = cycle(t + 0.5f, 3.2f)

    /** How far up the spoon is, from 0 to 1. It is down again before he has chewed, so that his chewing shows. */
    private fun lift(t: Float) = track(lap(t), 0f to 0f, 0.05f to 0f, 0.31f to 1f, 0.42f to 1f, 0.64f to 0f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val lift = lift(t)
        val frame = MoBodies.of(body)
        val munching = lap(t) in 0.33f..0.88f
        // Down to the bowl while he loads the spoon. His face is up again before the spoon is.
        val scoops = track(lap(t), 0.05f to 1f, 0.22f to 0f, 0.8f to 0f, 0.92f to 1f)
        return moIdle(t, 0.65f).copy(
            leftArm = MoArm(Offset(-33f, 54f), bend = 0.65f),
            rightArm = MoArm(Offset(-54f + 6f * lift, 46f + (frame.mouth.y - frame.shoulderY - 35f) * lift), bend = 0.65f),
            armsInFront = true,
            nod = (if (body == MoBodyKind.Low) 5f else 9f) * scoops,
            mouth = when {
                munching -> MoMouth.Chew(open = max(0.14f + 0.72f * lift, 0.16f + 0.3f * pulse(t, 0.44f)))
                lift > 0.3f -> MoMouth.Chew(open = 0.14f + 0.72f * lift)
                else -> MoMouth.Smile(width = 14f, depth = 11f)
            },
        ).eyes(if (munching) MoEye(shape = MoEyeShape.Happy) else MoEye(gaze = Offset(-0.25f * (1f - lift), 0.78f)))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        // His hand has it from below, and the peas are over its rim.
        val bowl = rig.leftHand + Offset(27f, -9f)
        oval(bowl, 40f, 18f, MoPropTealDark)
        oval(bowl + Offset(0f, -4f), 40f, 16f, v.of(BowlColours))
        oval(bowl + Offset(0f, -12f), 37f, 8f, MoPropTealDark)
        for ((x, y) in Peas) pea(bowl + Offset(x, y - 13f), 6.5f)
        val spoon = rig.rightHand + Offset(-44f, -9f)
        limb(rig.rightHand, spoon, MoPropSteel, 6f)
        oval(spoon, 12f, 5.5f, MoPropSilver)
        // He carries a heap of them up, then brings an empty spoon back to the bowl.
        val heap = 1f - ease((lap(t) - 0.30f) / 0.07f) + ease((lap(t) - 0.91f) / 0.07f)
        if (heap > 0f) for ((x, y) in listOf(0f to -8f, -5.5f to -3f, 5.5f to -3f)) pea(spoon + Offset(x, y) * heap, 5f * heap)
        grip(rig, -1f)
        grip(rig, 1f)
    }

    private fun DrawScope.pea(centre: Offset, size: Float) {
        drawCircle(MoPropGreenDark, size, centre)
        drawCircle(MoPropLeaf, size * 0.86f, centre + Offset(0f, -size * 0.14f))
    }
}

private val BowlColours = listOf(MoPropBlue, MoPropTeal)

/** The peas in his bowl, the ones at the back first, heaped so that they and not the bowl are what shows. */
private val Peas = listOf(
    -18f to -5f, -6f to -8f, 6f to -8f, 18f to -5f,
    -28f to -1f, -13f to -1f, 0f to -2f, 13f to -1f, 28f to -1f,
    -20f to 4f, -7f to 5f, 7f to 5f, 20f to 4f,
)

/** He looks forward to an apple, takes a bite out of it and chews with his eyes shut. */
private object BiteOfApple : MoAct("doing_eating_bite_of_apple", MoOccasion.Doing, saveAct = MoSaveAct.Eating) {
    private fun bite(t: Float) = ease((pulse(t, 3.4f) - 0.28f) / 0.66f)
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val up = bite(t)
        val lap = cycle(t, 3.4f)
        val chewing = lap in 0.42f..0.93f
        val frame = MoBodies.of(body)
        // Down at the apple before he bites, and straight again once it is at his lips: it goes to where his mouth is then.
        val longing = track(lap, 0.08f to 1f, 0.3f to 0f, 0.86f to 0f, 1f to 1f)
        val facing = -8f * longing
        return moIdle(t, 0.7f).copy(
            leftArm = MoArm(Offset(-20f - 32f * up, 52f + up * (frame.mouth.y - frame.shoulderY - 32f)), bend = 0.7f, inFront = true).stayingPut(frame, -1f, facing),
            facing = facing,
            nod = (if (body == MoBodyKind.Low) 5f else 9f) * longing,
            mouth = when {
                chewing -> MoMouth.Chew(open = 0.1f + 0.45f * pulse(t, 0.44f))
                up > 0.05f -> MoMouth.Chew(open = 0.2f + 0.75f * up)
                else -> MoMouth.Smile(width = 15f, depth = 13f)
            },
        ).eyes(if (chewing) MoEye(shape = MoEyeShape.Happy) else MoEye(gaze = Offset(-0.6f, 0.55f)))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val apple = rig.leftHand + Offset(22f, -15f)
        val colour = if (v.chance(50)) MoPropRed else MoPropGreen
        limb(apple + Offset(0f, -10f), apple + Offset(3f, -23f), MoPropWoodDark, 4f)
        oval(apple + Offset(10f, -20f), 8f, 4f, MoPropGrass)
        val bite = ease((t - 1.3f) / 0.22f)
        val notch = Path().apply { addOval(Rect(apple + Offset(18f, -9f), 12f * bite)) }
        clipPath(notch, ClipOp.Difference) {
            oval(apple + Offset(-7f, 0f), 13f, 16f, colour)
            oval(apple + Offset(7f, 0f), 13f, 16f, colour)
            oval(apple + Offset(-9f, -7f), 4f, 2.5f, MoPropCream)
        }
        grip(rig, -1f)
    }
}

/** His daily pill: he takes it out of the blister pack, swallows it, and flexes because that is another day kept. */
private object DailyTablet : MoAct("doing_pills_daily_tablet", MoOccasion.Doing, saveAct = MoSaveAct.Pills) {
    private const val LAP = 12f

    // Out in the dark beside him, where a small thing in his hand can be seen.
    private val showing = MoArm(Offset(30f, -26f), bend = 0.5f)

    private fun seconds(t: Float) = cycle(t, LAP) * LAP

    private fun MoArm.towards(other: MoArm, share: Float) =
        MoArm(lerp(reach, other.reach, share), lerp(bend, other.bend, share))

    /** How near his mouth the pill is, from 0 beside him to 1 between his lips. */
    private fun raised(second: Float) = ease((second - 0.9f) / 0.9f)

    private fun swallowed(second: Float) = ease((second - 1.8f) / 0.25f)

    /** The next one, pressed out of the pack, and carried up to where the lap begins. */
    private fun next(second: Float) = ease((second - 10.4f) / 0.25f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val second = seconds(t)
        val frame = MoBodies.of(body)
        val proud = ease((second - 2.7f) / 0.6f) * (1f - ease((second - 9f) / 0.7f))
        val flex = proud * pulse(second - 2.9f, 2.1f)
        // The pill goes in from the side, so his mitten stops short of his mouth.
        val feeding = MoArm(Offset(CENTRE + 40f - (CENTRE + frame.shoulderHalf), frame.mouth.y + 15f - frame.shoulderY), bend = 0.45f)
        val pressing = MoArm(Offset(-87f, 45f), bend = 0.4f)
        val strong = MoArm(Offset(32f, -12f - 40f * flex), bend = 0.9f)
        val carried = ease((second - 10.8f) / 0.9f)
        val hand = showing
            .towards(feeding, raised(second))
            .towards(strong, ease((second - 2.2f) / 0.8f))
            .towards(pressing, ease((second - 9.4f) / 0.9f))
            .towards(showing, carried)
            // Round under his eye on the way in and out, not across it.
            .let { it.copy(reach = it.reach + Offset(0f, 30f * (sin(PI.toFloat() * raised(second)) + sin(PI.toFloat() * carried)))) }
        val gulp = second in 2.05f..2.7f
        // His face is up again when the pill comes out: held there, it would cover his mouth.
        val presses = track(second, 9.2f to 0f, 9.6f to 1f, 10.1f to 1f, 10.45f to 0f)
        val admires = track(second, 0.9f to 1f, 1.5f to 0f, 10.9f to 0f, 11.6f to 1f)
        val facing = 14f * admires
        return moIdle(t, 0.6f).copy(
            leftArm = MoArm(Offset(-12f, 42f - 6f * flex), bend = 0.55f, hold = MoHold.Pinched).stayingPut(frame, -1f, facing),
            rightArm = hand.stayingPut(frame, 1f, facing),
            mouth = when {
                proud > 0.12f -> MoMouth.Grin(open = 0.35f + 0.33f * flex, tongue = false)
                gulp -> MoMouth.Flat(width = 9f)
                raised(second) > 0.25f && second < 2.05f -> MoMouth.Oh(size = 6f + 6f * raised(second) * (1f - swallowed(second)))
                else -> MoMouth.Smile(width = 14f, depth = 11f)
            },
            facing = facing,
            nod = (if (body == MoBodyKind.Low) 5f else 11f) * presses,
            tilt = 3f * flex,
            // Up on his toes with every flex.
            hips = Offset(0f, -8f * flex),
            legs = MoLeg(roll = -28f * flex).both(),
            armsInFront = true,
        ).eyes(
            when {
                gulp -> MoEye(shape = MoEyeShape.Shut)
                proud > 0.12f -> MoEye(gaze = Offset(0f, -0.3f * proud))
                second in 9.2f..10.8f -> MoEye(gaze = Offset(-0.5f, 0.85f))
                else -> MoEye(gaze = lerp(Offset(0.8f, 0.05f), Offset(0.1f, 0.8f), raised(second)))
            },
        )
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val second = seconds(t)
        val (colour, ledge) = v.of(PillColours)
        blisterPack(rig.leftHand + Offset(33f, -9f), colour, ledge)
        grip(rig, -1f)

        // Upright between his fingers while he shows it, then pointing at his mouth.
        val aim = raised(second) * (1f - ease((second - 3f) / 0.5f))
        val there = 1f - swallowed(second) + next(second)
        val turn = -65f * aim
        withTransform({
            rotate(turn, rig.rightHand)
            scale(there, there, rig.rightHand + Offset(0f, -40f))
        }) {
            if (there > 0.02f) pill(rig.rightHand + Offset(0f, -21f), 20f, colour, ledge)
        }
        grip(rig, 1f)
    }

    /** A capsule standing on end, [width] thick and in two halves: the shape that says medicine at any size. */
    private fun DrawScope.pill(centre: Offset, width: Float, colour: Color, ledge: Color) {
        val half = Offset(0f, width * 0.5f)
        val shade = Offset(width * 0.12f, 0f)
        limb(centre - half + shade, centre + half + shade, ledge, width)
        limb(centre, centre + half, MoPropCream, width)
        limb(centre - half, centre, colour, width)
        block(centre + half / 2f, width, half.y, MoPropCream, corner = 0f)
        limb(centre + Offset(-width * 0.22f, -half.y * 1.1f), centre + Offset(-width * 0.22f, -half.y * 0.6f), MoPropWhite.copy(alpha = 0.8f), width * 0.16f)
    }

    /**
     * A foil card of the same pills, one of them already taken. Plain dots on a card are the keys of
     * a calculator, so every one of them is the two-coloured pill he holds.
     */
    private fun DrawScope.blisterPack(centre: Offset, colour: Color, ledge: Color) = withTransform({ rotate(-10f, centre) }) {
        chunk(centre, 54f, 60f, MoPropSilver, MoPropSteel, corner = 6f, drop = 4f)
        for (row in 0..1) for (column in 0..2) {
            val at = centre + Offset(-16f + 16f * column, -16f + 28f * row)
            if (row == 0 && column == 0) {
                block(at, 11f, 22f, MoPropGreyDark, corner = 5.5f)
            } else {
                pill(at, 11f, colour, ledge)
            }
        }
    }
}

private val PillColours = listOf(
    MoPropBlue to MoPropBlueDark,
    MoPropTeal to MoPropTealDark,
    MoPropPurple to MoPropPurpleDark,
)

/** On the scale, he leans over to read the dial at his feet, and looks up again: done for today. */
private object StandOnTheScale : MoAct("doing_weighing_stand_on_the_scale", MoOccasion.Doing, saveAct = MoSaveAct.Weighing) {
    override val ownsTheFloor get() = true

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) -1f else 1f

    /** How far over the dial he is leaning, from 0 to 1. */
    private fun reading(t: Float) = ease((pulse(t + 0.8f, 4.6f) - 0.2f) / 0.6f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val side = side(v)
        val reading = reading(t)
        return moIdle(t, 0.55f).copy(
            // His toes point at us, so he stands behind the dial he reads.
            offset = Offset(0f, -24f),
            legs = MoLeg(toe = 0f).both(),
            hips = Offset(side * 6f * reading, 0f),
            tilt = side * 5f * reading,
            nod = (if (body == MoBodyKind.Low) 8f else 24f) * reading,
            mouth = MoMouth.Smile(width = 15f - 3f * reading, depth = 13f - 3f * reading),
        ).eyes(MoEye(gaze = Offset(-side * 0.4f * reading, 0.9f * reading)))
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        // The needle stands still but for a tremble, and follows his weight a little as he leans.
        val needle = 0.5f + 0.03f * wave(t, 0.9f) + 0.06f * side(v) * reading(t)
        bathroomScale(CENTRE, v.of(ScaleColours), width = 156f, press = 0.6f, needle = needle)
    }
}

internal val doingActs2: List<MoAct> = listOf(SpoonfulOfPeas, BiteOfApple, DailyTablet, StandOnTheScale)
