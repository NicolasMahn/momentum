package de.nicolasmahn.momentum.feature.mo.acts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.util.lerp
import de.nicolasmahn.momentum.core.ui.theme.MoPropCream
import de.nicolasmahn.momentum.core.ui.theme.MoPropGold
import de.nicolasmahn.momentum.core.ui.theme.MoPropGoldDark
import de.nicolasmahn.momentum.core.ui.theme.MoPropMint
import de.nicolasmahn.momentum.core.ui.theme.MoPropShadow
import de.nicolasmahn.momentum.core.ui.theme.MoPropSky
import de.nicolasmahn.momentum.core.ui.theme.MoPropWhite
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
import de.nicolasmahn.momentum.feature.mo.MoLegs
import de.nicolasmahn.momentum.feature.mo.MoMouth
import de.nicolasmahn.momentum.feature.mo.MoPose
import de.nicolasmahn.momentum.feature.mo.MoRig
import de.nicolasmahn.momentum.feature.mo.block
import de.nicolasmahn.momentum.feature.mo.chunk
import de.nicolasmahn.momentum.feature.mo.cycle
import de.nicolasmahn.momentum.feature.mo.ease
import de.nicolasmahn.momentum.feature.mo.floorShadow
import de.nicolasmahn.momentum.feature.mo.grip
import de.nicolasmahn.momentum.feature.mo.mix
import de.nicolasmahn.momentum.feature.mo.moIdle
import de.nicolasmahn.momentum.feature.mo.pulse
import de.nicolasmahn.momentum.feature.mo.reachTo
import de.nicolasmahn.momentum.feature.mo.shape
import de.nicolasmahn.momentum.feature.mo.sparkle
import de.nicolasmahn.momentum.feature.mo.wave
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * A task with the scale motif is open, part two: the scale stands beside him, and he does everything except step on it.
 */

/** The middle of the scale's top: what a cloth is rubbed on. */
private const val SCALE_TOP = (SCALE_FRONT + SCALE_BACK) / 2f

/** How far beside him it stands in every act: within reach, and its shadow still inside the frame. */
private const val SCALE_OUT = 112f

/** The side of him the scale stands on: 1 is the viewer's right. */
private fun scaleSide(v: MoVariant, percent: Int = 50): Float = if (v.chance(percent, salt = 1)) 1f else -1f

/** Where the scale stands for [s], the side it is on. */
private fun scaleX(s: Float) = CENTRE + s * SCALE_OUT

/** 0 before [from], 1 after [to], eased in between: one beat of a loop. The bounds are never equal. */
private fun span(p: Float, from: Float, to: Float): Float = ease((p - from) / (to - from))

/** He buffs the scale until it glints, admires it, looks at you hopefully, and polishes on. */
private object PolishingInstead : MoAct("unweighed_polishing_instead", MoOccasion.Unweighed, intensity = MoIntensity.Mild) {
    private const val LEAN = 9f
    private const val ASIDE = 14f

    /** How far his feet are turned to the scale: they stay so when he looks at us. */
    private const val STANDS = 0.3f

    private fun phase(t: Float) = cycle(t, 6f, offset = 0.1f)

    /** 1 while he is bent over the scale, 0 while he stands and admires it. */
    private fun bent(p: Float) = 1f - span(p, 0.52f, 0.60f) + span(p, 0.86f, 0.96f)

    /** The glance up at the viewer, in the middle of the admiring: the beat the whole act is for. */
    private fun glance(p: Float) = span(p, 0.61f, 0.67f) * (1f - span(p, 0.82f, 0.88f))

    override fun pose(t: Float, v: MoVariant, body: MoBodyKind): MoPose {
        val s = scaleSide(v)
        val p = phase(t)
        val bent = bent(p)
        val glance = glance(p)
        val eye = MoEye(gaze = lerp(Offset(s * 0.4f, 0.9f), Offset(0f, -0.2f), glance))
        val pose = moIdle(t).copy(
            leftEye = eye,
            rightEye = eye,
            brows = if (glance > 0.5f) MoBrows(MoBrowKind.Raised, lift = 3f) else MoBrows(MoBrowKind.Flat, lift = 2f),
            mouth = when {
                glance > 0.5f -> MoMouth.Smile(width = 13f, depth = 9f)
                bent > 0.5f && v.chance(40, salt = 4) -> MoMouth.TongueOut
                bent > 0.5f && body == MoBodyKind.Tall -> MoMouth.Whistle
                else -> MoMouth.Flat(8f)
            },
            leftArm = MoArm.Hip,
            rightArm = MoArm.Hip,
            legs = MoLegs(turned = s * STANDS),
            facing = s * mix(31f, 12f, glance),
            nod = mix(5f, 9f, bent) * (1f - glance),
            tilt = s * LEAN * bent,
            squash = wave(t, 3.2f) * 0.014f - 0.04f * bent,
            // A step away from it, so that his work lies before him and not under him.
            offset = Offset(-s * ASIDE, 0f),
        )
        // The hand with the cloth goes round on the slab.
        val onTheSlab = Offset(scaleX(s) + 9f * cos(t * 7f), SCALE_TOP - 6f + 4f * sin(t * 7f))
        val rubbing = MoArm(pose.reachTo(onTheSlab, s, MoBodies.of(body)), bend = 0.1f)
        val arm = mix(MoArm.Down, rubbing, bent)
        return if (s > 0f) pose.copy(rightArm = arm) else pose.copy(leftArm = arm)
    }

    override fun DrawScope.world(t: Float, v: MoVariant) {
        val s = scaleSide(v)
        bathroomScale(scaleX(s), v.of(ScaleColours, salt = 2))
        val admired = 1f - bent(phase(t))
        // Glints belong to the slab. The wiping hand can pass in front of them.
        sparkle(Offset(scaleX(s) - s * 30f, SCALE_TOP), 11f, max(pulse(t + 0.75f, 1.5f), admired), MoPropWhite)
        sparkle(Offset(scaleX(s) + s * 30f, SCALE_TOP + 1f), 8f, max(pulse(t, 1.5f), admired), MoPropWhite)
        if (v.chance(50, salt = 5)) {
            // The polish tin waits on his other side: beyond the scale it would leave the frame.
            val tin = Offset(CENTRE - s * 132f, FEET - 9f)
            floorShadow(tin.x, 18f, MoPropShadow)
            chunk(tin, 26f, 14f, MoPropGold, MoPropGoldDark, corner = 5f, drop = 4f)
            block(tin + Offset(0f, -2f), 16f, 4f, MoPropCream, corner = 1.5f)
        }
    }

    override fun DrawScope.held(t: Float, v: MoVariant, rig: MoRig) {
        val s = scaleSide(v)
        val hand = if (s > 0f) rig.rightHand else rig.leftHand
        // Not cream or white, which is the dial it lies on, nor orange, which is his hand.
        val cloth = v.of(listOf(MoPropYellow, MoPropMint, MoPropSky), salt = 3)
        val bent = bent(phase(t))
        // Flat under his mitten while he rubs, and out from under it on both sides. As he stands it hangs from his fist.
        fun corner(hanging: Offset, flat: Offset) = (hand + lerp(hanging, flat, bent)).let { it.x to it.y }
        rotate(-s * LEAN * bent, hand) {
            shape(
                cloth,
                corner(Offset(-6f, 6f), Offset(-25f, 10f)),
                corner(Offset(6f, 6f), Offset(25f, 10f)),
                corner(Offset(11f, 38f), Offset(22f, 18f)),
                corner(Offset(-8f, 33f), Offset(-22f, 18f)),
            )
        }
        grip(rig, s)
    }

    override val ownsTheFloor get() = true
}

internal val unweighedActs2: List<MoAct> = listOf(
    PolishingInstead,
)
