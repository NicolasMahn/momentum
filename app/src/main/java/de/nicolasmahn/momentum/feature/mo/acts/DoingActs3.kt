package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropInk
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropRed
import de.nicolasmahn.momentum.core.ui.theme.MoPropRedDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellow
import de.nicolasmahn.momentum.core.ui.theme.MoPropYellowDark
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.domain.mo.MoSaveAct
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoEyeShape
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.grippingMitten
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.oval
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.abs

/**
 * He jogs on the spot in his trainers, fists pumping. In a [relay] he carries the baton, and every
 * few steps he holds it out for the next runner.
 */
private class RunningStride(id: String, private val relay: Boolean) : MoAct(id, MoOccasion.Doing, saveAct = MoSaveAct.Running) {
    private fun pass(t: Float) = if (relay) ease(pulse(t + 2.1f, 4.2f)) else 0f

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val step = wave(t + 0.13f, if (relay) 0.91f else 0.68f)
        // He jogs on the spot. His knees come up and his feet stay where they are, so each leg
        // stays over the ankle of its shoe.
        fun leg(phase: Float) = MoLeg(lift = 18f * phase.coerceAtLeast(0f), swing = STANCE)
        // One fist comes across his chest as the other swings out behind him. The hand with the
        // baton stays out beside him, or the baton would run through his eye.
        fun fist(phase: Float) = MoArm(Offset(17f - 27f * phase, -4f - 14f * phase), bend = 0.6f, inFront = true)
        val offer = pass(t)
        val carrying = MoArm(Offset(30f - 6f * step, -8f - 14f * step), bend = 0.6f, inFront = true)
        val batonArm = carrying.copy(reach = lerp(carrying.reach, Offset(38f, -44f), offer))
        return moIdle(t, 1.15f).copy(
            legs = MoLegs(leg(step), leg(-step)),
            leftArm = fist(-step), rightArm = if (relay) batonArm else fist(step),
            offset = Offset(-20f * offer, -1f - 3f * (1f - abs(step))),
            tilt = -2f + 1.2f * step + 4f * offer,
            mouth = MoMouth.Grin(open = 0.48f, tongue = false),
        ).eyes(MoEye(gaze = Offset(-0.6f + 1.5f * offer, -0.45f * offer)))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val trainers = v.of(Trainers)
        trainer(rig.leftFoot, toe = -1f, trainers)
        trainer(rig.rightFoot, toe = 1f, trainers)
        if (relay) {
            baton(rig.rightHand, degrees = 4f + 14f * pass(t), v.of(Batons, salt = 1))
            grippingMitten(rig, 1f)
        }
    }

    /**
     * A relay baton held at its lower end: a short, thick, hollow tube with a band round either end.
     * Drawn thin, or with one light end, it is a pen or a magic wand.
     */
    private fun DrawScope.baton(grip: Offset, degrees: Float, colours: Pair<Color, Color>) = withTransform({ rotate(degrees, grip) }) {
        val (tube, ledge) = colours
        val middle = grip + Offset(0f, -17f)
        block(middle + Offset(3f, 0f), 19f, 76f, ledge, corner = 5f)
        block(middle, 19f, 76f, tube, corner = 5f)
        block(middle + Offset(0f, -23f), 19f, 9f, MoPropWhite, corner = 0f)
        block(middle + Offset(0f, 27f), 19f, 9f, MoPropWhite, corner = 0f)
        oval(middle + Offset(0f, -37f), 9.5f, 4.5f, ledge)
        oval(middle + Offset(0f, -37f), 6f, 2.5f, MoPropInk)
    }
}

private val Batons = listOf(MoPropRed to MoPropRedDark, MoPropYellow to MoPropYellowDark, MoPropBlue to MoPropBlueDark)

private val Trainers = listOf(
    MoTrainer(MoPropBlue, MoPropBlueDark),
    MoTrainer(MoPropTeal, MoPropTealDark),
    MoTrainer(MoPropPurple, MoPropPurpleDark),
)

/** How far each foot stands out from under him while he jogs. */
private const val STANCE = 6f

/** Something is done, whatever it was: he pumps his fist and laughs. */
private object LittleVictory : MoAct("doing_generic_little_victory", MoOccasion.Doing, saveAct = MoSaveAct.Generic) {
    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        // The first frame has the fist up: that is the whole of it.
        val pump = ease((pulse(t + 0.95f, 1.9f) - 0.30f) / 0.55f)
        val fist = MoArm(Offset(30f, -22f - 46f * pump), bend = 0.78f)
        val right = v.chance(50)
        return moIdle(t).copy(
            leftArm = if (right) MoArm.Hip else fist,
            rightArm = if (right) fist else MoArm.Hip,
            armsInFront = true,
            mouth = MoMouth.Grin(open = 0.43f + 0.2f * pump),
            tilt = (if (right) -1f else 1f) * (1.5f + 1.5f * pump),
            offset = Offset(0f, -8f * pump),
        ).eyes(MoEye(shape = MoEyeShape.Happy))
    }
}

internal val doingActs3: List<MoAct> = listOf(
    RunningStride("doing_running_morning_jog", relay = false),
    RunningStride("doing_running_relay_leg", relay = true),
    LittleVictory,
)
