package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlue
import de.nicolasmahn.momentum.core.ui.theme.MoPropBlueDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurple
import de.nicolasmahn.momentum.core.ui.theme.MoPropPurpleDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropTeal
import de.nicolasmahn.momentum.core.ui.theme.MoPropTealDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropWater
import de.nicolasmahn.momentum.domain.mo.MoOccasion
import de.nicolasmahn.momentum.domain.mo.MoSaveAct
import de.nicolasmahn.momentum.feature.mo.MoArm
import de.nicolasmahn.momentum.feature.mo.MoBodyKind
import de.nicolasmahn.momentum.feature.mo.MoBrowKind
import de.nicolasmahn.momentum.feature.mo.MoBrows
import de.nicolasmahn.momentum.feature.mo.MoEye
import de.nicolasmahn.momentum.feature.mo.MoEyeShape
import de.nicolasmahn.momentum.feature.mo.MoLeg
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.drop
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.grippingMitten
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.track
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.abs

/** He jogs on the spot in his trainers, fists pumping. */
private object MorningJog : MoAct("doing_running_morning_jog", MoOccasion.Doing, saveAct = MoSaveAct.Running) {
    override val forASession get() = true

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val step = wave(t + 0.13f, 0.68f)
        // He jogs on the spot. His knees come up and his feet stay where they are, so each leg
        // stays over the ankle of its shoe.
        fun leg(phase: Float) = MoLeg(lift = 18f * phase.coerceAtLeast(0f), swing = STANCE)
        // One fist comes across his chest as the other swings out behind him.
        fun fist(phase: Float) = MoArm(Offset(17f - 27f * phase, -4f - 14f * phase), bend = 0.6f, inFront = true)
        return moIdle(t, 1.15f).copy(
            legs = MoLegs(leg(step), leg(-step)),
            leftArm = fist(-step),
            rightArm = fist(step),
            offset = Offset(0f, -1f - 3f * (1f - abs(step))),
            tilt = -2f + 1.2f * step,
            mouth = MoMouth.Grin(open = 0.48f, tongue = false),
        ).eyes(MoEye(gaze = Offset(-0.6f, 0f)))
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val trainers = v.of(Trainers)
        trainer(rig.leftFoot, toe = -1f, trainers)
        trainer(rig.rightFoot, toe = 1f, trainers)
    }
}

private val Trainers = listOf(
    MoTrainer(MoPropBlue, MoPropBlueDark),
    MoTrainer(MoPropTeal, MoPropTealDark),
    MoTrainer(MoPropPurple, MoPropPurpleDark),
)

/** How far each foot stands out from under him while he jogs. */
private const val STANCE = 6f

/**
 * The dumbbell that stays on the floor while he is lazy goes up with one hand, and he lets you see
 * how little it costs him. The third lift gives him away.
 */
private object DumbbellGoesUp : MoAct("doing_running_dumbbell_goes_up", MoOccasion.Doing, saveAct = MoSaveAct.Running) {
    private const val PERIOD = 7f

    private fun side(v: MoVariant) = if (v.chance(50, salt = 1)) -1f else 1f

    // The first frame has it up and him looking at you.
    private fun seconds(t: Float) = cycle(t, PERIOD, offset = 6.2f / PERIOD) * PERIOD

    /** Two easy lifts, and a third that sticks halfway and sinks again before it gets there. */
    private fun lifted(sec: Float) = track(
        sec,
        0f to 1f, 0.6f to 0f, 0.8f to 0f, 1.4f to 1f,
        1.8f to 1f, 2.4f to 0f, 2.8f to 0f, 3.6f to 0.45f, 4.1f to 0.38f, 5f to 1f,
    )

    private fun straining(sec: Float) = track(sec, 2.7f to 0f, 3f to 1f, 4.9f to 1f, 5.1f to 0f)

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = side(v)
        val sec = seconds(t)
        val up = lifted(sec)
        val strain = straining(sec)
        val lifting = MoArm(lerp(Offset(30f, 26f), Offset(28f, -64f), up), bend = 0.75f, inFront = true)
        val idle = moIdle(t)
        val base = idle.copy(
            leftArm = if (s < 0f) lifting else MoArm.Hip,
            rightArm = if (s < 0f) MoArm.Hip else lifting,
            // He stands off to the other side: the dumbbell is as wide as half of him.
            offset = Offset(-s * 16f, 0f),
            tilt = -s * (3f + 3f * strain),
            squash = idle.squash - 0.05f * strain * (1f - up),
            shake = wave(t, 0.08f) * 1.6f * strain,
        )
        return if (strain > 0.5f) {
            base.copy(brows = MoBrows(MoBrowKind.Worried, lift = 3f), mouth = MoMouth.Gritted)
                .eyes(MoEye(iris = 0.6f, gaze = Offset(s * 0.8f, -0.3f)))
        } else {
            base.copy(brows = MoBrows(MoBrowKind.Raised, lift = 3f, skew = s * 6f), mouth = MoMouth.Smirk)
                .eyes(MoEye(lidDrop = 0.38f, gaze = Offset(s * 0.15f, 0f)))
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = side(v)
        dumbbell(if (s < 0f) rig.leftHand else rig.rightHand, v.of(DumbbellColours, salt = 2), double = v.chance(50, salt = 3))
        grippingMitten(rig, s)
        val fall = (seconds(t) - 3.3f) / 1.1f
        if (fall in 0f..1f) {
            // Down his brow on the free side, inside of the light mark on his flank, which would swallow it.
            // It dwindles instead of fading: half see-through on his fire, water is grey.
            val brow = (if (s < 0f) rig.rightEye else rig.leftEye) + Offset(s * 4f, -78f)
            drop(brow + Offset(0f, 28f * fall * fall), 9f * (1f - ease((fall - 0.7f) / 0.3f)), MoPropWater)
        }
    }
}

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
    MorningJog,
    DumbbellGoesUp,
    LittleVictory,
)
